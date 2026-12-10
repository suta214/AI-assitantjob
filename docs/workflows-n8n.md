# Workflows n8n — OpportunityAI

## Principe : un seul workflow générique

Il n'existe **qu'un seul workflow**, quel que soit le nombre d'utilisateurs, de campagnes ou de pays.
Il ne contient aucun critère : toutes les règles (pays, métiers, horaires, dates de début et de fin, quotas)
sont lues par le backend dans les campagnes enregistrées. Ajouter un pays ou une campagne ne demande
**aucune modification** du workflow.

```
[Toutes les 10 minutes] → POST http://backend:8080/internal/orchestrator/tick  (en-tête X-Internal-Token)
```

L'orchestrateur du backend :

1. lit les campagnes **actives** dont l'heure de recherche est arrivée ;
2. réserve chacune une seule fois (verrou optimiste : aucun doublon si n8n et le planificateur interne appellent en même temps) ;
3. planifie la recherche suivante (fuseau horaire, jours, date de fin ; la campagne passe « Terminée » après sa date de fin) ;
4. lance les recherches en arrière-plan : collecte sur les sources actives de la famille, filtre, rattachement, score, notification ;
5. marque « interrompue » une recherche bloquée depuis plus de 30 minutes.

Réponse : `{"due": 2, "started": 2, "recovered": 0, "executionIds": [...]}`.

## Planificateur interne de secours

Le backend appelle aussi l'orchestrateur toutes les 5 minutes (`jobagent.orchestrator.enabled`, activé par défaut).
Les campagnes tournent donc même si le workflow n'est pas importé. Les deux mécanismes peuvent coexister sans doublon.

## Importer le workflow (manipulation manuelle, aucune donnée n8n existante n'est modifiée)

1. Ouvrir n8n : http://localhost:5679.
2. **Credentials → Add credential → Header Auth**, nommé exactement `OpportunityAI - jeton interne` :
   - Name : `X-Internal-Token`
   - Value : la valeur de `JOBAGENT_INTERNAL_TOKEN` du fichier `.env` (ne jamais la copier ailleurs).
3. **Workflows → Import from file** → `automation/n8n/opportunityai-orchestrateur.json`.
4. Ouvrir le nœud « Lancer les campagnes dues », sélectionner le credential, enregistrer, puis **activer** le workflow.

## Sécurité

- `/internal/**` n'est accessible qu'avec le jeton interne (24 caractères minimum, comparaison à temps constant) ;
  le port du backend n'est publié que sur `127.0.0.1`.
- Le workflow ne transporte aucune donnée personnelle : il déclenche seulement l'orchestrateur.
- Arrêt d'urgence côté utilisateur : bouton « Tout arrêter » de la page Campagnes (`POST /api/campaigns/emergency-stop`).
