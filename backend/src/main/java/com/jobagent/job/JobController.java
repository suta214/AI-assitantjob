package com.jobagent.job;

import com.jobagent.common.PageResponse;
import com.jobagent.config.CurrentUser;
import com.jobagent.matching.Decision;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/jobs")
public class JobController {
    private static final int PREVIEW_LIMIT = 20;
    private static final long PREVIEW_WINDOW_MS = 10 * 60 * 1000L;

    private final JobService service;
    private final OfferPageReader reader;
    /** Limite simple par utilisateur : PREVIEW_LIMIT lectures de page par fenetre de 10 minutes. */
    private final Map<UUID, java.util.Deque<Long>> previewCalls = new java.util.concurrent.ConcurrentHashMap<>();

    public JobController(JobService service, OfferPageReader reader) {
        this.service = service;
        this.reader = reader;
    }

    public record PreviewRequest(@jakarta.validation.constraints.NotBlank @jakarta.validation.constraints.Size(max = 1000) String url) {}

    /** Lit la page de l'annonce et propose les champs de l'import (a relire par l'utilisateur). */
    @PostMapping("/preview")
    public OfferPageReader.OfferPreview preview(@Valid @RequestBody PreviewRequest req) {
        UUID u = CurrentUser.id();
        long now = System.currentTimeMillis();
        java.util.Deque<Long> calls = previewCalls.computeIfAbsent(u, k -> new java.util.ArrayDeque<>());
        synchronized (calls) {
            while (!calls.isEmpty() && now - calls.peekFirst() > PREVIEW_WINDOW_MS) calls.pollFirst();
            if (calls.size() >= PREVIEW_LIMIT) {
                throw new com.jobagent.common.ApiException(com.jobagent.common.ErrorCode.RATE_LIMITED,
                        "Trop de lectures d'annonces en peu de temps. Réessayez dans quelques minutes.");
            }
            calls.addLast(now);
        }
        return reader.read(req.url());
    }

    @GetMapping
    public PageResponse<JobDtos.JobListItem> list(@RequestParam(required = false) String q,
                                                  @RequestParam(required = false) String country,
                                                  @RequestParam(required = false) OpportunityFamily family,
                                                  @RequestParam(required = false) Integer minScore,
                                                  @RequestParam(required = false) VisaStatus visa,
                                                  @RequestParam(required = false) Decision decision,
                                                  @RequestParam(required = false) Boolean saved,
                                                  @RequestParam(defaultValue = "false") boolean includeExpired,
                                                  @RequestParam(defaultValue = "score") String sort,
                                                  @RequestParam(required = false) Integer page,
                                                  @RequestParam(required = false) Integer size) {
        return service.search(CurrentUser.id(), q, country, family, minScore, visa, decision, saved, includeExpired, sort, page, size);
    }

    @GetMapping("/{id}")
    public JobDtos.JobDetail get(@PathVariable UUID id) {
        return service.detail(CurrentUser.id(), id);
    }

    @PostMapping("/import")
    public ResponseEntity<JobDtos.JobDetail> importJob(@Valid @RequestBody JobDtos.ImportRequest req) {
        JobService.ImportResult r = service.importManual(CurrentUser.id(), req);
        return ResponseEntity.status(r.created() ? HttpStatus.CREATED : HttpStatus.OK).body(r.job());
    }

    @PostMapping("/{id}/match")
    public JobDtos.MatchDto match(@PathVariable UUID id) {
        return service.rematch(CurrentUser.id(), id);
    }

    @PutMapping("/{id}/saved")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void saved(@PathVariable UUID id, @RequestBody Map<String, Boolean> body) {
        service.flag(CurrentUser.id(), id, Boolean.TRUE.equals(body.get("saved")), null);
    }

    @PutMapping("/{id}/archived")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void archived(@PathVariable UUID id, @RequestBody Map<String, Boolean> body) {
        service.flag(CurrentUser.id(), id, null, Boolean.TRUE.equals(body.get("archived")));
    }
}
