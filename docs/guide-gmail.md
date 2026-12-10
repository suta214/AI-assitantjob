# Activer l'envoi réel par Gmail

Par défaut, OpportunityAI est en **mode test** (`DRY_RUN`) : aucun e-mail ne part. Ce guide explique comment autoriser l'envoi depuis votre propre adresse Gmail, et la lecture des réponses. C'est gratuit : aucune carte bancaire n'est demandée.

## Ce que l'application pourra faire

- **Envoyer** vos candidatures validées et vos relances depuis votre Gmail (autorisation `gmail.send`).
- **Lire les réponses** dans les fils de vos candidatures, si vous cochez l'option de lecture (autorisation `gmail.readonly`). Seul un extrait de chaque réponse est conservé ; l'application propose un classement (refus, entretien…) que vous confirmez.
- Elle ne peut ni supprimer ni modifier vos e-mails. Vous pouvez retirer l'accès à tout moment : Paramètres → Connecteurs → Déconnecter, ou sur <https://myaccount.google.com/permissions>.

## Étapes (environ 15 minutes)

1. Ouvrez <https://console.cloud.google.com/> avec votre compte Google et créez un projet (par exemple « OpportunityAI »).
2. **API et services → Bibliothèque** : activez l'**API Gmail**.
3. **API et services → Écran de consentement OAuth** :
   - type d'utilisateur : **Externe** ;
   - nom de l'application : OpportunityAI, adresse d'assistance : la vôtre ;
   - champs d'application : ajoutez `.../auth/gmail.send` et `.../auth/gmail.readonly` ;
   - utilisateurs test : **ajoutez votre propre adresse Gmail**. Laissez l'application en mode « Test » : pas besoin de vérification Google pour votre usage personnel.
4. **API et services → Identifiants → Créer des identifiants → ID client OAuth** :
   - type : **Application Web** ;
   - URI de redirection autorisé : `http://localhost:4200/api/connectors/gmail/callback`.
   Copiez l'**ID client** et le **code secret**.
5. Dans le fichier `.env` du projet, ajoutez (sans espaces ni guillemets, ne partagez jamais ces valeurs) :

   ```
   GOOGLE_CLIENT_ID=votre-id-client
   GOOGLE_CLIENT_SECRET=votre-code-secret
   JOBAGENT_MAIL_MODE=GMAIL
   ```

6. Redémarrez le serveur : `docker compose up -d backend`.
7. Dans l'application : **Agent et paramètres → Connecteurs → Connecter Gmail**, puis acceptez les autorisations.

## À savoir

- En mode « Test » de Google, l'autorisation expire au bout de 7 jours : reconnectez Gmail depuis l'application quand elle le demande.
- Pour revenir au mode test sans envoi : remettez `JOBAGENT_MAIL_MODE=DRY_RUN`, puis `docker compose up -d backend`.
- Les garde-fous restent actifs : validation obligatoire en mode assisté, quotas par jour et par semaine, pas de double envoi, arrêt d'urgence, historique de chaque action.
- Testez d'abord avec une candidature envoyée à votre propre adresse.
