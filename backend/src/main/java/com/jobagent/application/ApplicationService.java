package com.jobagent.application;

import com.fasterxml.jackson.databind.JsonNode;
import com.jobagent.ai.AiGateway;
import com.jobagent.ai.FactChecker;
import com.jobagent.ai.GeneratedDraft;
import com.jobagent.ai.GenerationInput;
import com.jobagent.application.ApplicationDtos.*;
import com.jobagent.common.*;
import com.jobagent.document.Document;
import com.jobagent.document.DocumentDto;
import com.jobagent.document.DocumentRepository;
import com.jobagent.document.DocumentService;
import com.jobagent.document.DocumentType;
import com.jobagent.job.JobOffer;
import com.jobagent.job.JobOfferRepository;
import com.jobagent.job.JobService;
import com.jobagent.job.OpportunityFamily;
import com.jobagent.mail.MailGateway;
import com.jobagent.mail.OutgoingMail;
import com.jobagent.mail.SendResult;
import com.jobagent.matching.Match;
import com.jobagent.matching.MatchRepository;
import com.jobagent.profile.ProfileData;
import com.jobagent.profile.ProfileService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Dossiers de candidature : preparation (IA ou modeles, faits confirmes uniquement), controle des faits inventes,
 * modification, validation humaine, envoi par e-mail (DRY_RUN tant que l'envoi reel n'est pas autorise), historique.
 */
@Service
public class ApplicationService {
    private static final Logger log = LoggerFactory.getLogger(ApplicationService.class);
    public static final String ENTITY = "APPLICATION";

    private final ApplicationRepository apps;
    private final JobOfferRepository jobs;
    private final MatchRepository matches;
    private final ProfileService profiles;
    private final DocumentRepository docRepo;
    private final DocumentService documents;
    private final AiGateway ai;
    private final MailGateway mail;
    private final AuditService audit;
    private final AuditRepository auditRepo;
    private final MessageRepository messages;

    public ApplicationService(ApplicationRepository apps, JobOfferRepository jobs, MatchRepository matches,
                              ProfileService profiles, DocumentRepository docRepo, DocumentService documents, AiGateway ai,
                              MailGateway mail, AuditService audit, AuditRepository auditRepo, MessageRepository messages) {
        this.messages = messages;
        this.apps = apps;
        this.jobs = jobs;
        this.matches = matches;
        this.profiles = profiles;
        this.docRepo = docRepo;
        this.documents = documents;
        this.ai = ai;
        this.mail = mail;
        this.audit = audit;
        this.auditRepo = auditRepo;
    }

    // ------------------------------------------------------------------ Lecture

    @Transactional(readOnly = true)
    public PageResponse<ListItem> list(UUID userId, List<ApplicationStatus> statuses, int page, int size) {
        PageRequest pr = PageRequest.of(Math.max(page, 0), PageResponse.clampSize(size), Sort.by(Sort.Direction.DESC, "updatedAt"));
        Page<Application> p = statuses == null || statuses.isEmpty()
                ? apps.findByUserId(userId, pr) : apps.findByUserIdAndStatusIn(userId, statuses, pr);
        Map<UUID, JobOffer> jobById = jobs.findAllById(p.getContent().stream().map(Application::getJobId).toList())
                .stream().collect(Collectors.toMap(JobOffer::getId, j -> j));
        return PageResponse.of(p, a -> item(a, jobById.get(a.getJobId()), matches.findByUserIdAndJobId(userId, a.getJobId()).orElse(null)));
    }

    @Transactional(readOnly = true)
    public Detail detail(UUID userId, UUID id) {
        return detail(owned(userId, id));
    }

    // ------------------------------------------------------------------ Preparation

    /** Cree le dossier d'une offre et le fait rediger. {@code allowedDocs} : documents autorises par la campagne. */
    @Transactional
    public Detail create(UUID userId, UUID jobId, Collection<UUID> allowedDocs) {
        return detail(prepare(userId, jobId, allowedDocs));
    }

