# OpportunityAI (projet technique : JobAgent AI)

OpportunityAI aide une candidate ou un candidat à trouver des opportunités professionnelles et académiques, au Maroc comme à l'étranger : emplois, stages, masters, doctorats, bourses, Ausbildung. L'application cherche selon des campagnes entièrement paramétrables, note chaque opportunité, prépare les dossiers de candidature avec l'IA, les envoie avec votre accord et suit les réponses.

Documents de référence : [cahier des charges v2.0](docs/cahier-des-charges/opportunityai-cdc.tex), [roadmap et backlog](docs/roadmap.md), [plan de migration](docs/plan-migration-opportunityai.md).

## Démarrage rapide

Prérequis : Docker Desktop démarré, Node.js 20+ et un fichier `.env` (voir « Installation locale » ci-dessous).

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\demarrer.ps1
```

Puis ouvrez <http://localhost:4200>. Laissez la fenêtre ouverte : la fermer arrête l'interface. Pour tout arrêter : `Ctrl+C`, puis `docker compose stop`. N'utilisez jamais `docker compose down -v`, qui efface les données.

## Fonctionnalités

| Domaine | Ce que fait l'application |
| --- | --- |
| Compte et confidentialité | Inscription, connexion, consentements modifiables, export et suppression des données (RGPD, loi 09-08) |
| Profil | Remplissage automatique depuis le CV (PDF ou Word), 252 pays avec drapeaux, villes réelles, langues et niveaux ; chaque élément importé reste « à vérifier » jusqu'à votre confirmation |
| Documents | 10 types (CV professionnel et académique, lettres, diplômes, relevés, certificats de langue…), plusieurs versions ; chaque campagne choisit ceux qu'elle peut utiliser |
| Campagnes | Plusieurs campagnes indépendantes (pays, critères emploi ou études, horaires, fuseau, dates), pré-remplies depuis le profil ; activer, mettre en pause, dupliquer, archiver ; arrêt d'urgence |
| Recherche automatique | Orchestrateur intégré qui exécute les campagnes à l'heure prévue ; sources activables sans toucher au code (API, flux RSS, pages officielles lues par l'IA : emploi public marocain, ANAPEC, EURAXESS, Erasmus Mundus, Campus France — ajoutées désactivées) ; import d'une offre par son lien |
| Opportunités | Score sur 100 avec explication, conditions bloquantes séparées des préférences, statut ouvert / à vérifier / fermé, date limite, doublons supprimés, filtres par type |
| Candidatures | Dossier rédigé par l'IA à partir du seul profil confirmé (CV adapté, lettre, e-mail), contrôle anti-invention, validation, envoi par e-mail, anti-doublon, historique |
| Modes | Recherche seule, assisté (par défaut : vous validez chaque envoi) ou automatique (envoi seul par e-mail si aucun problème détecté et dans les quotas) |
| Suivi | Kanban, réponses reçues classées (refus, entretien, demande d'information), relances préparées, entretiens, page Échéances et rappels automatiques |
| Assistant | Chatbot qui répond à partir de vos données et peut proposer une campagne, créée seulement après votre clic |
| IA | Fournisseur interchangeable (Gemini, Claude, OpenAI, Ollama ou aucun), consentement, plafond et quota, repli automatique sur des modèles de texte |

**Mode test :** tant que `JOBAGENT_MAIL_MODE` vaut `DRY_RUN` (réglage actuel dans docker-compose.yml), aucun e-mail n'est réellement envoyé ; les candidatures passent en « Envoyée » avec la mention « mode test ».

## Architecture

| Composant | Technologie |
| --- | --- |
| Interface web | Angular 22 (signaux), design « Majorelle », polices auto-hébergées |
| API métier | Spring Boot 3.5, Java 21, Spring Security (session + CSRF), Flyway |
| Base de données | PostgreSQL 16 (schéma `app` ; n8n garde ses propres tables) |
| Orchestration | Orchestrateur intégré au serveur ; workflow n8n générique fourni dans `automation/` |
| Intelligence artificielle | Passerelle `AiGateway` : Gemini, Claude, OpenAI, Ollama ou modèles de texte |
| Conteneurisation | Docker Compose (`jobagent-postgres`, `jobagent-n8n`, `jobagent-backend`) |

## Tests

```powershell
# Serveur (Maven dans Docker, aucune installation locale de Java nécessaire)
cd backend
docker run --rm -v jobagent-m2:/root/.m2 -v "${PWD}:/app" -w /app maven:3.9-eclipse-temurin-21 mvn -B -q test

# Interface
cd frontend
npx ng test --watch=false
```

Les tests utilisent une base H2 en mémoire, le mode `DRY_RUN` et uniquement des données fictives.

## Installation locale

Depuis la racine du depot, dans PowerShell :

1. Verifier que Docker Desktop est demarre :

   ```powershell
   docker info
   docker compose version
   ```

2. Creer `.env` a partir de l'exemple, puis remplacer les deux valeurs fictives par des secrets forts et uniques. La configuration ne demarre pas sans ces variables.

   ```powershell
   Copy-Item .env.example .env
   notepad .env
   ```

   Ne partagez pas ce fichier et ne le validez jamais dans Git. Dans cette installation, les secrets sont generes localement dans `.env`.

3. Valider la configuration sans afficher ses valeurs :

   ```powershell
   docker compose config --quiet
   ```

4. Apres validation explicite, demarrer les services :

   ```powershell
   docker compose up -d
   ```

5. Verifier leur etat et la sante PostgreSQL :

   ```powershell
   docker compose ps
   docker inspect --format '{{.State.Health.Status}}' jobagent-postgres
   ```

6. Ouvrir n8n dans un navigateur : <http://localhost:5679>.

Au premier acces, terminer l'initialisation du compte proprietaire n8n. Conserver la cle de chiffrement generee : les identifiants enregistres dans n8n ne pourront pas etre dechiffres sans elle.

## Commandes Docker

```powershell
# Demarrer ou recreer les services
docker compose up -d

