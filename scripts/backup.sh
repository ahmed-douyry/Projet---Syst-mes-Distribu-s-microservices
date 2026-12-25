#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
[[ -f .env ]] || exit 1
set -a; source .env; set +a
umask 077
mkdir -p backups
stamp=$(date -u +%Y%m%dT%H%M%SZ)
for db in keycloak customer account chat; do
  docker compose exec -T -e PGPASSWORD="$POSTGRES_PASSWORD" postgres pg_dump -U postgres -Fc "$db" > "backups/${db}-${stamp}.dump"
done
printf '%s\n' "$stamp" > backups/latest
printf 'Sauvegardes créées: backups/*-%s.dump\n' "$stamp"
