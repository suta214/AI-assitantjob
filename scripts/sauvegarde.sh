#!/bin/sh
# Sauvegarde OpportunityAI sur un serveur Linux : base (application + n8n) et documents televerses.
# Usage : ./scripts/sauvegarde.sh   (cron conseille : chaque nuit). Les fichiers vont dans ./backups (exclu de Git).
# Conserve les 14 dernieres sauvegardes. Elles contiennent des donnees personnelles : copiez-les en lieu sur.
set -eu
root=$(cd "$(dirname "$0")/.." && pwd)
dir="$root/backups"
mkdir -p "$dir"
chmod 700 "$dir"
stamp=$(date +%Y%m%d-%H%M%S)

docker exec jobagent-postgres sh -c 'pg_dump -U "$POSTGRES_USER" -d "$POSTGRES_DB" -Fc' > "$dir/opportunityai-base-$stamp.dump"
docker exec jobagent-backend tar czf - -C /app/data documents > "$dir/opportunityai-documents-$stamp.tar.gz"
chmod 600 "$dir"/opportunityai-*-"$stamp".*

# Rotation : on garde les 14 plus recentes de chaque type.
for kind in base documents; do
  ls -1t "$dir"/opportunityai-"$kind"-* 2>/dev/null | tail -n +15 | xargs -r rm -f
done
echo "Sauvegarde terminee : $dir (opportunityai-*-$stamp)"
