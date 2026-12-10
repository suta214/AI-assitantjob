# OpportunityAI — Roadmap et backlog fonctionnel

Version 2.1 — 9 décembre 2026 — plan v2.0 validé ; **roadmap optimisée (MVP réduit) à valider**.
Référence : [cahier des charges v2.0](cahier-des-charges/opportunityai-cdc.tex), [analyse et plan de migration](plan-migration-opportunityai.md), [rapport L0](rapport-L0.md).

Légende : **MVP** = première version utilisable en production personnelle ; **V2** = version suivante ; **V3** = ouverture multi-utilisateur commerciale.
Les estimations sont en jours de développement effectif, pour une personne assistée, et restent indicatives.

## Roadmap optimisée : MVP réduit en environ 20 jours

Objectif : une première utilisation réelle le plus tôt possible, par un **parcours vertical complet** :
profil → campagne → collecte réelle → compatibilité → résultats → préparation → validation → envoi → suivi.
Chaque étape livre un incrément utilisable ; rien n'est « terminé » sans test exécuté.

| Étape | Contenu | Critère de fin vérifiable | Estimation |
| --- | --- | --- | --- |
| L0 ✅ | Stabilisation (fait) : Java 21, compilation, rôle BDD séparé de n8n, Docker backend, correctif CSRF, endpoints tableau de bord / notifications / RGPD, 17 tests backend + 5 frontend | Voir [rapport L0](rapport-L0.md) | 1,5 j (réalisé) |
| S1 ✅ | *Réalisé le 2026-12-09 : migration V2 additive appliquée sur PostgreSQL (sauvegarde préalable), API `/api/campaigns` (création, modification versionnée, duplication, activation, pause, reprise, archivage, suppression, historique), planification par fuseau horaire, filtre géographique avec exclusions prioritaires, 15 nouveaux tests dont l'isolation entre comptes.* Modèle v2 minimal : `Opportunity` unifiée (famille emploi / académique / bourse / formation, URL officielle, date de collecte, statut ouverte / fermée / à vérifier, date de dernière vérification), `Campaign` + critères versionnés + planification, référentiel pays ISO 3166 + continents, sources typées par famille | Migration V2 appliquée sur PostgreSQL ; tests d'isolation entre utilisateurs | 3 j |
| S2 ✅ | *Réalisé le 2026-12-09 : écrans Campagnes (liste, assistant en 5 étapes, pause / reprise / duplication / archivage / suppression), 10 types de pièces du dossier, sélection des documents par campagne, interface en français (dates), test de bout en bout dans le navigateur.* Campagnes API + écrans : liste, assistant de création / modification, duplication, activation / pause / reprise / archivage, sélecteur de pays avec recherche et exclusions, mode (recherche / **assisté par défaut** / automatique), quotas, score minimum ; **dossier de candidature** : types de documents (CV professionnel, CV académique, lettre, diplôme, relevé de notes, certificat de langue, recommandation, portfolio), plusieurs versions par type, et choix par campagne des documents que l’agent peut utiliser | T15 (ajout d'un pays pris en compte sans code), T17 (date de fin), T18 (exclusion prioritaire) | 3 j |
| S3 ✅ | *Réalisé le 2026-12-10 : orchestrateur intégré (vérification toutes les 5 minutes des campagnes actives, reprise des recherches bloquées, une seule exécution par campagne), route interne `/internal/orchestrator/tick` protégée par jeton, workflow n8n générique fourni (non importé, données n8n intactes, voir [workflows-n8n.md](workflows-n8n.md)), recherche manuelle, filtre par critères de campagne, score minimum de la campagne, notifications, historique, arrêt d urgence (liste des campagnes et tableau de bord), gestionnaire de sources (activation et ajout de flux RSS par un administrateur, source créée désactivée), horaires affichés dans le fuseau de la campagne. Testé sur Arbeitnow et Remotive réels. Reste : sources marocaines et académiques, à valider une par une.* Orchestrateur `/internal/orchestrator/tick` + **un seul** workflow n8n générique + historique d'exécution + arrêt d'urgence + collecte emploi (Arbeitnow, Remotive, RSS) + import manuel par URL (toutes familles) + gestionnaire de sources dans l'interface | Une campagne active produit des opportunités réelles via n8n ; T23 arrêt d'urgence | 3 j |
| S4 ✅ | *Réalisé le 2026-12-10 : passerelle IA unique (`AiGateway`) avec 5 fournisseurs interchangeables par configuration (modèles de texte par défaut, Gemini, Claude, OpenAI, Ollama). Règles appliquées avant chaque appel : consentement IA, aucune donnée personnelle vers une offre gratuite (Gemini par défaut), fournisseur payant jamais appelé sans plafond mensuel et sans prix configurés, quota quotidien par utilisateur ; repli automatique sur les modèles de texte en cas de blocage ou d échec, avec explication ; coût estimé journalisé (migration V3). Carte « Intelligence artificielle » dans les paramètres, test de connexion avec données fictives pour l'administrateur. 13 nouveaux tests (règles et clients face à un faux serveur). Non testé contre un vrai fournisseur : aucune clé fournie. Reporté en S5 : extraction des pages officielles, en même temps que la validation des sources académiques.* `AiProvider` (modèles de texte, Gemini, Claude, OpenAI, Ollama), routage selon la sensibilité des données, plafonds jour / mois, limitation des appels, secours ; extraction des pages officielles (universités, bourses, Ausbildung) pour 3 à 5 sources validées | T24 plafond IA ; aucune donnée personnelle vers un fournisseur non autorisé (test) | 2 j |
| S5 ✅ | *Réalisé le 2026-12-10 : le score sépare les conditions bloquantes (offre expirée, date limite dépassée, candidatures fermées, langue ou droit au travail impératifs) des préférences et des inconnues ; statut « à vérifier » pour toute opportunité académique non confirmée ; dédoublonnage par source, par lien et entre deux sites (même intitulé et même entreprise sur 60 jours) ; écran Opportunités unique avec filtre par type (emploi, études, bourses, formation), statut et date limite. 4 nouveaux tests (T16, T19, T20). Reporté : extraction des pages officielles, avec la validation des sources académiques.* Matching v2 (emploi et académique : obligatoires / préférences / inconnues), dédoublonnage inter-campagnes, écran Opportunités unique avec filtres par famille | T16 dédoublonnage, T19 date limite dépassée, T20 statut à vérifier | 2 j |
| S6 ✅ | *Réalisé le 2026-12-10 : dossier rédigé par l'IA (Gemini, repli automatique sur les modèles de texte en cas de panne, 2 nouvelles tentatives sur erreur 500/503) à partir du seul profil confirmé ; choix du CV selon le type d opportunité et les documents autorisés par la campagne ; contrôle anti-invention (compétences, langues, diplômes, années, droit au travail) avant toute validation ; validation versionnée, envoi par e-mail en mode test uniquement (DRY_RUN), anti-doublon, historique complet ; bouton « Préparer le dossier » sur chaque opportunité. Mode automatique livré en avance : après chaque recherche, les dossiers des offres compatibles sont préparés et, en mode automatique, envoyés seuls s ils ont une adresse e-mail, aucun problème détecté et des quotas disponibles. Testé de bout en bout avec Gemini sur un compte fictif.* Candidature assistée : choix automatique de la bonne version de CV, **CV adapté à chaque offre ou formation**, lettre de motivation, email ou message de candidature, lettre / projet d’études pour l’académique, liste des pièces du dossier ; génération (modèles ou IA consentie), contrôle anti-invention, validation, envoi email **DRY_RUN** puis Gmail sur autorisation, idempotence, quotas, journal | T21, T22 ; aucun envoi réel en test | 3 j |
| S7 ✅ | *Réalisé le 2026-12-10 : réponses reçues saisies et classées (refus, entretien, demande d information, accusé de réception) avec mise à jour du statut après confirmation ; relances préparées (fr / en / de) et envoyées sans doublon, au plus 2 espacées de 7 jours ; date d entretien ; page Échéances et carte sur le tableau de bord ; rappels automatiques uniques (entretien sous 24 h, date limite sous 3 jours, relance conseillée) ; migration V4. Testé de bout en bout.* Mode automatique (envoi sans validation, uniquement par email et selon les règles approuvées : score minimum, quotas, horaires, exclusions) ; suivi et échéances : statuts et Kanban, dates limites, rappels par notification, vue calendrier (liste) | Rappel généré avant une échéance réelle | 2 j |
| S9 ✅ | *Réalisé le 2026-12-10 : assistant flottant sur toutes les pages ; avec Gemini, réponses rédigées à partir des données réelles (profil confirmé, campagnes, opportunités, candidatures, échéances), liens limités aux pages de l application ; brouillon de campagne proposé puis créé seulement au clic, en brouillon ; sans IA ou en cas de panne, mode guidé par règles. Testé avec Gemini.* **Assistant conversationnel (chatbot)** dans l'application : répond aux questions sur les offres, les scores, le profil et les campagnes ; crée ou modifie une campagne par la conversation, toujours avec confirmation avant enregistrement ; s'appuie sur `AiProvider` (S4) et sur les données de l'utilisateur, sans envoyer de données personnelles à un fournisseur non autorisé ; sans IA, mode guidé (questions fréquentes et raccourcis) | Le chatbot crée une campagne réelle après confirmation ; test : aucune donnée personnelle vers un fournisseur non autorisé | 2 j |
| S8 ✅ | *Réalisé le 2026-12-10 : design « Majorelle » sur tous les écrans (au lieu de Tailwind, à la demande de l utilisatrice), parcours complet testé dans le navigateur à chaque étape, scripts de démarrage, sauvegarde et restauration (restauration vérifiée sur une base séparée), README réécrit.* Tailwind CSS sur les 9 écrans MVP, test E2E du parcours vertical, sauvegarde et restauration testées, documentation | Parcours complet rejoué sans erreur | 2 j |

Total MVP réduit : **22 jours** avec le chatbot (L0 compris : 23,5). Chemin : S1 → S2 → S3 → (S4 ∥ S5) → S6 → S7 → S9 → S8 ; le style Tailwind peut avancer en parallèle dès S2.

**Reporté après le MVP réduit** (V2) : agent Mobilité (au-delà de liens officiels), lecture et classification Gmail des réponses, formulaires Playwright, régions / villes GeoNames et zones personnalisées, catégories personnalisées avancées, statistiques avancées et graphiques, pages secondaires (statistiques, administration avancée), mode sombre, PWA.

## Sources proposées (à valider une par une)

Aucune source n'est activée sans ta validation. **Mise à jour du 10/12/2026** : connecteur « page officielle » réalisé (l'IA lit la page publique, sans donnée personnelle ; un intitulé absent de la page, un lien absent de la page ou une date limite non citée mot pour mot sont rejetés ; page relue au plus deux fois par jour). 5 sources testées sur leurs vraies pages et ajoutées désactivées (migration V5) ; bouton « Tester » pour l administrateur. Pour chacune : vérifier les conditions d'utilisation et `robots.txt`, puis choisir le mode d'accès. Les plateformes qui interdisent l'automatisation restent en **import manuel par lien** ou **alertes email**. Chaque opportunité conserve l'URL officielle, la date de collecte, le statut et la date de dernière vérification.

