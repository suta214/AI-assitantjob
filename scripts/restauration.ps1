# Restauration OpportunityAI a partir d'une sauvegarde de .\backups.
# ATTENTION : remplace les donnees ACTUELLES de l'application (comptes, profils, campagnes, candidatures, documents).
# Les donnees de n8n ne sont pas touchees. Une confirmation ecrite est demandee.
# Usage :  powershell -ExecutionPolicy Bypass -File .\scripts\restauration.ps1 -Base .\backups\opportunityai-base-AAAAMMJJ-HHMMSS.dump [-Documents .\backups\opportunityai-documents-....tar.gz]
param(
    [Parameter(Mandatory = $true)][string]$Base,
    [string]$Documents
)
$ErrorActionPreference = 'Stop'
if (-not (Test-Path $Base)) { throw "Sauvegarde introuvable : $Base" }
if ($Documents -and -not (Test-Path $Documents)) { throw "Archive de documents introuvable : $Documents" }

Write-Host "Cette operation remplace les donnees actuelles de l'application par celles de :" -ForegroundColor Yellow
Write-Host "  $Base"
if ($Documents) { Write-Host "  $Documents" }
$ok = Read-Host "Tapez RESTAURER pour continuer"
if ($ok -ne 'RESTAURER') { Write-Host "Restauration annulee."; exit 1 }

Write-Host "Arret du serveur de l'application..."
docker compose stop backend | Out-Null
try {
    docker cp $Base jobagent-postgres:/tmp/restore.dump
    docker exec jobagent-postgres sh -c 'psql -U "$POSTGRES_USER" -d "$POSTGRES_DB" -qc "CREATE SCHEMA IF NOT EXISTS app"'
    docker exec jobagent-postgres sh -c 'pg_restore -U "$POSTGRES_USER" -d "$POSTGRES_DB" --clean --if-exists -n app --no-owner /tmp/restore.dump'
    if ($LASTEXITCODE -ne 0) { throw "Echec de pg_restore" }
    docker exec jobagent-postgres rm -f /tmp/restore.dump | Out-Null
} finally {
    docker compose start backend | Out-Null
}
if ($Documents) {
    Write-Host "Restauration des documents..."
    docker cp $Documents jobagent-backend:/tmp/restore-docs.tar.gz
    docker exec jobagent-backend sh -c 'rm -rf /app/data/documents/* && tar xzf /tmp/restore-docs.tar.gz -C /app/data && rm -f /tmp/restore-docs.tar.gz'
    if ($LASTEXITCODE -ne 0) { throw "Echec de la restauration des documents" }
}
Write-Host "Restauration terminee. Verifiez l'application sur http://localhost:4200."
