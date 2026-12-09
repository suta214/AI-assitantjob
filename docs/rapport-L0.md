# Rapport du lot L0 — Stabilisation

Date : 9 décembre 2026 — branche `feature/opportunityai`.
Tous les résultats ci-dessous ont été obtenus par exécution réelle, et non par simple lecture du code.

## 1. Fichiers modifiés ou créés

| Fichier | Nature |
| --- | --- |
| `backend/pom.xml` | Java 25 → 21 (déjà dans le commit de référence) |
| `backend/src/main/java/com/jobagent/config/SecurityConfig.java` | **Correctif bloquant CSRF** (voir §7) |
| `backend/src/main/resources/application.yml` | Contrôle de santé SMTP désactivé tant que le SMTP n'est pas configuré |
| `backend/src/main/java/com/jobagent/dashboard/DashboardController.java` | Nouveau : `GET /api/dashboard` (données réelles uniquement) |
| `backend/src/main/java/com/jobagent/notification/NotificationController.java` | Nouveau : liste, lecture, tout marquer comme lu |
| `backend/src/main/java/com/jobagent/account/AccountController.java` | Nouveau : export RGPD et suppression du compte (mot de passe exigé, fichiers effacés, audit anonymisé) |
| `backend/Dockerfile`, `backend/.dockerignore` | Nouveau : image multi-étapes, exécution en utilisateur non root |
| `backend/src/test/**` | Nouveau : 17 tests (unitaires et intégration H2, profil `test`) |
| `database/create-app-role.sql` | Nouveau : rôle `jobagent_app` idempotent, séparé de n8n |
| `docker-compose.yml` | Ajout du service `backend` (port 127.0.0.1:8080, `DRY_RUN` imposé) et du volume `backend_documents` ; services et volumes existants inchangés |
| `.env.example` | Variables du backend (valeurs d'exemple) |
| `.env` | Ajout de 4 secrets générés aléatoirement (non affichés, non versionnés) |
| `.gitignore`, `.gitattributes` | Exception pour `database/*.sql` ; normalisation des fins de ligne |
| `frontend/src/app/features/settings/settings-page.ts`, `notifications/notifications-page.ts`, `admin/admin-page.ts` | Nouveau : les 3 pages référencées par les routes mais absentes (la compilation échouait) |
| `frontend/proxy.conf.json`, `frontend/angular.json` | Proxy `/api` → backend pour `ng serve` |
| `frontend/src/app/app.spec.ts` | Test par défaut d'Angular CLI (en échec) remplacé par des tests réels |
| `docs/roadmap.md` | Roadmap optimisée (20 j), sources proposées, conception `AiProvider` |

## 2. Commandes exécutées (principales)

```bash
# Backend : compilation et tests (Maven + JDK 21 dans Docker, aucun JDK installé sur le poste)
docker run --rm -v jobagent-m2:/root/.m2 -v "$PWD":/app -w /app maven:3.9-eclipse-temurin-21 mvn -B test
# Rôle applicatif séparé (mot de passe lu dans .env, jamais affiché)
docker exec -i jobagent-postgres psql -v ON_ERROR_STOP=1 -U jobagent -d jobagent -v app_password=... < database/create-app-role.sql
# Démarrage du seul backend, sans recréer PostgreSQL ni n8n
docker compose build backend && docker compose up -d --no-deps backend
# Frontend
npm ci && npx ng build && npx ng test --watch=false && npx ng serve
# Tests de fumée HTTP (curl avec cookies et en-tête X-XSRF-TOKEN), directs et via le proxy Angular
```

## 3. Résultats de compilation

| Élément | Résultat |
| --- | --- |
| Backend (Java 21, Spring Boot 3.5.6) | ✅ `BUILD SUCCESS` |
| Image Docker backend | ✅ construite |
| Frontend (Angular 22) | ❌ 3 modules manquants → ✅ compilé après correction |

Compatibilité vérifiée : JDK 21 (Temurin), Maven 3.9, Spring Boot 3.5.6, Spring Security 6.5.5, Flyway avec PostgreSQL 16, Node 26 / npm 11, Angular 22, Vitest 5.

## 4. Résultats des tests

| Suite | Résultat |
| --- | --- |
| Backend : `UrlNormalizerTest` (3), `OfferAnalyzerTest` (3), `FactCheckerTest` (4) | ✅ 10/10 |
| Backend : `AuthFlowIntegrationTest` (4) — CSRF, inscription, session HttpOnly, déconnexion, mauvais mot de passe, route interne, API protégée | ✅ 4/4 |
| Backend : `AccountAndDashboardIntegrationTest` (3) — tableau de bord vide, **isolation entre deux utilisateurs**, export puis suppression | ✅ 3/3 |
| Frontend : création du composant racine et validation des paramètres de l'agent | ✅ 5/5 |
| Non-régression CSRF : test relancé **sans** le correctif | ❌ échoue comme attendu, ce qui prouve que le test détecte le bug |

Données de test : uniquement des comptes fictifs (`*@example.com`). Base H2 en mémoire pour les tests automatisés. Sur PostgreSQL, un seul compte fictif a servi aux tests de fumée ; il a ensuite été supprimé par l'API de suppression de compte.

## 5. État des services

| Service | État |
| --- | --- |
| `jobagent-postgres` | ✅ sain ; schéma `app` créé par Flyway (migration V1 appliquée) |
| `jobagent-n8n` (127.0.0.1:5679) | ✅ `/healthz` OK ; données non modifiées. Avertissement sans gravité : exécuteur Python absent |
| `jobagent-backend` (127.0.0.1:8080) | ✅ `UP` ; joignable depuis n8n par le réseau interne (`http://backend:8080`) |
| Frontend `ng serve` (127.0.0.1:4200) | ✅ proxy vers l'API vérifié ; lancement manuel pour l'instant (non conteneurisé) |

Isolation des données vérifiée sur PostgreSQL : le rôle `jobagent_app` (non super-utilisateur) est **refusé** en lecture sur les tables n8n et en création dans le schéma `public`.

## 6. Fonctionnalités réellement opérationnelles (testées)

- Inscription, connexion, déconnexion, session par cookie HttpOnly, protection CSRF, verrouillage des routes, limitation de débit sur l'authentification.
- Profil, préférences et consentements : lecture et écriture.
- Liste des documents et des offres, liste des sources, état des connecteurs (IA : modèles de texte ; email : `DRY_RUN`).
- Import d'offre par URL : refus des URL non HTTP (`javascript:`, `file:`).
- Tableau de bord sur données réelles (zéros sur une base vide, agent « arrêté », mode « assisté »).
- Notifications, export RGPD (sans hash de mot de passe ni jeton), suppression de compte.
- Documentation OpenAPI (`/v3/api-docs`, `/swagger-ui.html`).

## 7. Erreurs corrigées

1. **CSRF (bloquant)** : à chaque requête authentifiée, Spring Security effaçait le cookie `XSRF-TOKEN`. La cause : l'authentification JWT sans session déclenchait la stratégie de connexion. Conséquence : dans le navigateur, toute action après la première échouait avec un 403. Correctif : `NullAuthenticatedSessionStrategy` pour le CSRF, avec un test de non-régression.
2. Frontend non compilable : 3 pages absentes (paramètres, notifications, administration).
3. Santé du backend « DOWN » à cause du contrôle SMTP alors qu'aucun SMTP n'est configuré.
4. Absence de proxy de développement : en `ng serve`, l'interface ne pouvait joindre aucun endpoint `/api`.
5. Test frontend par défaut toujours en échec.

## 8. Erreurs et manques restants

- **Endpoints encore absents** (404), appelés par l'interface v1 : `/api/agent/**`, `/api/applications/**`, `/api/messages/**`, `/api/admin/**`. Ils seront réécrits autour des campagnes (S2, S3, S6, S7) plutôt que codés deux fois. Les boutons « pause / reprise » de l'agent et les pages Candidatures et Administration ne fonctionnent donc pas encore.
- Aucun endpoint `/internal/**` n'existe encore, et aucun workflow n8n n'existe : la collecte automatique n'est pas déclenchable (prévu en S3). Les connecteurs Arbeitnow et Remotive compilent mais n'ont pas été testés contre les API réelles.
- Génération, validation et envoi des candidatures : entités présentes, services absents (prévu en S6).
- Tailwind non intégré ; l'interface utilise du CSS simple (prévu en S8, en parallèle dès S2).
- Pas de test E2E navigateur (aucun navigateur automatisé installé).
- Les liens de réinitialisation de mot de passe sont écrits dans les logs (`JOBAGENT_LOG_RESET_LINKS=true`). C'est acceptable en local uniquement, et ce sera à désactiver avant tout déploiement.
- Signalé par n8n : l'exécuteur Python est absent. Sans impact tant qu'aucun nœud Python n'est utilisé.

## 9. Risques identifiés

| Risque | Mesure |
| --- | --- |
| Sources académiques sans API, conditions d'utilisation restrictives | Pages officielles surveillées après validation, import par URL en repli |
| Offre gratuite Gemini incompatible avec les données personnelles | Routage selon la sensibilité ; données personnelles uniquement vers un fournisseur sans entraînement, avec consentement |
| Quotas gratuits Gemini non publiés | À relever dans AI Studio au moment de l'activation ; plafonds internes et secours par modèles de texte |
| Interface v1 partiellement branchée | Écrans non fonctionnels identifiés au §8 ; refonte prévue dans le parcours vertical |
| Modification de la version de Java par un outil externe (agent de migration Copilot) | Vérifier `git diff` avant chaque session ; l'outil a laissé `.github/modernize/` (ignoré par Git) |
| Identité Git non configurée sur le poste | Commits signés `akram.atmview` ; modifiable avec `git commit --amend --author` |

## 10. Prochaine étape

Après ta validation de la roadmap optimisée : **S1, modèle de données v2 minimal**. Il comprend l'`Opportunity` unifiée avec URL officielle, statut et dates de vérification, les campagnes avec critères versionnés et planification, le référentiel des pays et les sources par famille. Les tables v1 étant vides, la migration se fera sans perte de données.
