package com.jobagent.application;

import com.jobagent.campaign.Campaign;
import com.jobagent.campaign.CampaignMode;
import com.jobagent.common.ApiException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.List;
import java.util.UUID;

/**
 * Suite d'une recherche de campagne, selon son mode :
 * <ul>
 *   <li>SEARCH_ONLY : rien de plus ;</li>
 *   <li>ASSISTED : prepare les dossiers des meilleures offres nouvelles, qui attendent la validation de l'utilisatrice ;</li>
 *   <li>AUTOMATIC : prepare puis envoie, uniquement si l'offre donne une adresse e-mail, que le CV est joint, qu'aucune
 *       affirmation n'est inventee et qu'aucune declaration sensible (visa, salaire, disponibilite) n'est a confirmer,
 *       dans la limite des quotas. Sinon le dossier reste en attente de validation.</li>
 * </ul>
 * Au plus {@link #MAX_PER_RUN} dossiers par recherche, pour menager le quota IA.
 */
@Service
public class ApplicationAutopilot {
    private static final Logger log = LoggerFactory.getLogger(ApplicationAutopilot.class);
    static final int MAX_PER_RUN = 5;

    public record Result(int prepared, int sent, int toValidate) {
        public static final Result NONE = new Result(0, 0, 0);
    }

    private final ApplicationService service;
    private final ApplicationRepository apps;

    public ApplicationAutopilot(ApplicationService service, ApplicationRepository apps) {
        this.service = service;
        this.apps = apps;
    }

    /** {@code jobIds} : offres nouvelles et compatibles, de la meilleure a la moins bonne. */
    public Result handle(Campaign c, List<UUID> jobIds) {
        if (c.getMode() == CampaignMode.SEARCH_ONLY || jobIds.isEmpty()) return Result.NONE;
        int limit = Math.min(MAX_PER_RUN, Math.max(c.getDailyQuota(), 1));
        int prepared = 0, sent = 0, toValidate = 0;
        for (UUID jobId : jobIds) {
            if (prepared >= limit) break;
            if (apps.findByUserIdAndJobId(c.getUserId(), jobId).isPresent()) continue;
            Application a;
            try {
                a = service.prepare(c.getUserId(), jobId, c.getDocumentIds());
            } catch (ApiException e) {
                continue;
            }
            prepared++;
            if (c.getMode() == CampaignMode.AUTOMATIC && canSendAlone(c, a)) {
                try {
                    service.autoApproveAndSend(c.getUserId(), a.getId());
                    sent++;
                    continue;
                } catch (ApiException e) {
                    log.info("Envoi automatique du dossier {} non effectue : {}", a.getId(), e.getMessage());
                }
            }
            if (a.getStatus() == ApplicationStatus.PENDING_APPROVAL || a.getStatus() == ApplicationStatus.DRAFT) toValidate++;
        }
        return new Result(prepared, sent, toValidate);
    }

    private boolean canSendAlone(Campaign c, Application a) {
        if (a.getStatus() != ApplicationStatus.PENDING_APPROVAL) return false;
        if (a.getChannel() != Channel.EMAIL || a.getRecipient() == null || a.getBaseCvId() == null) return false;
        if (!a.getViolations().isEmpty() || !a.getRequiredConfirmations().isEmpty()) return false;
        long today = service.sentSince(c.getUserId(), ApplicationService.startOfDay());
        long week = service.sentSince(c.getUserId(), ApplicationService.startOfDay().minus(Duration.ofDays(6)));
        return today < c.getDailyQuota() && week < c.getWeeklyQuota();
    }
}