    @Transactional
    public Application prepare(UUID userId, UUID jobId, Collection<UUID> allowedDocs) {
        if (apps.findByUserIdAndJobId(userId, jobId).isPresent()) {
            throw new ApiException(ErrorCode.APPLICATION_EXISTS, "Un dossier existe déjà pour cette offre");
        }
        matches.findByUserIdAndJobId(userId, jobId).orElseThrow(() -> ApiException.notFound("Offre"));
        JobOffer job = jobs.findById(jobId).orElseThrow(() -> ApiException.notFound("Offre"));
        Application a = new Application(userId, jobId);
        a.setRecipient(job.getRecipientEmail());
        a.setChannel(job.getRecipientEmail() != null ? Channel.EMAIL : Channel.MANUAL);
        Document cv = pickCv(userId, job.getFamily(), allowedDocs, language(job));
        if (cv != null) {
            a.setBaseCvId(cv.getId());
            a.setAttachmentIds(List.of(cv.getId()));
        }
        a = apps.save(a);
        record(a, "APPLICATION_CREATED", null, a.getStatus(), null);
        generate(a, job);
        return a;
    }

    @Transactional
    public Detail regenerate(UUID userId, UUID id) {
        Application a = owned(userId, id);
        if (!ApplicationStatus.EDITABLE.contains(a.getStatus())) {
            throw new ApiException(ErrorCode.INVALID_STATE, "Ce dossier ne peut plus être rédigé à nouveau");
        }
        generate(a, jobs.findById(a.getJobId()).orElseThrow(() -> ApiException.notFound("Offre")));
        return detail(a);
    }

    private void generate(Application a, JobOffer job) {
        ApplicationStatus from = a.getStatus();
        a.setStatus(ApplicationStatus.GENERATING);
        ProfileData p = profiles.get(a.getUserId());
        try {
            GenerationInput input = new GenerationInput(CandidateFacts.json(p), job.getTitle(), job.getCompany(),
                    join(job.getLocation(), job.getCountry()), Text.truncate(job.getDescription(), 12000), language(job));
            AiGateway.Outcome out = ai.generate(a.getUserId(), "APPLICATION", input, true);
            GeneratedDraft d = out.result().draft();
            a.setCoverLetter(d.coverLetter());
            a.setEmailSubject(Text.truncate(d.emailSubject(), 300));
            a.setEmailBody(d.emailBody());
            a.setCvVariant(d.cvVariant());
            a.setAnswers(d.answers() == null ? List.of() : d.answers().stream()
                    .map(x -> new Answer(Text.truncate(x.question(), 1000), x.answer(), category(x.category()))).toList());
            a.setFactsUsed(d.factsUsed() == null ? List.of() : d.factsUsed());
            List<String> warnings = new ArrayList<>();
            if (out.notice() != null) warnings.add(out.notice());
            if (d.warnings() != null) warnings.addAll(d.warnings());
            if (d.unknowns() != null) d.unknowns().forEach(u -> warnings.add("Information manquante : " + u));
            if (a.getBaseCvId() == null) warnings.add("Aucun CV dans vos documents : ajoutez-en un pour pouvoir envoyer ce dossier.");
            if (a.getChannel() == Channel.MANUAL) {
                warnings.add("L'offre n'indique pas d'adresse e-mail : postulez depuis le lien de l'offre avec ce dossier, "
                        + "puis marquez-le comme envoyé.");
            }
            a.setWarnings(warnings);
            a.setModelVersion(Text.truncate(out.result().modelVersion(), 80));
            a.setGenerationError(null);
            check(a, p, job);
            a.bumpContentVersion();
            a.invalidateApproval();
            a.setStatus(a.getViolations().isEmpty() ? ApplicationStatus.PENDING_APPROVAL : ApplicationStatus.DRAFT);
            record(a, "APPLICATION_GENERATED", from, a.getStatus(), "rédigé par " + out.provider());
        } catch (RuntimeException e) {
            log.warn("Redaction du dossier {} impossible : {}", a.getId(), e.toString());
            a.setGenerationError(Text.truncate("Rédaction impossible : " + e.getMessage(), 500));
            a.setStatus(ApplicationStatus.FAILED);
            record(a, "APPLICATION_GENERATION_FAILED", from, a.getStatus(), null);
        }
    }

    // ------------------------------------------------------------------ Modification et validation

