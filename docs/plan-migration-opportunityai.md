# JobAgent AI → OpportunityAI : analyse de l'existant et plan de migration

9 décembre 2026 — **document à valider avant tout développement des nouvelles fonctionnalités.**

## 1. État actuel du projet

| Élément | État | Détail |
| --- | --- | --- |
| Docker (phase 1) | Opérationnel | `jobagent-postgres` (PostgreSQL 16, non exposé), `jobagent-n8n` (n8n 3.5.5 sur `127.0.0.1:5679`), volumes `postgres_data` et `n8n_data`. Les tables n8n sont dans le schéma `public` de la base `jobagent`. |
| Backend Spring Boot | Partiel, **compile** (Java 21) | 128 classes. Aucune donnée applicative créée en base (le backend n'a jamais démarré). Détail ci-dessous. |
| Frontend Angular | Ébauche interrompue | Angular 22, environ 74 fichiers source, 12 modules fonctionnels (auth, dashboard, jobs, applications, profile, settings…), **CSS simple sans Tailwind**, non vérifié (build et tests non lancés). Construit sur le contrat v1 (emploi uniquement). |
| Documentation | Partielle | `README.md` (phase 1), `docs/api.md` (contrat API v1), cahier des charges v1.0 (PDF fourni ; aucune source LaTeX dans le dépôt). |
| `automation/`, `database/`, `deployment/` | Vides | Aucun workflow n8n, script ou configuration de déploiement. |
| Git | Aucun commit | Tous les fichiers sont non suivis. |

**Point d'attention :** `backend/pom.xml` a été modifié en dehors de cette session (`java.version` 21 → 25). Le cahier des charges prévoit Java 21 et l'image de build utilisée est Java 21 ; la compilation échoue en 25 avec cette image. À confirmer (voir décisions).

### Backend : ce qui est réalisé (réutilisable tel quel)

- **Sécurité** : JWT en cookie HttpOnly, CSRF compatible Angular, BCrypt, verrouillage après 5 échecs, limitation de débit, filtre secret partagé pour n8n (`/internal/**`), identifiant de corrélation, erreurs ProblemDetail, en-têtes de sécurité.
- **Comptes** : inscription, connexion, déconnexion, réinitialisation du mot de passe, consentements, onboarding, audit.
- **Profil** : faits confirmés/inconnus (compétences, langues, expériences, diplômes, autorisations de travail par pays, disponibilité, mobilité, salaire), préférences.
- **Documents** : upload avec contrôle du type réel, 10 Mo, versions, SHA-256, stockage privé, extraction de CV (PDF/DOCX).
- **Offres** : collecte (Arbeitnow, Remotive, RSS), normalisation, URL canonique, dédoublonnage, analyse visa/langues/contrat/télétravail/pays, import manuel.
- **Matching** : score explicable /100, bloquants, inconnues, seuils.
- **IA** : adaptateur interchangeable (Claude via SDK officiel avec sortie structurée, Ollama, génération hors ligne), prompt isolant le texte des offres, contrôleur de faits déterministe, suivi de consommation.
- **Email** : Gmail OAuth (scopes minimaux, jetons chiffrés AES-GCM), envoi MIME avec pièces jointes, mode DRY_RUN, distinction envoyé / refusé / incertain.
- **Dossiers** : entité, machine à états, verrou d'envoi atomique (anti double envoi).

### Backend : ce qui manque du MVP v1 (non encore écrit)

Services et contrôleurs des dossiers (création, génération asynchrone, validation versionnée, envoi), messages et classification, agent et exécutions, notifications, tableau de bord, export/suppression de compte, administration, endpoints internes n8n, rétention, tests automatisés, Dockerfile, compose complet.

## 2. Écart entre l'existant et OpportunityAI

| Domaine | Existant v1 | Cible v2 | Nature du changement |
| --- | --- | --- | --- |
| Unité de configuration | Préférences globales + un agent par utilisateur | **Campagnes** multiples indépendantes | Nouveau cœur fonctionnel |
| Opportunités | `JobOffer` (emploi) | `Opportunity` + sous-types emploi, académique, bourse, formation | Refonte du modèle (renommage + héritage) |
| Catégories | Énumération `ContractType` | Référentiel + catégories personnalisées | Données de référence |
| Géographie | Codes pays saisis, petite table de correspondance dans le code | Référentiel ISO complet, continents, zones, exclusions, télétravail par résidence | Nouveau module |
| Critères | Profil emploi | Critères pro et académiques par campagne (frais, certifications, GPA, GRE…) | Extension |
| Matching | Un scorer emploi | Scorers par famille, poids par campagne | Généralisation (stratégies) |
| Agents | Un « agent » global (mode, quota) | 10 agents spécialisés sous un orchestrateur | Nouvelle couche d'orchestration |
| Sources | API emploi + RSS | + pages officielles surveillées avec extraction IA, import par URL | Nouveau type de connecteur |
| Profil | Emploi | + nationalités, résidence, projets, certifications, notes, budget | Extension |
| Documents | 4 types | 10 types, autorisations par campagne, consentement de transmission | Extension |
| Suivi | Messages, relances | + entretiens, échéances, calendrier, rappels | Extension |
| Frontend | Ébauche v1, CSS simple | 20 pages, Tailwind, assistant de campagne, calendrier, graphiques | Reprise |
| n8n | Workflows W01–W04 prévus | Workflow générique « tick » + suivi + résumé | Simplification |

## 3. Choix d'architecture proposés

1. **Conserver le socle v1** (sécurité, documents, IA, email, audit) : il est indépendant du type d'opportunité.
2. **Refondre le modèle avant la première mise en service.** Le schéma applicatif n'a jamais été créé en base. On peut donc remplacer la migration `V1__init.sql` par un schéma v2 propre, sans migration de données ni risque pour les données n8n existantes.
3. **Opportunity en héritage JOINED** : table commune `opportunities` + tables `job_details`, `academic_details`, `scholarship_details`, `training_details`. Les exigences sont normalisées dans `eligibility_requirements` (type, valeur, obligatoire/souhaitée, source), ce qui permet un matching générique.
4. **Campagne = critères versionnés.** `campaign_criteria` stocke une version JSON validée par schéma (par famille) et des colonnes indexées pour la géographie et les catégories. Chaque exécution référence la version utilisée.
5. **Agents = modules backend** implémentant un contrat `Agent` (`supports(campaign)`, `execute(context)`) et journalisés dans `agent_executions`. On ajoute un agent sans toucher à l'orchestrateur ni à n8n.
6. **Orchestration pilotée par la base** : n8n appelle `POST /internal/orchestrator/tick` toutes les 15 minutes, et le backend décide quelles campagnes sont dues. Il n'y a aucun workflow par pays, utilisateur ou campagne.
7. **Sources académiques réalistes** : peu d'API ouvertes existent. Le connecteur « page officielle surveillée » télécharge une page validée par l'administrateur (robots.txt et CGU vérifiés et consignés), l'IA en extrait un JSON validé, et le résultat est mis en cache par empreinte. L'import manuel par URL reste toujours disponible.
8. **Formulaires web (Playwright) en V2** : un worker Python isolé, uniquement pour les plateformes autorisées, avec escalade humaine systématique. Le MVP soumet par email et prépare les formulaires (réponses prêtes à copier, lien direct).
9. **Noms techniques conservés** : conteneurs `jobagent-*`, volumes, base `jobagent`, package Java `com.jobagent`. Seuls le nom affiché et la documentation deviennent « OpportunityAI ».
10. **Frontend** : on reprend l'ébauche Angular 22 (structure, guards, intercepteurs, services) et on migre le style vers Tailwind, conformément au README.

### Modèle conceptuel (extrait)

```mermaid
erDiagram
    USER ||--|| USER_PROFILE : possede
    USER ||--o{ DOCUMENT : depose
    USER ||--o{ CAMPAIGN : configure
    CAMPAIGN ||--o{ CAMPAIGN_CRITERIA : "versions"
    CAMPAIGN ||--|| CAMPAIGN_SCHEDULE : planifie
    CAMPAIGN }o--o{ DOCUMENT : autorise
    CAMPAIGN }o--o{ OPPORTUNITY_CATEGORY : cible
    CAMPAIGN ||--o{ CAMPAIGN_EXECUTION : execute
    CAMPAIGN_EXECUTION ||--o{ AGENT_EXECUTION : declenche
    OPPORTUNITY_SOURCE ||--o{ OPPORTUNITY : fournit
    OPPORTUNITY ||--o| JOB_DETAILS : "emploi"
    OPPORTUNITY ||--o| ACADEMIC_DETAILS : "formation"
    OPPORTUNITY ||--o| SCHOLARSHIP_DETAILS : "bourse"
    OPPORTUNITY ||--o| TRAINING_DETAILS : "ausbildung"
    OPPORTUNITY ||--o{ ELIGIBILITY_REQUIREMENT : exige
    OPPORTUNITY ||--o{ DEADLINE : echeances
    CAMPAIGN ||--o{ CAMPAIGN_OPPORTUNITY : trouve
    OPPORTUNITY ||--o{ CAMPAIGN_OPPORTUNITY : "rattachee"
    USER ||--o{ MATCHING_RESULT : evalue
    OPPORTUNITY ||--o{ MATCHING_RESULT : "scoree"
    USER ||--o{ APPLICATION : soumet
    OPPORTUNITY ||--o{ APPLICATION : vise
    APPLICATION ||--o{ APPLICATION_STATUS_HISTORY : trace
    APPLICATION }o--o{ DOCUMENT : joint
    APPLICATION ||--o{ MESSAGE : echange
    APPLICATION ||--o{ INTERVIEW : planifie
    COUNTRY }o--|| CONTINENT : appartient
```

### Séquence d'une exécution planifiée

```mermaid
sequenceDiagram
    participant N as n8n (tick 15 min)
    participant O as Orchestrateur
    participant DB as PostgreSQL
    participant A as Agents de collecte
    participant M as Agent Matching
    participant D as Agent Documents
    N->>O: POST /internal/orchestrator/tick
    O->>DB: campagnes actives et dues (planning, dates, fuseau)
    loop chaque campagne due
        O->>DB: CampaignExecution (instantane des criteres)
        O->>A: executer(criteres, geographie, sources autorisees)
        A-->>O: opportunites normalisees et dedoublonnees
        O->>M: scorer(profil, criteres, opportunites)
        M-->>O: scores, bloquants, inconnues
        alt mode assiste ou automatique, score >= seuil
            O->>D: preparer dossier (faits confirmes)
            D-->>O: brouillon controle
        end
        O->>DB: resultats, quotas, journal
    end
    O-->>N: resume (executions, erreurs)
```

## 4. Plan de migration

| Étape | Action | Préservation |
| --- | --- | --- |
| 1 | Premier commit Git de l'existant, sur une branche `feature/opportunityai` (après ton accord). | Historique et retour arrière possibles |
| 2 | L0 : terminer et tester le socle v1 réutilisable. | Rien n'est supprimé |
| 3 | L1 : remplacer `V1__init.sql` par le schéma v2 (aucune donnée applicative n'existe), renommer `JobOffer` en `Opportunity` et ajouter les sous-types. | Schéma `app` séparé : tables n8n intactes |
| 4 | L2–L3 : campagnes, référentiels, orchestrateur, workflow n8n générique importable. | Conteneurs, volumes et base inchangés |
| 5 | L4–L7 : agents par famille, documents, candidature, suivi. | — |
| 6 | L8 : migration du frontend vers Tailwind et ajout des nouvelles pages. | Ébauche existante réutilisée |
| 7 | Ajout des services `backend` et `frontend` au `docker-compose.yml`, sans modifier `postgres` ni `n8n`. | Ports et noms existants conservés |
| 8 | L9 : documentation, tests, préparation du déploiement. **Aucune mise en ligne sans ta validation.** | — |

## 5. Impacts techniques

- **Données** : aucun impact sur les données existantes. Seul n8n a des données, dans le schéma `public`, et elles ne sont pas touchées.
- **Docker** : ajout de services, aucun renommage. Le port `5679` reste en place.
- **n8n** : 3 workflows génériques à importer au lieu de 4 workflows spécialisés, plus un identifiant « Header Auth » à créer dans n8n (secret partagé, jamais versionné).
- **Coûts** : le développement local est gratuit. L'IA est facultative : le mode hors ligne fonctionne sans fournisseur, Claude est payant à l'usage avec un plafond configurable, et Ollama est gratuit mais demande un serveur dédié pour tourner 24/7. Le VPS est payant au déploiement : **rien ne sera souscrit sans ton accord.**
- **Complexité** : le périmètre est environ 3 fois celui de la v1. Le MVP est découpé en lots livrables indépendamment (voir la [roadmap](roadmap.md)).
- **Sources académiques** : c'est le principal risque fonctionnel. La couverture dépend des sources autorisées que tu valideras ; l'import manuel par URL garantit un fonctionnement minimal.

## 6. Décisions attendues

1. Valider le plan et le découpage MVP / V2 / V3.
2. Java : rester en **21** (recommandé, conforme au cahier des charges et à l'image Docker) ou passer à 25 (modification de `pom.xml` constatée) ?
3. Fournisseur IA pour le MVP : Claude (`claude-opus-5-5`, payant à l'usage, plafond mensuel à fixer), Ollama, ou hors ligne au départ.
4. Sources à autoriser pour les opportunités académiques et les bourses : liste à établir ensemble. Je proposerai des sources officielles (portails d'établissements, organismes de financement, portails gouvernementaux), avec leurs conditions d'utilisation, pour validation une par une.
5. Nom technique : conserver `jobagent` (recommandé) et n'afficher « OpportunityAI » que dans l'interface et la documentation.
6. Frontend : reprendre l'ébauche existante en Tailwind (recommandé) ou repartir de zéro.
7. Autoriser le premier commit Git (branche `feature/opportunityai`).
