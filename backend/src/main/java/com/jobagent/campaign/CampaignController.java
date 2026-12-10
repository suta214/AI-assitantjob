package com.jobagent.campaign;

import com.jobagent.campaign.CampaignDtos.CampaignDto;
import com.jobagent.campaign.CampaignDtos.CampaignRequest;
import com.jobagent.campaign.CampaignDtos.ExecutionDto;
import com.jobagent.common.PageResponse;
import com.jobagent.config.CurrentUser;
import com.jobagent.job.OpportunityFamily;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/campaigns")
public class CampaignController {
    private final CampaignService service;
    private final CampaignRunner runner;
    private final java.util.concurrent.Executor executor;

    public CampaignController(CampaignService service, CampaignRunner runner,
                              @org.springframework.beans.factory.annotation.Qualifier("taskExecutor") java.util.concurrent.Executor executor) {
        this.service = service;
        this.runner = runner;
        this.executor = executor;
    }

    /** Recherche manuelle : lancee en arriere-plan, suivie dans l historique des executions. */
    @PostMapping("/{id}/run")
    public ResponseEntity<ExecutionDto> run(@PathVariable UUID id) {
        CampaignExecution e = runner.startManual(CurrentUser.id(), id);
        executor.execute(() -> runner.execute(e.getId()));
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(ExecutionDto.of(e));
    }

    /** Bouton d arret immediat : met en pause toutes les campagnes actives et annule les recherches en cours. */
    @PostMapping("/emergency-stop")
    public Map<String, Integer> emergencyStop() {
        return Map.of("paused", service.emergencyStop(CurrentUser.id()));
    }

    @GetMapping
    public List<CampaignDto> list(@RequestParam(defaultValue = "false") boolean includeArchived) {
        return service.list(CurrentUser.id(), includeArchived);
    }

    /** Categories proposees par famille d'opportunite (les categories personnalisees restent libres). */
    @GetMapping("/categories")
    public Map<OpportunityFamily, List<String>> categories() {
        return CampaignCategories.BY_FAMILY;
    }

    @GetMapping("/{id}")
    public CampaignDto get(@PathVariable UUID id) {
        return service.get(CurrentUser.id(), id);
    }

    @PostMapping
    public ResponseEntity<CampaignDto> create(@Valid @RequestBody CampaignRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(CurrentUser.id(), req));
    }

    @PutMapping("/{id}")
    public CampaignDto update(@PathVariable UUID id, @Valid @RequestBody CampaignRequest req) {
        return service.update(CurrentUser.id(), id, req);
    }

    @PostMapping("/{id}/duplicate")
    public ResponseEntity<CampaignDto> duplicate(@PathVariable UUID id) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.duplicate(CurrentUser.id(), id));
    }

    @PostMapping("/{id}/activate")
    public CampaignDto activate(@PathVariable UUID id) { return service.activate(CurrentUser.id(), id); }

    @PostMapping("/{id}/pause")
    public CampaignDto pause(@PathVariable UUID id) { return service.pause(CurrentUser.id(), id); }

    @PostMapping("/{id}/resume")
    public CampaignDto resume(@PathVariable UUID id) { return service.resume(CurrentUser.id(), id); }

    @PostMapping("/{id}/archive")
    public CampaignDto archive(@PathVariable UUID id) { return service.archive(CurrentUser.id(), id); }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        service.delete(CurrentUser.id(), id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{id}/executions")
    public PageResponse<ExecutionDto> executions(@PathVariable UUID id, @RequestParam(defaultValue = "0") int page,
                                                 @RequestParam(required = false) Integer size) {
        return service.executions(CurrentUser.id(), id, page, size);
    }
}