    @Transactional
    public Detail update(UUID userId, UUID id, UpdateRequest req) {
        Application a = owned(userId, id);
        if (!ApplicationStatus.EDITABLE.contains(a.getStatus())) {
            throw new ApiException(ErrorCode.INVALID_STATE, "Ce dossier ne peut plus être modifié");
        }
        a.setCoverLetter(req.coverLetter());
        a.setEmailSubject(req.emailSubject());
        a.setEmailBody(req.emailBody());
        a.setCvVariant(req.cvVariant());
        a.setAnswers(req.answers());
        String recipient = req.recipient() == null || req.recipient().isBlank() ? null : req.recipient().trim();
        a.setRecipient(recipient);
        a.setChannel(recipient != null ? Channel.EMAIL : Channel.MANUAL);
        if (req.attachmentIds() != null) {
            Set<UUID> ids = new LinkedHashSet<>(req.attachmentIds());
            if (docRepo.findByIdInAndUserId(ids, userId).size() != ids.size()) throw ApiException.notFound("Document");
            a.setAttachmentIds(ids);
            if (a.getBaseCvId() != null && !ids.contains(a.getBaseCvId())) a.setBaseCvId(null);
            if (a.getBaseCvId() == null) {
                docRepo.findByIdInAndUserId(ids, userId).stream().filter(d -> d.getType().isCv()).findFirst()
                        .ifPresent(d -> a.setBaseCvId(d.getId()));
            }
        }
        ApplicationStatus from = a.getStatus();
        check(a, profiles.get(userId), jobs.findById(a.getJobId()).orElse(null));
        a.bumpContentVersion();
        a.invalidateApproval();
        a.setStatus(a.getViolations().isEmpty() ? ApplicationStatus.PENDING_APPROVAL : ApplicationStatus.DRAFT);
        record(a, "APPLICATION_EDITED", from, a.getStatus(), null);
        return detail(a);
    }

    @Transactional
    public Detail approve(UUID userId, UUID id, ApproveRequest req) {
        Application a = owned(userId, id);
        approve(a, req.contentVersion(), req.confirmations() == null ? List.of() : req.confirmations(), "USER");
        return detail(a);
    }

    void approve(Application a, int contentVersion, Collection<ConfirmationType> confirmations, String by) {
        if (a.getContentVersion() != contentVersion) {
            throw new ApiException(ErrorCode.STALE_VERSION, "Le dossier a changé depuis votre lecture : rechargez-le");
        }
        if (!a.getViolations().isEmpty()) {
            throw new ApiException(ErrorCode.BUSINESS_RULE, "Corrigez d'abord les affirmations non confirmées par votre profil");
        }
        if (!a.getStatus().canMoveTo(ApplicationStatus.APPROVED)) {
            throw new ApiException(ErrorCode.INVALID_STATE, "Ce dossier ne peut pas être validé dans son état actuel");
        }
        Set<ConfirmationType> missing = EnumSet.noneOf(ConfirmationType.class);
        missing.addAll(a.getRequiredConfirmations());
        missing.removeAll(confirmations);
        if (!missing.isEmpty()) {
            throw new ApiException(ErrorCode.CONFIRMATION_REQUIRED, "Confirmez les déclarations sensibles : " + missing);
        }
        ApplicationStatus from = a.getStatus();
        a.approve(by, confirmations);
        a.setStatus(ApplicationStatus.APPROVED);
        record(a, "APPLICATION_APPROVED", from, a.getStatus(), "AGENT".equals(by) ? "validé automatiquement selon les règles de la campagne" : null);
    }

    // ------------------------------------------------------------------ Envoi

    /** Mode automatique : validation par l'agent (regles de la campagne verifiees par l'appelant) puis envoi. */
    @Transactional(noRollbackFor = ApiException.class)
    public void autoApproveAndSend(UUID userId, UUID id) {
        Application a = owned(userId, id);
        approve(a, a.getContentVersion(), List.of(), "AGENT");
        apps.saveAndFlush(a);
        send(userId, id, "auto-" + id);
    }

