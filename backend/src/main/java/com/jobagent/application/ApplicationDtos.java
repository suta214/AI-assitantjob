package com.jobagent.application;

import com.jobagent.document.DocumentDto;
import com.jobagent.job.JobDtos;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class ApplicationDtos {
    private ApplicationDtos() {}

    public record CreateRequest(@NotNull UUID jobId) {}

    public record ListItem(UUID id, UUID jobId, String jobTitle, String company, String country, ApplicationStatus status,
                           Channel channel, String recipient, Integer score, Instant createdAt, Instant sentAt,
                           Instant lastMessageAt, boolean followUpDue) {}

    public record HistoryEntry(Instant at, String action, String fromStatus, String toStatus, String detail) {}

    public record Detail(UUID id, UUID jobId, String jobTitle, String company, String country, ApplicationStatus status,
                         Channel channel, String recipient, Integer score, Instant createdAt, Instant sentAt,
                         Instant lastMessageAt, boolean followUpDue, JobDtos.JobDetail job, String coverLetter,
                         String emailSubject, String emailBody, String cvVariant, List<Answer> answers, DocumentDto baseCv,
                         List<DocumentDto> attachments, List<String> warnings, List<String> violations, List<String> factsUsed,
                         List<ConfirmationType> requiredConfirmations, int contentVersion, Integer approvedVersion,
                         Instant approvedAt, String modelVersion, String notes, List<HistoryEntry> history,
                         List<MessageDto> messages, String sendError, String externalId, Instant interviewAt,
                         String interviewNote) {}

    public record MessageDto(UUID id, Message.Direction direction, String subject, String snippet, Instant receivedAt,
                             Message.Classification classification, Message.Classification suggestedClassification,
                             boolean confirmed) {
        static MessageDto of(Message m) {
            return new MessageDto(m.getId(), m.getDirection(), m.getSubject(), m.getSnippet(), m.getReceivedAt(),
                    m.getClassification(), m.getSuggestedClassification(), m.isConfirmed());
        }
    }

    public record FollowUpDraft(@NotBlank @Size(max = 300) String subject, @NotBlank @Size(max = 10000) String body) {}

    public record ManualMessageRequest(@Size(max = 500) String subject, @NotBlank @Size(max = 20000) String body,
                                       Instant receivedAt) {}

    public record ClassificationRequest(@NotNull Message.Classification classification) {}

    public record InterviewRequest(Instant at, @Size(max = 500) String note) {}

    public record AgendaItem(String type, Instant at, String title, String detail, String link, boolean overdue) {}

    public record UpdateRequest(@Size(max = 20000) String coverLetter, @Size(max = 300) String emailSubject,
                                @Size(max = 10000) String emailBody, @Valid @Size(max = 30) List<Answer> answers,
                                @Size(max = 20000) String cvVariant, @Email @Size(max = 320) String recipient,
                                @Size(max = 10) List<UUID> attachmentIds) {}

    public record ApproveRequest(@NotNull Integer contentVersion, List<ConfirmationType> confirmations) {}

    public record VerifyRequest(boolean sent) {}

    public record StatusRequest(@NotNull ApplicationStatus status, @Size(max = 1000) String note) {}

    public record NotesRequest(@Size(max = 5000) String notes) {}
}