# Afficher l'etat
docker compose ps

# Suivre les journaux
docker compose logs -f n8n
docker compose logs -f postgres

# Arreter les services en conservant les volumes
docker compose stop

# Arreter et retirer les conteneurs et le reseau (les volumes restent)
docker compose down

# Telecharger les nouvelles images correspondant aux versions configurees
docker compose pull
```

Ne pas utiliser `docker compose down -v` sauf si vous souhaitez explicitement effacer les donnees persistantes.

## Devenir administrateur (activer les sources)

Les sources d'opportunités sont communes à tous les comptes : seul l'administrateur peut les tester et les activer. Pour que votre compte le devienne, ajoutez dans `.env` la ligne `JOBAGENT_ADMIN_EMAIL=` suivie de l'adresse de votre compte, puis lancez `docker compose up -d backend` et reconnectez-vous. Dans Paramètres → Connecteurs, cliquez « Tester » sur une source pour voir ce qu'elle trouve (rien n'est enregistré), puis activez-la.

## Sauvegarde et restauration

```powershell
# Sauvegarde : base (application et n8n) + documents téléversés, dans .\backups (exclu de Git)
powershell -ExecutionPolicy Bypass -File .\scripts\sauvegarde.ps1

# Restauration des données de l'application (n8n n'est pas touché) ; une confirmation écrite est demandée
powershell -ExecutionPolicy Bypass -File .\scripts\restauration.ps1 -Base .\backups\opportunityai-base-AAAAMMJJ-HHMMSS.dump -Documents .\backups\opportunityai-documents-AAAAMMJJ-HHMMSS.tar.gz
```

Les sauvegardes contiennent des données personnelles : conservez-les dans un emplacement sûr, avec une copie chiffrée de `.env`. La restauration a été vérifiée sur une base de test séparée.

## Depannage

- **Le port 5679 est deja utilise :** identifier le processus qui l'occupe avant d'agir. Ne pas modifier le pare-feu; choisir un autre port local en adaptant la publication et les URL dans le compose.
- **Docker ne repond pas :** demarrer Docker Desktop puis verifier `docker info`.
- **Configuration invalide ou variables manquantes :** verifier l'existence de `.env` et ses noms de variables avec `docker compose config --quiet`. Ne pas partager le contenu de `.env`.
- **PostgreSQL n'est pas sain :** consulter `docker compose logs postgres` et `docker compose ps`. Le service n8n attend son healthcheck.
- **n8n ne se connecte pas a PostgreSQL :** verifier les journaux des deux services et que les deux conteneurs utilisent la meme configuration `.env`. Ne pas supprimer les volumes pour tenter de resoudre une erreur de connexion.
- **n8n ne s'ouvre pas :** verifier `docker compose ps`, `docker compose logs n8n` et que le port local 5679 est libre.
- **Identifiants n8n illisibles apres restauration :** verifier que `N8N_ENCRYPTION_KEY` est exactement celle utilisee lors de leur creation.

## Precautions de securite

- `.env` contient des secrets et est exclu de Git. Ne jamais copier ses valeurs dans un ticket, un journal ou un terminal partage.
- Les valeurs de `.env.example` sont fictives et ne doivent pas etre utilisees en production.
- PostgreSQL reste uniquement accessible sur le reseau Docker interne. n8n est lie a `127.0.0.1`; ne publiez pas ce service sur Internet.
- Le cookie n8n non securise est necessaire ici pour l'acces local en HTTP. Ne reutilisez pas ce reglage dans un deploiement public; utilisez HTTPS et une configuration dediee.
- L'instance n8n et ses donnees ne doivent pas etre partagees avec des utilisateurs non autorises.
- Les volumes `postgres_data` et `n8n_data` contiennent les donnees persistantes. Eviter toute operation qui les supprime.
- Les automatisations de candidature devront respecter les conditions d'utilisation des plateformes et conserver une validation humaine appropriee.

## Feuille de route

MVP (étapes S1 à S9) réalisé le 2026-12-10 : voir [docs/roadmap.md](docs/roadmap.md). Envoi réel par Gmail et lecture automatique des réponses : prêts, à activer avec [docs/guide-gmail.md](docs/guide-gmail.md). Sources officielles marocaines et académiques : prêtes, à activer une par une dans Paramètres → Connecteurs (compte administrateur). Mise en ligne HTTPS 24 h/24 : kit prêt et testé en local, voir [docs/guide-deploiement.md](docs/guide-deploiement.md) (rien n'est en ligne). Prochaines versions : remplissage de formulaires sur les sites qui l'autorisent, agent Mobilité, statistiques avancées.

## Données et licences tierces

- Pays, indicatifs téléphoniques et villes : [GeoNames](https://www.geonames.org/), licence [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/). Fichiers régénérables avec `database/geo/build-geo.mjs`.
- Drapeaux : [flag-icons](https://github.com/lipis/flag-icons), licence MIT.
