-- Rôle applicatif OpportunityAI, séparé du compte utilisé par n8n.
-- Idempotent. À exécuter avec le compte propriétaire (jobagent) :
--   docker exec -i jobagent-postgres psql -U jobagent -d jobagent -v app_password="..." < database/create-app-role.sql
-- Le rôle n'est pas super-utilisateur et ne reçoit aucun droit sur le schéma public (tables n8n).

SELECT format('CREATE ROLE jobagent_app LOGIN NOSUPERUSER NOCREATEDB NOCREATEROLE PASSWORD %L', :'app_password')
WHERE NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'jobagent_app')
\gexec

-- Met à jour le mot de passe si le rôle existait déjà (rotation).
SELECT format('ALTER ROLE jobagent_app PASSWORD %L', :'app_password')
\gexec

CREATE SCHEMA IF NOT EXISTS app AUTHORIZATION jobagent_app;
ALTER SCHEMA app OWNER TO jobagent_app;

-- Le rôle applicatif ne voit pas les données de n8n.
REVOKE ALL ON SCHEMA public FROM jobagent_app;
REVOKE CREATE ON SCHEMA public FROM PUBLIC;
REVOKE ALL ON ALL TABLES IN SCHEMA public FROM jobagent_app;
ALTER ROLE jobagent_app SET search_path = app;
