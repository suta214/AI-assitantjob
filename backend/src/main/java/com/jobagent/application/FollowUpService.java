package com.jobagent.application;

import com.jobagent.application.ApplicationDtos.*;
import com.jobagent.common.ApiException;
import com.jobagent.common.ErrorCode;
import com.jobagent.common.Text;
import com.jobagent.job.JobOffer;
import com.jobagent.job.JobOfferRepository;
import com.jobagent.mail.MailGateway;
import com.jobagent.mail.OutgoingMail;
import com.jobagent.mail.SendResult;
import com.jobagent.profile.ProfileService;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.*;

/** S7 : reponses recues, relances, entretiens et echeances d'une candidature. */
@Service
public class FollowUpService {
    private final ApplicationService applications;
    private final ApplicationRepository apps;
    private final MessageRepository messages;
    private final JobOfferRepository jobs;
    private final ProfileService profiles;
    private final MailGateway mail;
    private final JdbcTemplate jdbc;

    public FollowUpService(ApplicationService applications, ApplicationRepository apps, MessageRepository messages,
                           JobOfferRepository jobs, ProfileService profiles, MailGateway mail, JdbcTemplate jdbc) {
        this.applications = applications;
        this.apps = apps;
        this.messages = messages;
        this.jobs = jobs;
        this.profiles = profiles;
        this.mail = mail;
        this.jdbc = jdbc;
    }

    // ------------------------------------------------------------------ Relances

    @Transactional(readOnly = true)
    public FollowUpDraft draft(UUID userId, UUID id) {
        Application a = applications.owned(userId, id);
        if (a.getStatus() != ApplicationStatus.SENT) {
            throw new ApiException(ErrorCode.INVALID_STATE, "Une relance n'est possible qu'après l'envoi, sans réponse reçue");
        }
        JobOffer job = jobs.findById(a.getJobId()).orElse(null);
        String title = job == null ? "le poste" : job.getTitle();
        String name = Objects.toString(profiles.get(userId).fullName(), "").trim();
        String sent = a.getSentAt() == null ? "" : java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy")
                .withZone(java.time.ZoneOffset.UTC).format(a.getSentAt());
        return switch (job == null ? "fr" : ApplicationService.language(job)) {
            case "en" -> new FollowUpDraft("Follow-up - Application for " + title,
                    "Dear Hiring Team,\n\nI applied for the position of " + title + (sent.isEmpty() ? "" : " on " + sent)
                            + " and would like to know whether my application is still under consideration. "
                            + "I remain very interested in this opportunity and would be glad to provide any further information.\n\n"
                            + "Kind regards,\n" + name);
            case "de" -> new FollowUpDraft("Nachfrage - Bewerbung als " + title,
                    "Sehr geehrte Damen und Herren,\n\nich habe mich" + (sent.isEmpty() ? "" : " am " + sent) + " um die Stelle als "
                            + title + " beworben und möchte mich nach dem Stand meiner Bewerbung erkundigen. "
                            + "Ich bin weiterhin sehr an dieser Stelle interessiert und sende Ihnen gerne weitere Unterlagen.\n\n"
                            + "Mit freundlichen Grüßen\n" + name);
            default -> new FollowUpDraft("Relance - Candidature au poste de " + title,
                    "Madame, Monsieur,\n\nJe me permets de revenir vers vous au sujet de ma candidature au poste de " + title
                            + (sent.isEmpty() ? "" : ", envoyée le " + sent) + ". Je souhaiterais savoir si elle est toujours à l'étude. "
                            + "Ce poste m'intéresse toujours vivement et je reste à votre écoute pour tout complément.\n\n"
                            + "Cordialement,\n" + name);
        };
    }

