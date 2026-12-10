# Demarre OpportunityAI en local : services Docker (base, n8n, serveur) puis l'interface sur http://localhost:4200.
# Usage, depuis la racine du projet :  powershell -ExecutionPolicy Bypass -File .\scripts\demarrer.ps1
# Laissez cette fenetre ouverte : la fermer arrete l'interface. Pour tout arreter : Ctrl+C puis  docker compose stop
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
Set-Location $root

docker info *> $null
if ($LASTEXITCODE -ne 0) { throw "Docker Desktop n'est pas demarre : lancez-le puis relancez ce script." }

Write-Host "Demarrage des services Docker..."
docker compose up -d
if ($LASTEXITCODE -ne 0) { throw "Echec de docker compose up" }

Write-Host "Attente du serveur de l'application..."
$ready = $false
for ($i = 0; $i -lt 60; $i++) {
    try {
        $h = Invoke-RestMethod -Uri 'http://127.0.0.1:8080/actuator/health' -TimeoutSec 3
        if ($h.status -eq 'UP') { $ready = $true; break }
    } catch { }
    Start-Sleep -Seconds 3
}
if (-not $ready) { throw "Le serveur ne repond pas : consultez  docker compose logs backend" }
Write-Host "Serveur pret." -ForegroundColor Green

Set-Location (Join-Path $root 'frontend')
if (-not (Test-Path 'node_modules')) {
    Write-Host "Installation des dependances de l'interface (premiere fois)..."
    npm install --no-audit --no-fund
}
Write-Host "Interface : ouvrez http://localhost:4200 des que 'Local:' s'affiche ci-dessous." -ForegroundColor Green
npx ng serve
