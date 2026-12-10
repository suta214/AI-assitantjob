package com.jobagent.campaign;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Point d'entree du workflow n8n generique (authentifie par jeton interne, jamais expose aux utilisateurs). */
@RestController
@RequestMapping("/internal/orchestrator")
public class InternalOrchestratorController {
    private final CampaignOrchestrator orchestrator;

    public InternalOrchestratorController(CampaignOrchestrator orchestrator) {
        this.orchestrator = orchestrator;
    }

    @PostMapping("/tick")
    public CampaignOrchestrator.TickResult tick() {
        return orchestrator.tick();
    }
}