    @Transactional(noRollbackFor = ApiException.class)
    public Detail send(UUID userId, UUID id, String idempotencyKey) {
        Application a = owned(userId, id);
        if (a.getStatus() != ApplicationStatus.APPROVED && a.getStatus() != ApplicationStatus.FAILED) {
            throw new ApiException(ErrorCode.INVALID_STATE, "Seul un dossier validé peut être envoyé");
        }
        if (!a.approvalValid()) throw new ApiException(ErrorCode.APPROVAL_REQUIRED, "Validez le dossier avant de l'envoyer");
        if (a.getChannel() != Channel.EMAIL || a.getRecipient() == null) {
            throw new ApiException(ErrorCode.BUSINESS_RULE,
                    "Pas d'adresse e-mail pour cette offre : postulez depuis le lien de l'offre, puis marquez le dossier comme envoyé");
        }
        if (a.getBaseCvId() == null) throw new ApiException(ErrorCode.BUSINESS_RULE, "Ajoutez votre CV au dossier avant l'envoi");
        if (!mail.canSend(userId)) throw new ApiException(ErrorCode.CONNECTOR_UNAVAILABLE, "Aucune boîte d'envoi connectée");
        String key = idempotencyKey == null || idempotencyKey.isBlank() ? "send-" + a.getId() + "-" + a.getContentVersion() : idempotencyKey;
        if (apps.acquireSendLock(a.getId(), userId, Text.truncate(key, 100), Instant.now()) == 0) {
            throw new ApiException(ErrorCode.SEND_IN_PROGRESS, "Envoi déjà en cours ou déjà effectué");
        }
        a = owned(userId, id);
        List<OutgoingMail.Attachment> files = new ArrayList<>();
        for (Document d : docRepo.findByIdInAndUserId(a.getAttachmentIds(), userId)) {
            files.add(new OutgoingMail.Attachment(d.getFilename(), d.getMimeType(), documents.content(d)));
        }
        if (a.getCoverLetter() != null && !a.getCoverLetter().isBlank()) {
            files.add(new OutgoingMail.Attachment("Lettre_de_motivation.pdf", "application/pdf", LetterPdf.render(a.getCoverLetter())));
        }
        SendResult r = mail.send(userId, new OutgoingMail(a.getRecipient(), a.getEmailSubject(), a.getEmailBody(), files, null));
        ApplicationStatus from = ApplicationStatus.SENDING;
        switch (r.outcome()) {
            case SENT -> {
                a.setStatus(ApplicationStatus.SENT);
                a.setSentAt(Instant.now());
                a.setExternalId(r.externalId());
                a.setThreadId(r.threadId());
                record(a, "APPLICATION_SENT", from, a.getStatus(), "DRY_RUN".equals(mail.mode())
                        ? "mode test : aucun e-mail réellement envoyé" : "envoyé à " + a.getRecipient());
            }
            case REJECTED -> {
                a.setStatus(ApplicationStatus.FAILED);
                a.setSendError(Text.truncate(r.error(), 500));
                record(a, "APPLICATION_SEND_FAILED", from, a.getStatus(), r.error());
            }
            case UNCERTAIN -> {
                a.setStatus(ApplicationStatus.TO_VERIFY);
                a.setSendError(Text.truncate(r.error(), 500));
                record(a, "APPLICATION_SEND_UNCERTAIN", from, a.getStatus(), r.error());
            }
        }
        return detail(a);
    }

    @Transactional
    public Detail verify(UUID userId, UUID id, boolean sent) {
        Application a = owned(userId, id);
        if (a.getStatus() != ApplicationStatus.TO_VERIFY) throw new ApiException(ErrorCode.INVALID_STATE, "Aucun envoi à vérifier");
        ApplicationStatus from = a.getStatus();
        a.setStatus(sent ? ApplicationStatus.SENT : ApplicationStatus.FAILED);
        if (sent && a.getSentAt() == null) a.setSentAt(Instant.now());
        record(a, "APPLICATION_VERIFIED", from, a.getStatus(), null);
        return detail(a);
    }