| Famille | Source | Mode envisagé | Statut |
| --- | --- | --- | --- |
| Emploi international | Arbeitnow (API publique) | API | Déjà intégrée |
| Emploi international | Remotive (API publique) | API | Déjà intégrée |
| Emploi international | We Work Remotely | RSS | À vérifier |
| Emploi international | Adzuna | API (clé gratuite) | À vérifier — Maroc non couvert |
| Emploi international | Jooble | API (clé sur demande) | À vérifier |
| Emploi Allemagne / Ausbildung | Bundesagentur für Arbeit — Jobsuche | API | À vérifier (statut d'usage à confirmer) |
| Emploi Maroc | Portail emploi public (emploi-public.ma), page des concours | Page officielle lue par l'IA | **Ajoutée, désactivée** — testée le 10/12/2026 (concours réels avec dates limites) |
| Emploi Maroc | ANAPEC, page des offres | Page officielle lue par l'IA | **Ajoutée, désactivée** — testée (offres réelles ; candidature sur le site ANAPEC) |
| Recherche / doctorats | EURAXESS (Commission européenne) | Page officielle lue par l'IA | **Ajoutée, désactivée** — testée (postes réels avec dates limites) |
| Emploi Maroc | Rekrute, autres job boards privés | Import manuel / alertes email | CGU probablement restrictives |
| Universités | DAAD — International Programmes | Page officielle surveillée | À vérifier |
| Universités | Hochschulkompass (HRK) | Page officielle surveillée | À vérifier |
| Bourses | Campus France, bourses pour étudiants étrangers | Page officielle lue par l'IA | **Ajoutée, désactivée** — testée (Eiffel, Europa, Procore) |
| Universités | Universitaly (Italie) | Page officielle surveillée | À vérifier |
| Universités | Sites officiels des établissements ciblés | Import par URL + revérification | MVP |
| Bourses | DAAD — base des bourses | Page officielle | Écartée pour l'instant : page construite en JavaScript, illisible sans navigateur |
| Études + bourses | Erasmus Mundus, catalogue des masters (EACEA) | Page officielle lue par l'IA | **Ajoutée, désactivée** — testée (masters réels) |
| Bourses | Australia Awards, Chevening, Fulbright, Türkiye Bursları, Stipendium Hungaricum, Eiffel | Page officielle surveillée | À vérifier |
| Ausbildung / Dual Studium | Make it in Germany (portail officiel) | Page officielle | Écartée pour l'instant : liste d'offres chargée en JavaScript |
| Ausbildung | Jobbörse de la Bundesagentur für Arbeit (filtre Ausbildung) | API (voir ci-dessus) | À vérifier |
| Ausbildung | Bourse des places d'apprentissage des IHK | Page officielle surveillée | À vérifier |
| Dual Studium | Annuaires privés (ex. wegweiser-duales-studium.de) | Import manuel | CGU à vérifier |

## Fournisseur d'IA : abstraction `AiProvider`

- Fournisseurs : **modèles de texte sans IA** (par défaut), Gemini, Claude, OpenAI, Ollama. Le fournisseur et le modèle sont configurables, sans modification de code.
- Garde-fous : plafond d'appels par jour et par utilisateur, plafond mensuel de dépense estimée, limitation du débit, chaîne de secours (fournisseur indisponible → fournisseur suivant → modèles de texte).
- **Routage selon la sensibilité** :
  - *Données publiques* (texte d'une offre ou d'une page d'université) : tout fournisseur autorisé, y compris une offre gratuite.
  - *Données personnelles* (CV, diplômes, relevés, profil) : uniquement un fournisseur qui n'utilise pas les données pour l'entraînement, **et** après ton consentement explicite. Sinon, génération par modèles de texte.
- Constats sur Gemini (documentation officielle consultée le 9 décembre 2026) :
  - Offre gratuite : Google peut utiliser les contenus pour améliorer ses produits, des relecteurs humains peuvent les lire, et la documentation demande de ne pas y envoyer d'informations personnelles ou confidentielles. Elle est donc limitée aux données publiques.
  - Offre payante : les contenus ne servent pas à l'entraînement.
  - Le Maroc figure parmi les régions disponibles.
  - Les quotas gratuits (requêtes par minute et par jour) ne sont pas publiés : ils ne sont visibles que dans AI Studio, avec un compte. Ils seront relevés à l'activation.
  - Modèle envisagé pour l'extraction : `gemini-3.5-flash-lite`. En offre payante : 0,30 $ / 2,50 $ par million de jetons en entrée / sortie.
  - L'en-tête d'authentification et le nom exact du champ de schéma JSON de `generateContent` sont à confirmer au premier appel réel.
- Aucune clé ni aucun abonnement payant sans ton autorisation.

## Vue d'ensemble des lots (plan initial de 50 jours, conservé pour référence)

| Lot | Contenu | Livrable vérifiable | Estimation |
| --- | --- | --- | --- |
| L0 | Stabilisation de l'existant : finir le socle backend v1 utile (sécurité, profil, documents, IA, envoi), tests | Backend compilé, tests T01–T14 automatisés sur le socle | 3 j |
| L1 | Modèle de données v2 : Opportunity (+ sous-types), référentiels géographiques et catégories, profil étendu, documents typés | Migrations Flyway v2, API référentiels, profil complet | 5 j |
| L2 | Campagnes : CRUD, duplication, cycle de vie, critères pro/académiques, géographie, documents autorisés, planification | Création d'une campagne de bout en bout depuis l'API | 5 j |
| L3 | Orchestrateur + workflow n8n générique + exécutions + quotas + arrêt d'urgence | T15, T17, T23 passent ; exécutions visibles | 4 j |
| L4 | Agent Emploi + Agent Matching v2 (par famille, poids par campagne) | Campagnes emploi fonctionnelles avec sources réelles | 4 j |
| L5 | Agents Universités, Bourses, Formations : sources officielles surveillées, extraction IA, import par URL, statut d'ouverture | Campagnes académiques/bourses/Ausbildung fonctionnelles | 7 j |
| L6 | Agent Documents + Agent Candidature (email) : dossiers pro et académiques, validation, envoi idempotent | Chaîne candidature assistée complète | 4 j |
| L7 | Agent Suivi : Gmail, classification, relances, entretiens, échéances, rappels, export iCalendar | Calendrier et suivi opérationnels | 4 j |
| L8 | Frontend Angular + Tailwind : 20 pages, assistant de campagne, Kanban, calendrier, statistiques | Interface MVP complète et responsive | 10 j (en parallèle de L2–L7) |
| L9 | Sécurité, conformité, sauvegardes, tests E2E, CI, déploiement VPS, documentation | Version pilote en ligne (après ta validation) | 4 j |

Chemin critique MVP : L0 → L1 → L2 → L3 → (L4 ∥ L5) → L6 → L7 → L9, avec L8 mené en parallèle à partir de L2.
Total indicatif : environ 50 jours de développement, soit 8 à 10 semaines à temps partiel soutenu.

## Backlog fonctionnel

### Campagnes (MVP)
- [MVP] Créer, modifier, dupliquer, supprimer une campagne.
- [MVP] Activer, mettre en pause, reprendre, archiver ; statut « terminée » à la date de fin.
- [MVP] Lancement manuel ; historique d'exécution avec résultats et erreurs.
- [MVP] Planification : manuelle, quotidienne, plusieurs horaires par jour, hebdomadaire, jours spécifiques, début/fin, durée illimitée, fuseau horaire.
- [MVP] Mode par campagne (recherche, assisté, automatique), score minimum, quotas jour/semaine, horaires autorisés, exclusions.
- [MVP] Documents autorisés par campagne.
- [MVP] Instantané des critères à chaque exécution (traçabilité).
- [V2] Modèles de campagnes partagés ; suggestions de critères à partir du profil.

### Géographie
- [MVP] Référentiel complet des pays (ISO 3166-1) avec continents, recherche et sélection multiple.
- [MVP] Monde entier, continents, pays, régions et villes (saisie libre normalisée), exclusions prioritaires.
- [MVP] Zones personnalisées réutilisables.
- [MVP] Télétravail sans restriction / accessible depuis le pays de résidence.
- [V2] Référentiel GeoNames (régions et villes) avec autocomplétion ; carte des opportunités.

### Catégories
- [MVP] Catégories de référence (emploi, stage/alternance, académique, formation, financement) et catégories personnalisées.
- [V2] Programmes d'échange et de mobilité dédiés.

### Profil et documents
- [MVP] Nationalités, pays de résidence, projets, certifications (score, date de validité), notes et moyennes facultatives, budget, autorisations de travail et de séjour par pays.
- [MVP] Types de documents étendus (CV pro/académique, relevés, certificats linguistiques, recommandations, portfolio) et versions.
- [MVP] Consentement explicite avant transmission de documents.
- [V2] Extraction assistée des relevés de notes et certificats.

### Agents
- [MVP] Orchestrateur : campagnes dues, quotas, plafond IA, reprises limitées, délais, journal.
- [MVP] Emploi : connecteurs API/RSS existants (Arbeitnow, Remotive) + nouvelles sources validées, import manuel, liens de candidature, visa et télétravail.
- [MVP] Universités / Bourses / Formations : connecteur « page officielle surveillée » (URL validée par l'admin, respect robots.txt et CGU, extraction IA en JSON validé, cache par empreinte), import par URL, statut ouverte/fermée/à vérifier.
- [MVP] Matching v2 : scorers par famille, obligatoires vs préférences, inconnues, dédoublonnage inter-campagnes.
- [MVP] Documents : CV adapté, lettres pro et académiques, statement of purpose, réponses de formulaires, uniquement à partir des faits confirmés.
- [MVP] Candidature : email (Gmail OAuth) avec validation ; escalade humaine pour formulaires, CAPTCHA, paiement, déclaration.
- [MVP] Suivi : lecture Gmail autorisée, classification, relances, entretiens, échéances, rappels.
- [MVP] Mobilité (minimal) : fiches de liens officiels par pays gérées par l'admin, rappel « aucune garantie ».
- [V2] Mobilité : extraction des conditions de visa depuis sources gouvernementales, liste de documents requis.
- [V2] Candidature par formulaire : worker Python + Playwright sur plateformes explicitement autorisées.
- [V3] Extension navigateur avec confirmation humaine.

### Interface (Angular + Tailwind)
- [MVP] Les 20 pages du cahier des charges, filtres avancés, tableaux, cartes, Kanban, calendrier, graphiques.
- [MVP] Assistant de création de campagne par étapes ; sélecteur géographique avec recherche.
- [MVP] États vides explicites (« aucune donnée ») : jamais de données fictives.
- [V2] Mode sombre, PWA (notifications push), vue carte.

### Statistiques
- [MVP] KPI du dashboard, répartition par pays et catégorie, taux de réponse et d'acceptation, prochaines échéances, activité des agents, coût IA du mois.
- [MVP] Coût estimé des études à partir des seuls frais vérifiés.
- [V2] Tendances temporelles, comparaison de campagnes.

### Sécurité, conformité, exploitation
- [MVP] Socle v1 conservé (cookies HttpOnly, CSRF, BCrypt, limitation de débit, chiffrement des jetons, audit, export/suppression).
- [MVP] Plafond mensuel de dépenses IA, arrêt d'urgence global.
- [MVP] Sauvegarde chiffrée et procédure de restauration testée.
- [V2] Chiffrement applicatif des champs sensibles du profil (nationalité, autorisations, notes).
- [V3] Multi-tenant renforcé, facturation, administration avancée, revue juridique des sources.

## Plan de tests

| Domaine | Tests |
| --- | --- |
| Socle v1 | T01–T14 (cahier des charges v1.0), automatisés |
| Campagnes | T15 ajout de pays pris en compte, T17 date de fin, T18 exclusion prioritaire, duplication indépendante |
| Opportunités | T16 dédoublonnage inter-campagnes, T19 date limite dépassée, T20 statut à vérifier |
| Documents | T21 aucune note inventée, contrôle des faits académiques |
| Candidature | T22 paiement → escalade humaine, idempotence, quotas jour/semaine |
| Pilotage | T23 arrêt d'urgence, T24 plafond IA |
| Interface | Parcours E2E Playwright : création de campagne, validation et envoi d'un dossier (DRY_RUN), accessibilité clavier |
