package com.jobagent.application;

import com.fasterxml.jackson.core.type.TypeReference;
import com.jobagent.common.Hashing;
import com.jobagent.common.Json;
import jakarta.persistence.*;

import java.time.Instant;
import java.util.*;

@Entity
@Table(name = "applications")
public class Application {
    @Id
    private UUID id = UUID.randomUUID();
    private UUID userId;
    private UUID jobId;
    @Enumerated(EnumType.STRING)
    private ApplicationStatus status = ApplicationStatus.SELECTED;
    @Enumerated(EnumType.STRING)
    private Channel channel = Channel.EMAIL;
    private String recipient;
    @Column(columnDefinition = "TEXT")
    private String coverLetter;
    private String emailSubject;
    @Column(columnDefinition = "TEXT")
    private String emailBody;
    @Column(columnDefinition = "TEXT")
    private String cvVariant;
    @Column(columnDefinition = "TEXT")
    private String answers;
    @Column(columnDefinition = "TEXT")
    private String warnings;
    @Column(columnDefinition = "TEXT")
    private String violations;
    @Column(columnDefinition = "TEXT")
    private String factsUsed;
    @Column(columnDefinition = "TEXT")
    private String requiredConfirmations;
    @Column(columnDefinition = "TEXT")
    private String confirmations;
    private int contentVersion;
    private Integer approvedVersion;
    private String approvedHash;
    private Instant approvedAt;
    private String approvedBy;
    private String modelVersion;
    @Column(columnDefinition = "TEXT")
    private String notes;
    private UUID baseCvId;
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "application_documents", joinColumns = @JoinColumn(name = "application_id"))
    @Column(name = "document_id")
    private Set<UUID> attachmentIds = new LinkedHashSet<>();
    private String idempotencyKey;
    private Instant sendAttemptedAt;
    private Instant sentAt;
    private String externalId;
    private String threadId;
    private String sendError;
    private int followUpCount;
    private Instant lastFollowUpAt;
    private Instant lastMessageAt;
    private Instant interviewAt;
    private String interviewNote;
    private String generationError;
    private Instant createdAt = Instant.now();
    private Instant updatedAt = Instant.now();
    @Version
    private long rowVersion;

    protected Application() {}

    public Application(UUID userId, UUID jobId) {
        this.userId = userId;
        this.jobId = jobId;
    }

    @PreUpdate
    void touch() { updatedAt = Instant.now(); }

    /** Empreinte du contenu soumis a approbation : toute modification invalide l'approbation. */
    public String contentHash() {
        return Hashing.sha256(Json.write(Arrays.asList(recipient, coverLetter, emailSubject, emailBody, cvVariant,
                answers, String.valueOf(new TreeSet<>(attachmentIds)), String.valueOf(baseCvId))));
    }

    public boolean approvalValid() {
        return approvedVersion != null && approvedVersion == contentVersion && contentHash().equals(approvedHash);
    }

    public void invalidateApproval() {
        approvedVersion = null;
        approvedHash = null;
        approvedAt = null;
        approvedBy = null;
        confirmations = null;
    }

    private static final TypeReference<List<String>> STRINGS = new TypeReference<>() {};

    public UUID getId() { return id; }
    public UUID getUserId() { return userId; }
    public UUID getJobId() { return jobId; }
    public ApplicationStatus getStatus() { return status; }
    public void setStatus(ApplicationStatus status) { this.status = status; }
    public Channel getChannel() { return channel; }
    public void setChannel(Channel channel) { this.channel = channel; }
    public String getRecipient() { return recipient; }
    public void setRecipient(String recipient) { this.recipient = recipient; }
    public String getCoverLetter() { return coverLetter; }
    public void setCoverLetter(String coverLetter) { this.coverLetter = coverLetter; }
    public String getEmailSubject() { return emailSubject; }
    public void setEmailSubject(String emailSubject) { this.emailSubject = emailSubject; }
    public String getEmailBody() { return emailBody; }
    public void setEmailBody(String emailBody) { this.emailBody = emailBody; }
    public String getCvVariant() { return cvVariant; }
    public void setCvVariant(String cvVariant) { this.cvVariant = cvVariant; }
    public List<Answer> getAnswers() { return Json.read(answers, new TypeReference<List<Answer>>() {}, List.of()); }
    public void setAnswers(List<Answer> a) { this.answers = Json.write(a == null ? List.of() : a); }
    public List<String> getWarnings() { return Json.read(warnings, STRINGS, List.of()); }
    public void setWarnings(List<String> w) { this.warnings = Json.write(w); }
    public List<String> getViolations() { return Json.read(violations, STRINGS, List.of()); }
    public void setViolations(List<String> v) { this.violations = Json.write(v); }
    public List<String> getFactsUsed() { return Json.read(factsUsed, STRINGS, List.of()); }
    public void setFactsUsed(List<String> f) { this.factsUsed = Json.write(f); }
    public List<ConfirmationType> getRequiredConfirmations() {
        return Json.read(requiredConfirmations, new TypeReference<List<ConfirmationType>>() {}, List.of());
    }
    public void setRequiredConfirmations(Collection<ConfirmationType> c) { this.requiredConfirmations = Json.write(new ArrayList<>(c)); }
    public List<ConfirmationType> getConfirmations() {
        return Json.read(confirmations, new TypeReference<List<ConfirmationType>>() {}, List.of());
    }
    public int getContentVersion() { return contentVersion; }
    public void bumpContentVersion() { this.contentVersion++; }
    public Integer getApprovedVersion() { return approvedVersion; }
    public Instant getApprovedAt() { return approvedAt; }
    public String getApprovedBy() { return approvedBy; }

    public void approve(String by, Collection<ConfirmationType> confirmed) {
        this.approvedVersion = contentVersion;
        this.approvedHash = contentHash();
        this.approvedAt = Instant.now();
        this.approvedBy = by;
        this.confirmations = Json.write(new ArrayList<>(confirmed));
    }

    public String getModelVersion() { return modelVersion; }
    public void setModelVersion(String modelVersion) { this.modelVersion = modelVersion; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
    public UUID getBaseCvId() { return baseCvId; }
    public void setBaseCvId(UUID baseCvId) { this.baseCvId = baseCvId; }
    public Set<UUID> getAttachmentIds() { return attachmentIds; }
    public void setAttachmentIds(Collection<UUID> ids) { this.attachmentIds = new LinkedHashSet<>(ids); }
    public String getIdempotencyKey() { return idempotencyKey; }
    public Instant getSendAttemptedAt() { return sendAttemptedAt; }
    public Instant getSentAt() { return sentAt; }
    public void setSentAt(Instant sentAt) { this.sentAt = sentAt; }
    public String getExternalId() { return externalId; }
    public void setExternalId(String externalId) { this.externalId = externalId; }
    public String getThreadId() { return threadId; }
    public void setThreadId(String threadId) { this.threadId = threadId; }
    public String getSendError() { return sendError; }
    public void setSendError(String sendError) { this.sendError = sendError; }
    public int getFollowUpCount() { return followUpCount; }
    public void recordFollowUp() { this.followUpCount++; this.lastFollowUpAt = Instant.now(); }
    public Instant getLastFollowUpAt() { return lastFollowUpAt; }
    public Instant getLastMessageAt() { return lastMessageAt; }
    public Instant getInterviewAt() { return interviewAt; }
    public void setInterviewAt(Instant interviewAt) { this.interviewAt = interviewAt; }
    public String getInterviewNote() { return interviewNote; }
    public void setInterviewNote(String interviewNote) { this.interviewNote = interviewNote; }
    public void setLastMessageAt(Instant lastMessageAt) { this.lastMessageAt = lastMessageAt; }
    public String getGenerationError() { return generationError; }
    public void setGenerationError(String generationError) { this.generationError = generationError; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
