# OpportunityAI — Roadmap et backlog fonctionnel

Version 2.0 — 9 décembre 2026 — **proposition à valider**.
Référence : [cahier des charges v2.0](cahier-des-charges/opportunityai-cdc.tex), [analyse et plan de migration](plan-migration-opportunityai.md).

Légende : **MVP** = première version utilisable en production personnelle ; **V2** = version suivante ; **V3** = ouverture multi-utilisateur commerciale.
Les estimations sont en jours de développement effectif, pour une personne assistée, et restent indicatives.

## Vue d'ensemble des lots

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