    @Transactional(noRollbackFor = ApiException.class)
    public Detail sendFollowUp(UUID userId, UUID id, FollowUpDraft draft, String idempotencyKey) {
        Application a = applications.owned(userId, id);
        String key = Text.truncate(Text.isBlank(idempotencyKey) ? "fu-" + id + "-" + a.getFollowUpCount() : idempotencyKey, 100);
        if (messages.findByIdempotencyKey(key).isPresent()) return applications.detail(a);
        if (a.getStatus() != ApplicationStatus.SENT) {
            throw new ApiException(ErrorCode.INVALID_STATE, "Une relance n'est possible qu'après l'envoi, sans réponse reçue");
        }
        if (a.getFollowUpCount() >= 2) throw new ApiException(ErrorCode.BUSINESS_RULE, "Deux relances ont déjà été envoyées");
        if (a.getChannel() != Channel.EMAIL || a.getRecipient() == null) {
            throw new ApiException(ErrorCode.BUSINESS_RULE, "Pas d'adresse e-mail : relancez depuis le site de l'offre");
        }
        if (!mail.canSend(userId)) throw new ApiException(ErrorCode.CONNECTOR_UNAVAILABLE, "Aucune boîte d'envoi connectée");
        SendResult r = mail.send(userId, new OutgoingMail(a.getRecipient(), draft.subject(), draft.body(), List.of(), a.getThreadId()));
        if (r.outcome() != SendResult.Outcome.SENT) {
            throw new ApiException(ErrorCode.BUSINESS_RULE, "La relance n'a pas pu être envoyée : " + Objects.toString(r.error(), "erreur inconnue"));
        }
        Message m = new Message(a.getId(), userId, Message.Direction.OUTBOUND, "FOLLOW_UP", Text.truncate(draft.subject(), 500),
                draft.body(), Instant.now());
        m.setIdempotencyKey(key);
        m.setExternalId(r.externalId());
        messages.save(m);
        a.recordFollowUp();
        boolean test = r.externalId() != null && r.externalId().startsWith("dryrun-");
        applications.record(a, "APPLICATION_FOLLOW_UP_SENT", a.getStatus(), a.getStatus(),
                test ? "mode test : aucun e-mail réellement envoyé" : "relance envoyée à " + a.getRecipient());
        return applications.detail(a);
    }

    // ------------------------------------------------------------------ Reponses recues

    @Transactional
    public MessageDto addMessage(UUID userId, UUID id, ManualMessageRequest req) {
        Application a = applications.owned(userId, id);
        Instant at = req.receivedAt() == null || req.receivedAt().isAfter(Instant.now()) ? Instant.now() : req.receivedAt();
        Message m = new Message(a.getId(), userId, Message.Direction.INBOUND, "MANUAL", Text.truncate(req.subject(), 500),
                req.body(), at);
        m.setSuggestedClassification(MessageClassifier.suggest(req.subject(), req.body()));
        messages.save(m);
        if (a.getLastMessageAt() == null || at.isAfter(a.getLastMessageAt())) a.setLastMessageAt(at);
        applications.record(a, "APPLICATION_MESSAGE_RECEIVED", a.getStatus(), a.getStatus(), Text.truncate(req.subject(), 200));
        return MessageDto.of(m);
    }

    /** Confirmation du classement : met a jour le statut de la candidature (refus, entretien, reponse). */
    @Transactional
    public Detail classify(UUID userId, UUID messageId, Message.Classification c) {
        Message m = messages.findByIdAndUserId(messageId, userId).orElseThrow(() -> ApiException.notFound("Message"));
        Application a = applications.owned(userId, m.getApplicationId());
        m.confirm(c);
        ApplicationStatus target = switch (c) {
            case REJECTION -> ApplicationStatus.REJECTED;
            case INTERVIEW -> ApplicationStatus.INTERVIEW;
            case INFO_REQUEST, OTHER -> ApplicationStatus.REPLIED;
            case ACKNOWLEDGEMENT -> null;
        };
        ApplicationStatus from = a.getStatus();
        if (target != null && target != from && from.canMoveTo(target)) {
            a.setStatus(target);
            applications.record(a, "APPLICATION_STATUS_CHANGED", from, target, "d'après la réponse reçue");
        }
        return applications.detail(a);
    }

