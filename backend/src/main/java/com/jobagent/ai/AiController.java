package com.jobagent.ai;

import com.jobagent.config.AuthUser;
import com.jobagent.config.CurrentUser;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

/** Etat du fournisseur IA (sans aucun secret) et test de fonctionnement reserve aux administrateurs. */
@RestController
public class AiController {
    private final AiGateway gateway;

    public AiController(AiGateway gateway) { this.gateway = gateway; }

    @GetMapping("/api/ai/status")
    public AiGateway.Status status() {
        AuthUser u = CurrentUser.get();
        return gateway.status(u.id(), u.isAdmin());
    }

    /**
     * Verifie que la cle et le modele fonctionnent, avec une offre et un profil entierement fictifs :
     * aucune donnee personnelle n'est transmise. Le cout de cet appel est compte dans le plafond.
     */
    @PostMapping({"/api/admin/ai/test", "/internal/ai/test"})
    public Map<String, Object> test() {
        GenerationInput fictional = new GenerationInput(
                "{\"fullName\":\"Candidat Fictif\",\"skills\":[{\"name\":\"Java\",\"confirmed\":true}],\"languages\":[{\"language\":\"fr\",\"level\":\"C2\"}]}",
                "Developpeur Java (offre fictive de test)", "Entreprise Fictive", "Rabat, Maroc",
                "Offre fictive servant uniquement a verifier la connexion au fournisseur IA. Competence demandee : Java.",
                "fr");
        AiGateway.Outcome o = gateway.generate(null, "TEST", fictional, false);
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("provider", o.provider());
        res.put("model", o.result().modelVersion());
        res.put("fallback", o.fallback());
        res.put("notice", o.notice());
        res.put("inputTokens", o.result().inputTokens());
        res.put("outputTokens", o.result().outputTokens());
        res.put("sample", o.result().draft().emailSubject());
        return res;
    }
}
