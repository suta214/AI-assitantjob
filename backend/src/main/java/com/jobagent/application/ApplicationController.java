package com.jobagent.application;

import com.jobagent.application.ApplicationDtos.*;
import com.jobagent.common.PageResponse;
import com.jobagent.config.CurrentUser;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/** Dossiers de candidature de l'utilisatrice connectee (isolation par compte dans le service). */
@RestController
@RequestMapping("/api/applications")
public class ApplicationController {
    private final ApplicationService service;

    public ApplicationController(ApplicationService service) { this.service = service; }

    @GetMapping
    public PageResponse<ListItem> list(@RequestParam(required = false) List<ApplicationStatus> status,
                                       @RequestParam(defaultValue = "0") int page,
                                       @RequestParam(defaultValue = "20") int size) {
        return service.list(CurrentUser.id(), status, page, size);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Detail create(@Valid @RequestBody CreateRequest req) {
        return service.create(CurrentUser.id(), req.jobId(), null);
    }

    @GetMapping("/{id}")
    public Detail get(@PathVariable UUID id) { return service.detail(CurrentUser.id(), id); }

    @PutMapping("/{id}")
    public Detail update(@PathVariable UUID id, @Valid @RequestBody UpdateRequest req) {
        return service.update(CurrentUser.id(), id, req);
    }

    @PatchMapping("/{id}/notes")
    public Detail notes(@PathVariable UUID id, @Valid @RequestBody NotesRequest req) {
        return service.notes(CurrentUser.id(), id, req.notes());
    }

    @PostMapping("/{id}/regenerate")
    public Detail regenerate(@PathVariable UUID id) { return service.regenerate(CurrentUser.id(), id); }

    @PostMapping("/{id}/approve")
    public Detail approve(@PathVariable UUID id, @Valid @RequestBody ApproveRequest req) {
        return service.approve(CurrentUser.id(), id, req);
    }

    @PostMapping("/{id}/send")
    public Detail send(@PathVariable UUID id, @RequestHeader(value = "Idempotency-Key", required = false) String key) {
        return service.send(CurrentUser.id(), id, key);
    }

    @PostMapping("/{id}/verify")
    public Detail verify(@PathVariable UUID id, @RequestBody VerifyRequest req) {
        return service.verify(CurrentUser.id(), id, req.sent());
    }

    @PostMapping("/{id}/status")
    public Detail status(@PathVariable UUID id, @Valid @RequestBody StatusRequest req) {
        return service.changeStatus(CurrentUser.id(), id, req);
    }
}
