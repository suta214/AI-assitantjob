# Mettre OpportunityAI en ligne (24h/24, en HTTPS)

Ce guide sert le jour où vous décidez de faire tourner OpportunityAI sur un serveur, pour que les campagnes
cherchent et que les rappels partent même quand votre PC est éteint. **Rien n'est en ligne aujourd'hui** : tout
ce qui suit est préparé et testé en local, mais aucune étape n'a été réalisée sur un serveur.

## Ce qui est prêt

| Fichier | Rôle |
| --- | --- |
| `deployment/docker-compose.prod.yml` | Surcouche de production : ajoute le service `web`, ferme le port du serveur vers l'extérieur, active les cookies sécurisés. Les noms des conteneurs, volumes et de la base ne changent pas. |
| `frontend/Dockerfile` | Construit l'interface en version production et la sert avec Caddy. |
| `frontend/Caddyfile` | HTTPS automatique (certificat Let's Encrypt gratuit), relais de `/api` vers le serveur, en-têtes de sécurité. Les adresses internes (`/internal`, `/actuator`) renvoient 404 depuis Internet. |
| `scripts/sauvegarde.sh` | Sauvegarde de la base et des documents sur un serveur Linux (à lancer chaque nuit). |

Testé en local le 10/12/2026 : l'interface, le routage des pages, le relais `/api` et le blocage de `/internal`
et `/actuator` fonctionnent ; la configuration de production est valide.

## Ce qu'il vous faut (à décider par vous)

1. **Un serveur Linux** (Ubuntu 24.04 conseillé) avec au moins 2 processeurs, 4 Go de mémoire et 40 Go de disque.
   - Option gratuite : une machine « Always Free » d'Oracle Cloud (processeur ARM). Une carte bancaire est
     demandée à l'inscription pour vérification.
   - Option simple et peu chère : un petit serveur virtuel chez un hébergeur européen (quelques euros par mois).
   - Vérifiez vous-même les prix et conditions du moment : ils changent souvent.
2. **Un nom de domaine** pointant vers l'adresse IP du serveur (enregistrement DNS de type A).
   Un sous-domaine gratuit (DuckDNS, par exemple) suffit pour commencer.
3. Les ports **80 et 443** ouverts dans le pare-feu du serveur (et dans celui de l'hébergeur).

Aucun service payant ne doit être souscrit sans votre accord explicite.

## Mise en ligne, étape par étape

```bash
# 1. Sur le serveur : installer Docker
curl -fsSL https://get.docker.com | sh

# 2. Copier le projet (sans node_modules ni target), puis créer le fichier .env
#    à partir de .env.example. Générer de NOUVEAUX secrets : ne réutilisez pas ceux du PC.
cp .env.example .env
nano .env        # renseigner aussi JOBAGENT_DOMAIN=votre-domaine.exemple

# 3. Préparer le rôle applicatif de la base (une seule fois, voir database/create-app-role.sql)

# 4. Lancer
docker compose -f docker-compose.yml -f deployment/docker-compose.prod.yml up -d --build
```

Ouvrez ensuite `https://votre-domaine.exemple` : le certificat HTTPS est obtenu automatiquement en une minute.

## Après la mise en ligne

- **Gmail** : dans la console Google Cloud, ajoutez l'adresse de redirection
  `https://votre-domaine.exemple/api/connectors/gmail/callback` (voir `docs/guide-gmail.md`).
- **Envoi réel** : il reste en mode test (`JOBAGENT_MAIL_MODE=DRY_RUN`) tant que vous ne le changez pas.
- **Sauvegardes** : programmez `scripts/sauvegarde.sh` chaque nuit (`crontab -e`, puis
  `0 3 * * * /chemin/vers/projet/scripts/sauvegarde.sh`) et copiez régulièrement le dossier `backups/`
  hors du serveur.
- **n8n** reste accessible uniquement depuis le serveur (port 5679 lié à 127.0.0.1). Pour l'ouvrir depuis
  votre PC : `ssh -L 5679:127.0.0.1:5679 utilisateur@serveur`, puis `http://localhost:5679`.
- **Mises à jour** : `git pull`, puis la même commande `up -d --build`.

## Coûts à prévoir

| Poste | Coût |
| --- | --- |
| Serveur | Gratuit (offre « Always Free ») ou quelques euros par mois |
| Domaine | Gratuit (sous-domaine) ou environ 10 € par an |
| Certificat HTTPS | Gratuit (Let's Encrypt, automatique) |
| IA Gemini | Gratuit dans la limite de l'offre gratuite |
| Gmail | Gratuit |

## Sécurité en production

- Le serveur Spring n'est plus joignable directement : seul Caddy l'est, en HTTPS.
- Cookies de session sécurisés (`Secure`, `SameSite=Lax`), HSTS, protection contre l'intégration dans un cadre.
- Les liens de réinitialisation de mot de passe ne sont plus écrits dans les journaux.
- Le fichier `.env` ne doit jamais être copié dans Git ni partagé.
