package com.jobagent.application;

import com.jobagent.application.ApplicationDtos.*;
import com.jobagent.config.CurrentUser;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/** S7 : relances, reponses, entretiens et agenda. */
@RestController
public class FollowUpController {
    private final FollowUpService service;

    public FollowUpController(FollowUpService service) { this.service = service; }

    @PostMapping("/api/applications/{id}/follow-up/draft")
    public FollowUpDraft draft(@PathVariable UUID id) {
        return service.draft(CurrentUser.id(), id);
    }

    @PostMapping("/api/applications/{id}/follow-up/send")
    public Detail sendFollowUp(@PathVariable UUID id, @Valid @RequestBody FollowUpDraft draft,
                               @RequestHeader(value = "Idempotency-Key", required = false) String key) {
        return service.sendFollowUp(CurrentUser.id(), id, draft, key);
    }

    @PostMapping("/api/applications/{id}/messages")
    @ResponseStatus(HttpStatus.CREATED)
    public MessageDto addMessage(@PathVariable UUID id, @Valid @RequestBody ManualMessageRequest req) {
        return service.addMessage(CurrentUser.id(), id, req);
    }

    @PostMapping("/api/messages/{id}/classification")
    public Detail classify(@PathVariable UUID id, @Valid @RequestBody ClassificationRequest req) {
        return service.classify(CurrentUser.id(), id, req.classification());
    }

    @PutMapping("/api/applications/{id}/interview")
    public Detail interview(@PathVariable UUID id, @Valid @RequestBody InterviewRequest req) {
        return service.setInterview(CurrentUser.id(), id, req);
    }

    @GetMapping("/api/agenda")
    public List<AgendaItem> agenda() {
        return service.agenda(CurrentUser.id());
    }
}
