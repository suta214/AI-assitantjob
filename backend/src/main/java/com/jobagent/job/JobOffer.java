package com.jobagent.job;

import com.fasterxml.jackson.core.type.TypeReference;
import com.jobagent.common.Json;
import com.jobagent.matching.Languages;
import jakarta.persistence.*;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "job_offers")
public class JobOffer {
    @Id
    private UUID id = UUID.randomUUID();
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "source_id")
    private Source source;
    /** Renseigne pour les imports manuels : l'offre n'est visible que par son auteur. */
    private UUID ownerUserId;
    private String externalId;
    private String canonicalUrl;
    private String title;
    private String company;
    private String location;
    private String country;
    @Enumerated(EnumType.STRING)
    private RemoteType remoteType = RemoteType.UNKNOWN;
    @Enumerated(EnumType.STRING)
    private ContractType contractType;
    @Column(columnDefinition = "TEXT")
    private String description;
    private String recipientEmail;
    @Enumerated(EnumType.STRING)
    private VisaStatus visaStatus = VisaStatus.UNKNOWN;
    @Column(columnDefinition = "TEXT")
    private String languageRequirements;
    private Instant publishedAt;
    private Instant expiresAt;
    private boolean expired;
    private Instant collectedAt = Instant.now();
    @Enumerated(EnumType.STRING)
    private OpportunityFamily family = OpportunityFamily.JOB;
    /** Categorie fine : type de contrat pour un emploi (CDI, INTERNSHIP...), niveau pour l academique (MASTER...). */
    private String category;
    @Enumerated(EnumType.STRING)
    private Availability availability = Availability.TO_VERIFY;
    /** Date limite de candidature, uniquement si la source la publie : jamais estimee. */
    private Instant deadlineAt;
    private Instant lastVerifiedAt;
    /** Details propres a la famille (frais, langue d enseignement, rentree...), en JSON. */
    @Column(columnDefinition = "TEXT")
    private String details;

    @PrePersist
    @PreUpdate
    void syncOpportunityFields() {
        if (category == null && contractType != null) category = contractType.name();
        if (expired) availability = Availability.CLOSED;
    }

    /** La page de l offre a ete lue avec succes a cet instant : elle etait en ligne. */
    public void markVerifiedOpen(Instant at) {
        this.lastVerifiedAt = at;
        this.availability = expired ? Availability.CLOSED : Availability.OPEN;
    }

    public OpportunityFamily getFamily() { return family; }
    public void setFamily(OpportunityFamily family) { this.family = family == null ? OpportunityFamily.JOB : family; }
    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
    public Availability getAvailability() { return availability; }
    public void setAvailability(Availability availability) { this.availability = availability; }
    public Instant getDeadlineAt() { return deadlineAt; }
    public void setDeadlineAt(Instant deadlineAt) { this.deadlineAt = deadlineAt; }
    public Instant getLastVerifiedAt() { return lastVerifiedAt; }
    public String getDetails() { return details; }
    public void setDetails(String details) { this.details = details; }

    protected JobOffer() {}

    public JobOffer(Source source, UUID ownerUserId, String externalId, String canonicalUrl) {
        this.source = source;
        this.ownerUserId = ownerUserId;
        this.externalId = externalId;
        this.canonicalUrl = canonicalUrl;
    }

    public UUID getId() { return id; }
    public Source getSource() { return source; }
    public UUID getOwnerUserId() { return ownerUserId; }
    public String getExternalId() { return externalId; }
    public String getCanonicalUrl() { return canonicalUrl; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getCompany() { return company; }
    public void setCompany(String company) { this.company = company; }
    public String getLocation() { return location; }
    public void setLocation(String location) { this.location = location; }
    public String getCountry() { return country; }
    public void setCountry(String country) { this.country = country; }
    public RemoteType getRemoteType() { return remoteType; }
    public void setRemoteType(RemoteType remoteType) { this.remoteType = remoteType; }
    public ContractType getContractType() { return contractType; }
    public void setContractType(ContractType contractType) { this.contractType = contractType; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getRecipientEmail() { return recipientEmail; }
    public void setRecipientEmail(String recipientEmail) { this.recipientEmail = recipientEmail; }
    public VisaStatus getVisaStatus() { return visaStatus; }
    public void setVisaStatus(VisaStatus visaStatus) { this.visaStatus = visaStatus; }
    public Instant getPublishedAt() { return publishedAt; }
    public void setPublishedAt(Instant publishedAt) { this.publishedAt = publishedAt; }
    public Instant getExpiresAt() { return expiresAt; }
    public void setExpiresAt(Instant expiresAt) { this.expiresAt = expiresAt; }
    public boolean isExpired() { return expired || (expiresAt != null && expiresAt.isBefore(Instant.now())); }
    public void setExpired(boolean expired) { this.expired = expired; }
    public Instant getCollectedAt() { return collectedAt; }

    public List<Languages.Requirement> getLanguageRequirements() {
        return Json.read(languageRequirements, new TypeReference<List<Languages.Requirement>>() {}, List.of());
    }

    public void setLanguageRequirements(List<Languages.Requirement> reqs) {
        this.languageRequirements = Json.write(reqs);
    }
}
