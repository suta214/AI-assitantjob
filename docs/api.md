# JobAgent AI — Contrat API REST (v1)

Ce document est la reference partagee entre le backend Spring Boot et le frontend Angular.
Le contrat OpenAPI genere est disponible a l'execution sur `/v3/api-docs` (Swagger UI : `/swagger-ui.html`).

## Conventions

- Base : `/api`. JSON UTF-8. Dates ISO-8601 (`2026-12-09T08:00:00Z`), mois `YYYY-MM`.
- Identifiants : UUID (chaines).
- **Authentification** : cookie de session `JA_SESSION` (JWT, `HttpOnly`, `SameSite=Lax`, `Secure` en production).
- **CSRF** : cookie lisible `XSRF-TOKEN`; toute requete non-GET doit envoyer l'en-tete `X-XSRF-TOKEN`
  (comportement natif du `HttpClient` Angular pour les URL relatives). `GET /api/auth/csrf` pose le cookie.
- **Correlation** : en-tete optionnel `X-Correlation-Id` renvoye dans chaque reponse.
- **Pagination** : parametres `page` (0-based), `size` (defaut 20, max 100). Reponse :
  ```json
  { "content": [], "page": 0, "size": 20, "totalElements": 0, "totalPages": 0 }
  ```
- **Erreurs** : `application/problem+json`
  ```json
  { "type": "about:blank", "title": "Conflict", "status": 409, "detail": "...",
    "code": "APPLICATION_ALREADY_SENT", "correlationId": "...", "errors": { "field": "message" } }
  ```
  Codes HTTP : 400 validation, 401 non authentifie, 403 interdit, 404 introuvable (aussi pour les ressources d'un autre compte),
  409 conflit d'etat, 413 fichier trop gros, 415 type non supporte, 422 regle metier, 429 limite de debit / quota, 500.

## Enumerations

| Nom | Valeurs |
| --- | --- |
| FactStatus | `CONFIRMED`, `UNKNOWN` |
| WorkAuthStatus | `AUTHORIZED`, `NOT_AUTHORIZED`, `UNKNOWN` |
| VisaStatus | `CONFIRMED` (sponsoring mentionne), `REFUSED` (exclu explicitement), `UNKNOWN` |
| ContractType | `CDI`, `CDD`, `INTERNSHIP`, `GRADUATE`, `AUSBILDUNG`, `DUAL_STUDIUM`, `FREELANCE`, `OTHER` |
| RemotePolicy | `ANY`, `REMOTE_ONLY`, `HYBRID_OK`, `ONSITE_ONLY` |
| RemoteType (offre) | `REMOTE`, `HYBRID`, `ONSITE`, `UNKNOWN` |
| Decision | `PREPARE` (>= seuil), `REVIEW` (entre seuils), `ARCHIVE` (< seuil bas), `BLOCKED` (incompatibilite imperative) |
| Eligibility | `ELIGIBLE`, `NEEDS_CHECK`, `BLOCKED` |
| CriterionStatus | `MET`, `PARTIAL`, `MISSING`, `UNCERTAIN` |
| ApplicationStatus | `SELECTED`, `GENERATING`, `DRAFT`, `PENDING_APPROVAL`, `APPROVED`, `SENDING`, `SENT`, `REPLIED`, `INTERVIEW`, `REJECTED`, `CLOSED`, `BLOCKED`, `EXPIRED`, `FAILED`, `TO_VERIFY` |
| Channel | `EMAIL`, `MANUAL` |
| ConfirmationType | `VISA`, `SALARY`, `AVAILABILITY`, `CONSENT` |
| MessageClassification | `ACKNOWLEDGEMENT`, `REJECTION`, `INTERVIEW`, `INFO_REQUEST`, `OTHER` |
| AgentStatus | `ACTIVE`, `PAUSED`, `STOPPED` |
| AgentMode | `OBSERVATION`, `ASSISTED`, `AUTO` |
| RunStatus | `RUNNING`, `SUCCESS`, `PARTIAL`, `FAILED`, `TIMEOUT` |
| DocumentType | `CV`, `COVER_LETTER`, `CERTIFICATE`, `OTHER` |
| Role | `CANDIDATE`, `ADMIN` |

Libelles francais conseilles pour `ApplicationStatus` : Selectionnee, Generation en cours, Brouillon, A valider, Approuvee,
En cours d'envoi, Envoyee, Reponse, Entretien, Refus, Cloturee, Bloquee, Expiree, Echec, A verifier.

## Authentification

| Methode | Route | Corps | Reponse |
| --- | --- | --- | --- |
| GET | `/api/auth/csrf` | - | 204 (pose `XSRF-TOKEN`) |
| POST | `/api/auth/register` | `{ email, password, fullName }` (mot de passe >= 10 caracteres) | 201 `User` + cookie |
| POST | `/api/auth/login` | `{ email, password }` | 200 `User` + cookie |
| POST | `/api/auth/logout` | - | 204 |
| GET | `/api/auth/me` | - | 200 `User` ou 401 |
| POST | `/api/auth/password/forgot` | `{ email }` | 202 (toujours, sans divulguer l'existence du compte) |
| POST | `/api/auth/password/reset` | `{ token, newPassword }` | 204 |

`User` = `{ id, email, fullName, role, onboardingCompleted, createdAt }`

## Profil candidat

`GET /api/profile`, `PUT /api/profile` (meme forme en entree et sortie) :

```json
{
  "fullName": "string", "headline": "string|null", "email": "string|null", "phone": "string|null",
  "city": "string|null", "country": "MA", "summary": "string|null",
  "skills": [{ "name": "Java", "level": "INTERMEDIATE|null", "status": "CONFIRMED" }],
  "languages": [{ "code": "de", "name": "Allemand", "level": "A2|null", "certified": false, "status": "CONFIRMED" }],
  "experiences": [{ "title": "", "company": "", "location": "", "startDate": "2024-02", "endDate": null, "description": "", "status": "CONFIRMED" }],
  "education": [{ "degree": "", "school": "", "field": "", "year": 2025, "status": "CONFIRMED" }],
  "experienceYears": 1.0, "experienceStatus": "CONFIRMED",
  "availability": { "date": "2027-01-15|null", "noticeWeeks": null, "status": "UNKNOWN" },
  "mobility": { "countries": ["DE", "FR"], "willingToRelocate": true, "status": "CONFIRMED" },
  "workAuthorizations": [{ "country": "MA", "status": "AUTHORIZED", "note": "" }],
  "salaryExpectation": { "min": 12000, "currency": "MAD", "status": "UNKNOWN" },
  "updatedAt": "..."
}
```
`level` de competence : `BEGINNER`, `INTERMEDIATE`, `ADVANCED`, `EXPERT`. Langue : `A1`..`C2`, `NATIVE`.
Seuls les faits `CONFIRMED` sont utilises par la generation IA.

## Documents

| Methode | Route | Details |
| --- | --- | --- |
| GET | `/api/documents` | `Document[]` |
| POST | `/api/documents` | multipart `file` + `type`; PDF ou DOCX (lettres/attestations : PDF, DOCX, PNG, JPEG), 10 Mo max. 201 `Document` |
| GET | `/api/documents/{id}/download?inline=true` | fichier (inline pour previsualisation) |
| DELETE | `/api/documents/{id}` | 204 |
| POST | `/api/documents/{id}/extract` | 200 `CvExtraction` (proposition a valider, rien n'est enregistre) |

`Document` = `{ id, type, filename, mimeType, size, version, checksum, createdAt }` (la version s'incremente par type).
`CvExtraction` = `{ skills: string[], languages: [{code,name,level|null}], emails: string[], phones: string[], textPreview: string }`

## Preferences

`GET/PUT /api/preferences` :
```json
{
  "roles": ["Developpeur Java"], "keywords": ["spring", "angular"],
  "countries": ["MA", "DE"], "cities": ["Casablanca"], "remotePolicy": "ANY",
  "contractTypes": ["CDI", "GRADUATE"], "minSalary": null, "salaryCurrency": "MAD",
  "languages": ["fr", "en"], "maxExperienceYears": 3, "needsVisaSponsorship": false,
  "excludedCompanies": [], "excludedKeywords": ["senior"],
  "searchFrequency": "DAILY", "prepareThreshold": 75, "reviewThreshold": 60
}
```
`searchFrequency` : `DAILY`, `TWICE_DAILY`, `WEEKLY`.

## Consentements

`GET/PUT /api/consents` : `{ dataProcessing: bool, aiProcessing: bool, mailboxReading: bool, updatedAt }`.
L'onboarding est termine (`User.onboardingCompleted`) lorsque `dataProcessing` est accepte et le profil enregistre une fois.
La generation IA exige `aiProcessing`; la lecture Gmail exige `mailboxReading`.

## Offres

| Methode | Route | Details |
| --- | --- | --- |
| GET | `/api/jobs` | filtres `q`, `country`, `minScore`, `visa` (VisaStatus), `decision`, `saved` (bool), `includeExpired` (bool), `sort` (`score`,`date`) + pagination -> `Page<JobListItem>` |
| GET | `/api/jobs/{id}` | `JobDetail` |
| POST | `/api/jobs/import` | `{ url, title, company, location, country, description, recipientEmail?, contractType?, remoteType? }` -> 201 `JobDetail` (200 + offre existante si doublon) |
| POST | `/api/jobs/{id}/match` | recalcule -> `Match` |
| PUT | `/api/jobs/{id}/saved` | `{ saved: bool }` -> 204 |
| PUT | `/api/jobs/{id}/archived` | `{ archived: bool }` -> 204 |

`JobListItem` = `{ id, title, company, location, country, remoteType, contractType, sourceName, canonicalUrl, publishedAt, expired, visaStatus, score|null, decision|null, saved, archived, applicationId|null, applicationStatus|null }`

`JobDetail` = `JobListItem` + `{ description, recipientEmail|null, languageRequirements: string[], match: Match|null }`

`Match` = `{ score, decision, eligibility, criteria: Criterion[], blockers: string[], unknowns: string[], modelVersion, computedAt }`

`Criterion` = `{ key, label, weight, coefficient, points, status, detail }` — cles : `skills`(30), `experience`(20), `languages`(15), `visa`(20), `location`(10), `preferences`(5).

## Candidatures (dossiers)

| Methode | Route | Details |
| --- | --- | --- |
| POST | `/api/applications` | `{ jobId }` -> 202 `ApplicationDetail` (statut `GENERATING`; generation asynchrone; interroger `GET` jusqu'a sortie de `GENERATING`). 409 si un dossier existe deja, 422 si l'offre est bloquee |
| GET | `/api/applications` | filtres `status` (repetable), pagination -> `Page<ApplicationListItem>` |
| GET | `/api/applications/{id}` | `ApplicationDetail` |
| PUT | `/api/applications/{id}` | `{ coverLetter, emailSubject, emailBody, answers, cvVariant, recipient, attachmentIds }` -> detail; **invalide l'approbation** et incremente `contentVersion` |
| PATCH | `/api/applications/{id}/notes` | `{ notes }` -> detail (n'invalide pas l'approbation) |
| POST | `/api/applications/{id}/regenerate` | 202 detail |
| POST | `/api/applications/{id}/approve` | `{ contentVersion, confirmations: ConfirmationType[] }` -> detail. 409 si version perimee, 422 si confirmation manquante / violations / offre bloquee |
| POST | `/api/applications/{id}/send` | en-tete **`Idempotency-Key`** obligatoire (UUID genere par le client a l'ouverture de l'ecran) -> detail (`SENT` ou `TO_VERIFY`). Meme cle = meme resultat; autre cle pendant/apres envoi = 409 |
| POST | `/api/applications/{id}/verify` | `{ sent: bool }` pour resoudre `TO_VERIFY` -> detail |
| POST | `/api/applications/{id}/status` | correction manuelle `{ status, note }` -> detail |
| POST | `/api/applications/{id}/follow-up/draft` | -> `{ subject, body }`. 409 si refus ou deja une reponse |
| POST | `/api/applications/{id}/follow-up/send` | `{ subject, body }` + en-tete `Idempotency-Key` -> detail |
| POST | `/api/applications/{id}/messages` | ajout manuel d'un message recu `{ subject, body, receivedAt }` -> `Message` |
| POST | `/api/messages/{id}/classification` | confirmation `{ classification }` -> detail de la candidature (REJECTION -> `REJECTED`, INTERVIEW -> `INTERVIEW`, sinon `REPLIED`) |

`ApplicationListItem` = `{ id, jobId, jobTitle, company, country, status, channel, recipient, score, createdAt, sentAt, lastMessageAt, followUpDue }`

`ApplicationDetail` = `ApplicationListItem` + :
```json
{
  "job": "JobDetail",
  "coverLetter": "", "emailSubject": "", "emailBody": "", "cvVariant": "",
  "answers": [{ "question": "", "answer": "", "category": "VISA|SALARY|AVAILABILITY|CONSENT|null" }],
  "baseCv": "Document|null", "attachments": ["Document"],
  "warnings": [""], "violations": [""], "factsUsed": [""],
  "requiredConfirmations": ["VISA"],
  "contentVersion": 3, "approvedVersion": 3, "approvedAt": "...",
  "modelVersion": "claude-opus-5-5", "notes": "",
  "history": [{ "at": "...", "action": "STATUS_CHANGED", "fromStatus": "", "toStatus": "", "detail": "" }],
  "messages": ["Message"], "sendError": "string|null", "externalId": "string|null"
}
```
`Message` = `{ id, direction: "INBOUND|OUTBOUND", subject, snippet, receivedAt, classification|null, suggestedClassification|null, confirmed }`

## Agent

| Methode | Route | Details |
| --- | --- | --- |
| GET | `/api/agent` | `AgentState` |
| PUT | `/api/agent/settings` | `{ mode, dailySendQuota (0-20), searchHour (0-23), timezone, followUpDays (3-30), activeFrom (0-23), activeTo (0-23) }` -> `AgentState` |
| POST | `/api/agent/run` | 202 `AgentRun` (409 si une execution est deja en cours) |
| POST | `/api/agent/pause` / `/resume` / `/stop` | -> `AgentState` |
| GET | `/api/agent/runs` | pagination -> `Page<AgentRun>` |

`AgentState` = `{ status, mode, dailySendQuota, sentToday, searchHour, timezone, followUpDays, activeFrom, activeTo, lastRun: AgentRun|null, nextRunAt, lastError|null }`
`AgentRun` = `{ id, workflow: "W01_SEARCH|W02_PREPARE|W03_SEND|W04_FOLLOWUP|MANUAL_SEARCH", status, startedAt, endedAt, errorCode, summary }`

## Tableau de bord et notifications

`GET /api/dashboard` :
```json
{ "offersDetected": 0, "offersNew24h": 0, "toValidate": 0, "sent": 0, "interviews": 0, "replies": 0,
  "responseRate": 0.0, "agent": "AgentState", "recentJobs": ["JobListItem"], "pendingApplications": ["ApplicationListItem"] }
```

| Methode | Route | Details |
| --- | --- | --- |
| GET | `/api/notifications?unreadOnly=` | `Notification[]` (50 derniers) |
| POST | `/api/notifications/{id}/read` | 204 |
| POST | `/api/notifications/read-all` | 204 |

`Notification` = `{ id, type: "DAILY_SUMMARY|INTERVIEW|CONNECTOR_ERROR|TO_VALIDATE|FOLLOW_UP|INFO", title, body, link|null, read, createdAt }`

## Connecteurs, sources, compte

| Methode | Route | Details |
| --- | --- | --- |
| GET | `/api/connectors` | `{ gmail: { available, connected, email|null, connectedAt|null, canRead }, llm: { provider, model, configured }, mailMode: "GMAIL|DRY_RUN" }` |
| GET | `/api/connectors/gmail/authorize` | `{ url }` (redirection navigateur vers Google) |
| GET | `/api/connectors/gmail/callback` | appele par Google, redirige vers `/settings?gmail=connected|error` |
| DELETE | `/api/connectors/gmail` | 204 (revocation) |
| GET | `/api/sources` | `[{ id, name, type: "API|RSS|MANUAL", baseUrl, enabled, lastSync, termsNote }]` |
| GET | `/api/account/export` | telechargement JSON de toutes les donnees du compte |
| DELETE | `/api/account` | `{ password }` -> 204 (suppression definitive et deconnexion) |

## Administration (role ADMIN)

| Methode | Route | Details |
| --- | --- | --- |
| GET | `/api/admin/sources` | sources |
| POST | `/api/admin/sources` | `{ name, type, baseUrl, termsNote, enabled }` |
| PUT | `/api/admin/sources/{id}` | `{ enabled, termsNote }` |
| GET | `/api/admin/runs?status=FAILED` | executions sans contenu prive : `{ id, userId, workflow, status, startedAt, endedAt, errorCode }` |
| GET | `/api/admin/stats` | `{ users, activeAgents, runs24h, failedRuns24h, sends24h, aiCalls24h, aiTokens24h }` |

## Endpoints internes (n8n uniquement)

Prefixe `/internal`, authentifies par en-tete `X-Internal-Token` (secret partage, jamais expose par le reverse proxy).

| Methode | Route | Workflow |
| --- | --- | --- |
| POST | `/internal/workflows/search` | W01 : recherche pour tous les agents actifs dont l'heure est due (`{ force: bool }`) |
| POST | `/internal/workflows/prepare` | W02 : genere les dossiers des offres >= seuil (mode ASSISTED/AUTO) |
| POST | `/internal/workflows/send` | W03 : envois automatiques preautorises (mode AUTO uniquement) |
| POST | `/internal/workflows/follow-up` | W04 : synchronisation Gmail, classification, propositions de relance |
| POST | `/internal/workflows/daily-summary` | resume quotidien |
| GET | `/internal/health` | sante |

Chaque appel retourne `{ runIds: [], processed, succeeded, failed, details: [] }`.
