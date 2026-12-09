# JobAgent AI

> **Evolution en cours vers OpportunityAI** (opportunites professionnelles et academiques, campagnes multiples, architecture multi-agents). Documents a valider :
> [cahier des charges v2.0](docs/cahier-des-charges/opportunityai-cdc.tex), [roadmap et backlog](docs/roadmap.md), [analyse et plan de migration](docs/plan-migration-opportunityai.md).

JobAgent AI est un projet SaaS visant a assister les candidats dans leur recherche d'emploi : collecte et analyse d'offres, adaptation des CV, preparation des candidatures et suivi des echanges avec les recruteurs.

## Objectifs

- Automatiser les taches repetitives tout en gardant une validation humaine pour les candidatures.
- Proteger les donnees personnelles et les documents des candidats.
- Construire une architecture modulaire, evolutive et adaptee a un futur SaaS multi-utilisateur.
- Utiliser les API, flux et mecanismes d'automatisation uniquement lorsque leur usage est autorise.

## Architecture cible

| Composant | Technologie | Etat |
| --- | --- | --- |
| Interface web | Angular, Tailwind CSS | A venir |
| API metier | Spring Boot | A venir |
| Base de donnees | PostgreSQL 16 | Phase 1 |
| Orchestration | n8n 3.5.5 | Phase 1 |
| Intelligence artificielle | Fournisseur LLM configurable, local ou distant | A venir |
| Automatisation complementaire | Python et Playwright, si autorises | A venir |
| Conteneurisation | Docker Compose | Phase 1 |

En phase 1, PostgreSQL et n8n sont prepares pour un usage local. PostgreSQL n'expose aucun port sur l'hote et n8n est publie uniquement sur l'interface de boucle locale `127.0.0.1:5679`.

## Prerequis

- Windows 11 et PowerShell.
- Docker Desktop demarre et Docker Compose v2 disponible.
- Git.
- Node.js et npm pour les phases frontend ulterieures.
- JDK 25 LTS et Maven pour compiler ou tester le backend.

Python, Angular et Spring Boot ne sont pas necessaires pour cette phase. Java 25 et Maven ne sont requis que pour developper ou valider le backend, pas pour demarrer les services Docker de phase 1. Le demarrage des services requiert le telechargement des images Docker n8n et PostgreSQL.

## Structure du projet

```text
JobAgent-AI/
|-- automation/       # Workflows et automatisations a venir
|-- backend/          # API Spring Boot a venir
|-- database/         # Scripts et evolution du schema a venir
|-- deployment/       # Configuration de deploiement a venir
|-- docs/             # Documentation complementaire a venir
|-- frontend/         # Application Angular a venir
|-- .env              # Secrets locaux (non versionnes)
|-- .env.example      # Exemple sans secret
|-- .gitignore
|-- docker-compose.yml
|-- README.md
```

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

## Sauvegarde PostgreSQL

La sauvegarde doit etre stockee hors des volumes Docker et protegee comme une donnee sensible. Exemple PowerShell pour produire un dump PostgreSQL au format personnalise :

```powershell
New-Item -ItemType Directory -Force .\backups | Out-Null
$dump = "jobagent-$((Get-Date).ToString('yyyyMMdd-HHmmss')).dump"
docker compose exec -T postgres pg_dump -U jobagent -d jobagent -Fc -f "/tmp/$dump"
if ($LASTEXITCODE -ne 0) { throw "Echec de pg_dump" }
docker compose cp "postgres:/tmp/$dump" ".\backups\$dump"
if ($LASTEXITCODE -ne 0) { throw "Echec de la copie de la sauvegarde" }
docker compose exec -T postgres rm -f "/tmp/$dump"
```

Sauvegarder egalement `.env` de maniere chiffree et conserver les sauvegardes dans un emplacement securise. Une restauration doit etre testee sur un environnement distinct avant toute utilisation en production.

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

1. **Phase 1 :** PostgreSQL, n8n et environnement Docker local.
2. **Phase 2 :** collecte d'offres par API autorisee, flux RSS et alertes emploi.
3. **Phase 3 :** profil candidat et gestion des CV.
4. **Phase 4 :** analyse des offres et score de compatibilite.
5. **Phase 5 :** generation de CV et lettres de motivation personnalises.
6. **Phase 6 :** candidatures assistees sur les canaux autorises, avec validation humaine.
7. **Phase 7 :** suivi des candidatures et des reponses Gmail.
8. **Phase 8 :** developpement de l'API Spring Boot.
9. **Phase 9 :** developpement de l'interface Angular.
10. **Phase 10 :** authentification, securite et gestion multi-utilisateur.
11. **Phase 11 :** tests et preparation du deploiement cloud.

Les phases suivantes commenceront uniquement apres instruction explicite.