    /** Correction manuelle : « j'ai postulé moi-même », réponse reçue, entretien, refus, clôture. */
    @Transactional
    public Detail changeStatus(UUID userId, UUID id, StatusRequest req) {
        Application a = owned(userId, id);
        ApplicationStatus target = req.status();
        boolean appliedByHand = target == ApplicationStatus.SENT && EnumSet.of(ApplicationStatus.DRAFT,
                ApplicationStatus.PENDING_APPROVAL, ApplicationStatus.APPROVED, ApplicationStatus.FAILED).contains(a.getStatus());
        if (!ApplicationStatus.MANUAL_TARGETS.contains(target) || !(a.getStatus().canMoveTo(target) || appliedByHand)) {
            throw new ApiException(ErrorCode.INVALID_STATE, "Changement de statut impossible depuis « " + a.getStatus() + " »");
        }
        ApplicationStatus from = a.getStatus();
        a.setStatus(target);
        if (target == ApplicationStatus.SENT && a.getSentAt() == null) a.setSentAt(Instant.now());
        record(a, "APPLICATION_STATUS_CHANGED", from, target, appliedByHand ? "candidature envoyée par vous-même" : req.note());
        return detail(a);
    }

    @Transactional
    public Detail notes(UUID userId, UUID id, String notes) {
        Application a = owned(userId, id);
        a.setNotes(notes);
        return detail(a);
    }

    /** Envois des 24 dernieres heures et de la semaine (quotas des campagnes automatiques). */
    @Transactional(readOnly = true)
    public long sentSince(UUID userId, Instant since) {
        return apps.countSentByUserSince(userId, since);
    }

    // ------------------------------------------------------------------ Outils

    private void check(Application a, ProfileData p, JobOffer job) {
        FactChecker.Result r = FactChecker.check(a.getCoverLetter(), a.getEmailSubject(), a.getEmailBody(), a.getCvVariant(),
                a.getAnswers(), p, job == null ? null : job.getCountry(), job == null ? null : job.getTitle());
        a.setViolations(r.violations());
        a.setRequiredConfirmations(r.requiredConfirmations());
    }

    /** CV du bon type (professionnel ou academique), de preference dans la langue de l'offre, sinon le plus recent. */
    Document pickCv(UUID userId, OpportunityFamily family, Collection<UUID> allowedDocs, String offerLanguage) {
        List<DocumentType> order = family == OpportunityFamily.JOB || family == null
                ? List.of(DocumentType.CV, DocumentType.CV_ACADEMIC) : List.of(DocumentType.CV_ACADEMIC, DocumentType.CV);
        List<Document> candidates = allowedDocs != null && !allowedDocs.isEmpty()
                ? docRepo.findByIdInAndUserId(allowedDocs, userId) : docRepo.findByUserIdOrderByCreatedAtDesc(userId);
        for (DocumentType t : order) {
            Comparator<Document> newest = Comparator.comparingInt(Document::getVersion).thenComparing(Document::getCreatedAt);
            Optional<Document> sameLanguage = candidates.stream().filter(x -> x.getType() == t)
                    .filter(x -> offerLanguage != null && offerLanguage.equals(x.getLanguage())).max(newest);
            if (sameLanguage.isPresent()) return sameLanguage.get();
            Optional<Document> d = candidates.stream().filter(x -> x.getType() == t)
                    .max(newest);
            if (d.isPresent()) return d.get();
        }
        return null;
    }

    /** Langue de redaction : celle de l'offre (francais, allemand ou anglais), a defaut celle du pays. */
    static String language(JobOffer job) {
        String t = " " + Text.fold(Objects.toString(job.getTitle(), "") + " " + Text.truncate(Objects.toString(job.getDescription(), ""), 3000)) + " ";
        int fr = count(t, " le ", " la ", " les ", " et ", " des ", " vous ", " pour ", " avec ");
        int de = count(t, " und ", " der ", " die ", " das ", " mit ", " wir ", " sie ", " fur ");
        int en = count(t, " the ", " and ", " you ", " with ", " our ", " for ", " we ");
        if (fr >= de && fr >= en && fr > 0) return "fr";
        if (de > fr && de >= en) return "de";
        if (en > 0) return "en";
        String c = Objects.toString(job.getCountry(), "");
        return Set.of("MA", "FR", "BE", "LU", "TN", "DZ", "SN", "CI").contains(c) ? "fr" : Set.of("DE", "AT").contains(c) ? "de" : "en";
    }

    private static int count(String t, String... words) {
        int n = 0;
        for (String w : words) for (int i = t.indexOf(w); i >= 0; i = t.indexOf(w, i + 1)) n++;
        return n;
    }

