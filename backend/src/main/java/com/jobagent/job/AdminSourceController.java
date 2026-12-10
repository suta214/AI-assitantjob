package com.jobagent.job;

import com.jobagent.common.ApiException;
import com.jobagent.common.AuditService;
import com.jobagent.common.ErrorCode;
import com.jobagent.config.CurrentUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Gestionnaire de sources (administrateur) : ajout d'un flux RSS ou d'une API supportee, activation et
 * desactivation sans modifier le code. Les sources sont communes a tous les utilisateurs.
 */
@RestController

public class AdminSourceController {
    public record SourceRequest(@NotBlank @Size(max = 100) String name,
                                @NotNull SourceType type,
                                @NotBlank @Size(max = 500) String baseUrl,
                                @NotNull OpportunityFamily family,
                                boolean official,
                                @NotBlank(message = "indiquez les conditions d'utilisation vérifiées") @Size(max = 1000) String termsNote) {}

    public record SourceToggle(boolean enabled) {}

    private final SourceRepository sources;
    private final List<com.jobagent.job.connector.JobConnector> connectors;
    private final AuditService audit;

    public AdminSourceController(SourceRepository sources, List<com.jobagent.job.connector.JobConnector> connectors, AuditService audit) {
        this.sources = sources;
        this.connectors = connectors;
        this.audit = audit;
    }

    @PostMapping("/api/admin/sources")
    @Transactional
    public ResponseEntity<SourceDto> create(@Valid @RequestBody SourceRequest req) {
        if (req.type() == SourceType.MANUAL) throw new ApiException(ErrorCode.VALIDATION, "Type de source invalide.");
        if (sources.existsByNameIgnoreCase(req.name().trim())) {
            throw new ApiException(ErrorCode.CONFLICT, "Une source porte déjà ce nom.");
        }
        // Adresse publique uniquement (http/https, pas de reseau interne), sites interdisant la lecture refuses.
        String url = OfferPageReader.checkedUri(req.baseUrl().trim()).toString();
        Source s = new Source(req.name().trim(), req.type(), url, req.termsNote().trim(), false);
        s.setFamily(req.family());
        s.setOfficial(req.official());
        if (connectors.stream().noneMatch(c -> c.supports(s))) {
            throw new ApiException(ErrorCode.VALIDATION, req.type() == SourceType.API
                    ? "Aucun connecteur ne sait lire cette API. Utilisez un flux RSS, ou demandez l'ajout d'un connecteur."
                    : "Type de source non pris en charge.");
        }
        sources.save(s);
        audit.record(CurrentUser.id(), "SOURCE_CREATED", "SOURCE", s.getId(), Map.of("type", req.type().name()));
        return ResponseEntity.status(HttpStatus.CREATED).body(SourceDto.of(s));
    }

    public record PreviewItem(String title, String url, String organization, String location, java.time.Instant deadline) {}

    /** Apercu d'une source : lecture reelle, sans rien enregistrer (pour verifier une source avant de l'activer). */
    @PostMapping({"/api/admin/sources/{id}/preview", "/internal/sources/{id}/preview"})
    public List<PreviewItem> preview(@PathVariable UUID id) {
        Source s = sources.findById(id).orElseThrow(() -> ApiException.notFound("Source"));
        var connector = connectors.stream().filter(c -> c.supports(s)).findFirst()
                .orElseThrow(() -> new ApiException(ErrorCode.INVALID_STATE, "Aucun connecteur pour cette source."));
        try {
            return connector.fetch(s, new com.jobagent.job.connector.SearchQuery(List.of(), 15)).stream()
                    .map(r -> new PreviewItem(r.title(), r.url(), r.company(), r.location(), r.expiresAt())).toList();
        } catch (ApiException e) {
            throw e;
        } catch (Exception e) {
            throw new ApiException(ErrorCode.INVALID_STATE,
                    "Lecture impossible : " + com.jobagent.common.Text.truncate(String.valueOf(e.getMessage()), 300));
        }
    }

    @PatchMapping("/api/admin/sources/{id}")
    @Transactional
    public SourceDto toggle(@PathVariable UUID id, @RequestBody SourceToggle req) {
        Source s = sources.findById(id).orElseThrow(() -> ApiException.notFound("Source"));
        if (s.getType() == SourceType.MANUAL) throw new ApiException(ErrorCode.INVALID_STATE, "L'import manuel reste toujours disponible.");
        s.setEnabled(req.enabled());
        audit.record(CurrentUser.id(), req.enabled() ? "SOURCE_ENABLED" : "SOURCE_DISABLED", "SOURCE", s.getId(), null);
        return SourceDto.of(s);
    }
}