    @Transactional
    public Detail setInterview(UUID userId, UUID id, InterviewRequest req) {
        Application a = applications.owned(userId, id);
        a.setInterviewAt(req.at());
        a.setInterviewNote(Text.isBlank(req.note()) ? null : req.note().trim());
        ApplicationStatus from = a.getStatus();
        if (req.at() != null && from != ApplicationStatus.INTERVIEW && from.canMoveTo(ApplicationStatus.INTERVIEW)) {
            a.setStatus(ApplicationStatus.INTERVIEW);
        }
        applications.record(a, "APPLICATION_INTERVIEW_SET", from, a.getStatus(), req.at() == null ? "entretien retiré" : null);
        return applications.detail(a);
    }

    // ------------------------------------------------------------------ Echeances

    /** Agenda : entretiens, dates limites des opportunites suivies, relances conseillees (30 jours a venir, 7 passes). */
    @Transactional(readOnly = true)
    public List<AgendaItem> agenda(UUID userId) {
        Instant now = Instant.now(), from = now.minus(Duration.ofDays(7)), to = now.plus(Duration.ofDays(60));
        List<AgendaItem> items = new ArrayList<>();
        jdbc.query("""
                SELECT a.id, a.interview_at, a.interview_note, j.title, j.company FROM app.applications a
                JOIN app.job_offers j ON j.id = a.job_id
                WHERE a.user_id = ? AND a.interview_at BETWEEN ? AND ? AND a.status NOT IN ('REJECTED','CLOSED')""",
                rs -> {
                    Instant at = rs.getTimestamp(2).toInstant();
                    items.add(new AgendaItem("INTERVIEW", at, "Entretien : " + rs.getString(4),
                            join(rs.getString(5), rs.getString(3)), "/applications/" + rs.getString(1), at.isBefore(now)));
                }, userId, Timestamp.from(from), Timestamp.from(to));
        jdbc.query("""
                SELECT j.id, j.deadline_at, j.title, j.company, a.id, a.status FROM app.matches m
                JOIN app.job_offers j ON j.id = m.job_id
                LEFT JOIN app.applications a ON a.job_id = j.id AND a.user_id = m.user_id
                WHERE m.user_id = ? AND j.deadline_at BETWEEN ? AND ? AND m.decision <> 'BLOCKED'
                  AND (m.saved = TRUE OR (a.id IS NOT NULL AND a.status NOT IN ('SENT','REPLIED','INTERVIEW','REJECTED','CLOSED')))""",
                rs -> {
                    Instant at = rs.getTimestamp(2).toInstant();
                    String app = rs.getString(5);
                    items.add(new AgendaItem("DEADLINE", at, "Date limite : " + rs.getString(3),
                            Objects.toString(rs.getString(4), "") + (app == null ? " — dossier pas encore préparé" : ""),
                            app == null ? "/jobs/" + rs.getString(1) : "/applications/" + app, at.isBefore(now)));
                }, userId, Timestamp.from(from), Timestamp.from(to));
        for (Application a : apps.findByUserIdAndStatusIn(userId, List.of(ApplicationStatus.SENT))) {
            if (!ApplicationService.followUpDue(a)) continue;
            JobOffer j = jobs.findById(a.getJobId()).orElse(null);
            items.add(new AgendaItem("FOLLOW_UP", a.getSentAt().plus(ApplicationService.FOLLOW_UP_AFTER),
                    "Relance conseillée : " + (j == null ? "candidature" : j.getTitle()),
                    j == null ? "" : Objects.toString(j.getCompany(), ""), "/applications/" + a.getId(), true));
        }
        items.sort(Comparator.comparing(AgendaItem::at));
        return items;
    }

    private static String join(String a, String b) {
        return Text.isBlank(b) ? Objects.toString(a, "") : Objects.toString(a, "") + " — " + b;
    }
}
