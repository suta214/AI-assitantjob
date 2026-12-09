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
    private final JobService service;

    public JobController(JobService service) { this.service = service; }

    @GetMapping
    public PageResponse<JobDtos.JobListItem> list(@RequestParam(required = false) String q,
                                                  @RequestParam(required = false) String country,
                                                  @RequestParam(required = false) Integer minScore,
                                                  @RequestParam(required = false) VisaStatus visa,
                                                  @RequestParam(required = false) Decision decision,
                                                  @RequestParam(required = false) Boolean saved,
                                                  @RequestParam(defaultValue = "false") boolean includeExpired,
                                                  @RequestParam(defaultValue = "score") String sort,
                                                  @RequestParam(required = false) Integer page,
                                                  @RequestParam(required = false) Integer size) {
        return service.search(CurrentUser.id(), q, country, minScore, visa, decision, saved, includeExpired, sort, page, size);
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
