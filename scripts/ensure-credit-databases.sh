#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
# init.sh runs only for a fresh volume. Provision new databases on existing Azure volumes too.
docker compose up -d --wait postgres
docker compose exec -T postgres sh -ec \
  'exec psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname postgres -v credit_password="$CREDIT_DB_PASSWORD" -v notification_password="$CREDIT_NOTIFICATION_DB_PASSWORD"' \
  < infra/postgres/ensure-credit-databases.sql