    private static ConfirmationType category(String c) {
        try {
            return c == null || "NONE".equals(c) ? null : ConfirmationType.valueOf(c);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    Application owned(UUID userId, UUID id) {
        return apps.findByIdAndUserId(id, userId).orElseThrow(() -> ApiException.notFound("Dossier"));
    }

    void record(Application a, String action, ApplicationStatus from, ApplicationStatus to, String detail) {
        Map<String, Object> meta = new LinkedHashMap<>();
        meta.put("from", from == null ? "" : from.name());
        meta.put("to", to == null ? "" : to.name());
        if (detail != null) meta.put("detail", detail);
        audit.record(a.getUserId(), action, ENTITY, a.getId(), meta);
    }

    private ListItem item(Application a, JobOffer j, Match m) {
        return new ListItem(a.getId(), a.getJobId(), j == null ? "" : j.getTitle(), j == null ? "" : j.getCompany(),
                j == null ? null : j.getCountry(), a.getStatus(), a.getChannel(), a.getRecipient(),
                m == null ? null : m.getScore(), a.getCreatedAt(), a.getSentAt(), a.getLastMessageAt(), followUpDue(a));
    }

    /** Relance conseillee : envoyee depuis 7 jours, sans reponse, au plus 2 relances espacees de 7 jours. */
    static final java.time.Duration FOLLOW_UP_AFTER = java.time.Duration.ofDays(7);

    static boolean followUpDue(Application a) {
        Instant limit = Instant.now().minus(FOLLOW_UP_AFTER);
        return a.getStatus() == ApplicationStatus.SENT && a.getSentAt() != null && a.getSentAt().isBefore(limit)
                && a.getLastMessageAt() == null && a.getFollowUpCount() < 2
                && (a.getLastFollowUpAt() == null || a.getLastFollowUpAt().isBefore(limit));
    }

    Detail detail(Application a) {
        JobOffer j = jobs.findById(a.getJobId()).orElse(null);
        Match m = matches.findByUserIdAndJobId(a.getUserId(), a.getJobId()).orElse(null);
        List<Document> attached = docRepo.findByIdInAndUserId(a.getAttachmentIds(), a.getUserId());
        DocumentDto base = attached.stream().filter(d -> d.getId().equals(a.getBaseCvId())).findFirst().map(DocumentDto::of).orElse(null);
        List<HistoryEntry> history = auditRepo.findByEntityIdAndUserIdOrderByOccurredAtAsc(a.getId(), a.getUserId()).stream()
                .map(e -> {
                    JsonNode md = Json.read(e.getMetadata(), JsonNode.class, null);
                    return new HistoryEntry(e.getOccurredAt(), e.getAction(), md == null ? null : md.path("from").asText(null),
                            md == null ? null : md.path("to").asText(null), md == null ? null : md.path("detail").asText(null));
                }).toList();
        ListItem i = item(a, j, m);
        List<String> warnings = new ArrayList<>(a.getWarnings());
        if (a.getGenerationError() != null) warnings.add(0, a.getGenerationError());
        return new Detail(i.id(), i.jobId(), i.jobTitle(), i.company(), i.country(), i.status(), i.channel(), i.recipient(),
                i.score(), i.createdAt(), i.sentAt(), i.lastMessageAt(), i.followUpDue(), j == null ? null : JobService.detail(j, m, a),
                nz(a.getCoverLetter()), nz(a.getEmailSubject()), nz(a.getEmailBody()), nz(a.getCvVariant()), a.getAnswers(), base,
                attached.stream().map(DocumentDto::of).toList(), warnings, a.getViolations(), a.getFactsUsed(),
                a.getRequiredConfirmations(), a.getContentVersion(), a.getApprovedVersion(), a.getApprovedAt(), a.getModelVersion(),
                a.getNotes(), history,
                messages.findByApplicationIdAndUserIdOrderByReceivedAtAsc(a.getId(), a.getUserId()).stream().map(MessageDto::of).toList(),
                a.getSendError(), a.getExternalId(), a.getInterviewAt(), a.getInterviewNote());
    }

    private static String nz(String s) { return s == null ? "" : s; }

    private static String join(String a, String b) { return a == null ? b : b == null ? a : a + ", " + b; }

    static Instant startOfDay() { return LocalDate.now(ZoneOffset.UTC).atStartOfDay().toInstant(ZoneOffset.UTC); }
}
