#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
[[ $# == 2 ]] || { echo 'Usage: scripts/restore.sh {keycloak|customer|account|chat} fichier.dump' >&2; exit 2; }
db=$1; file=$2
[[ "$db" =~ ^(keycloak|customer|account|chat)$ && -f "$file" ]] || exit 2
[[ -f .env ]] || exit 1
set -a; source .env; set +a
[[ ${CONFIRM_RESTORE:-} == "$db" ]] || { echo "Définir CONFIRM_RESTORE=$db pour confirmer la restauration" >&2; exit 2; }
if [[ -n $(docker compose ps --status running -q keycloak customer-service ebank-service ebank-boot gateway-service) ]]; then
  echo 'Arrêter les services applicatifs avant la restauration' >&2
  exit 1
fi
docker compose exec -T -e PGPASSWORD="$POSTGRES_PASSWORD" postgres pg_restore -U postgres --role "$db" -d "$db" --clean --if-exists --no-owner < "$file"
echo "Base restaurée: $db. Redémarrer puis vérifier les services."
