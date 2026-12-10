# Sauvegarde OpportunityAI : base de donnees (application + n8n) et documents televerses.
# Usage, depuis la racine du projet :  powershell -ExecutionPolicy Bypass -File .\scripts\sauvegarde.ps1
# Les fichiers vont dans .\backups (exclu de Git). Ils contiennent des donnees personnelles : gardez-les en lieu sur.
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$dir = Join-Path $root 'backups'
New-Item -ItemType Directory -Force $dir | Out-Null
$stamp = (Get-Date).ToString('yyyyMMdd-HHmmss')
$db = Join-Path $dir "opportunityai-base-$stamp.dump"
$docs = Join-Path $dir "opportunityai-documents-$stamp.tar.gz"

Write-Host "Sauvegarde de la base..."
docker exec jobagent-postgres sh -c 'pg_dump -U "$POSTGRES_USER" -d "$POSTGRES_DB" -Fc -f /tmp/opportunityai.dump'
if ($LASTEXITCODE -ne 0) { throw "Echec de pg_dump" }
docker cp jobagent-postgres:/tmp/opportunityai.dump $db
if ($LASTEXITCODE -ne 0) { throw "Echec de la copie de la sauvegarde" }
docker exec jobagent-postgres rm -f /tmp/opportunityai.dump | Out-Null

Write-Host "Sauvegarde des documents..."
docker exec jobagent-backend tar czf /tmp/opportunityai-docs.tar.gz -C /app/data documents
if ($LASTEXITCODE -ne 0) { throw "Echec de l'archive des documents" }
docker cp jobagent-backend:/tmp/opportunityai-docs.tar.gz $docs
if ($LASTEXITCODE -ne 0) { throw "Echec de la copie des documents" }
docker exec jobagent-backend rm -f /tmp/opportunityai-docs.tar.gz | Out-Null

Get-Item $db, $docs | Select-Object Name, @{ n = 'Taille (Ko)'; e = { [math]::Round($_.Length / 1KB) } } | Format-Table -AutoSize
Write-Host "Sauvegarde terminee dans $dir"
Write-Host "Pensez aussi a conserver une copie chiffree du fichier .env (cles et secrets)."
