#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
for bin in docker curl python3; do command -v "$bin" >/dev/null || { echo "Commande manquante: $bin" >&2; exit 1; }; done
docker compose version >/dev/null
[[ -f .env ]] || { echo '.env manquant' >&2; exit 1; }
[[ $(stat -c %a .env) == 600 ]] || { echo '.env doit avoir les permissions 600' >&2; exit 1; }
set -a; source .env; set +a
for key in DOMAIN ACME_EMAIL GHCR_OWNER IMAGE_TAG POSTGRES_PASSWORD KC_DB_PASSWORD CUSTOMER_DB_PASSWORD ACCOUNT_DB_PASSWORD CHAT_DB_PASSWORD CREDIT_DB_PASSWORD CREDIT_NOTIFICATION_DB_PASSWORD KC_ADMIN_USER KC_ADMIN_PASSWORD GROQ_API_KEY TELEGRAM_TOKEN DISCORD_TOKEN INTERNAL_EVENTS_TOKEN; do
  value=${!key:-}
  [[ -n "$value" && "$value" != REPLACE* && "$value" != 'your-github-user' ]] || { echo "Valeur manquante: $key" >&2; exit 1; }
done
[[ "$IMAGE_TAG" =~ ^sha-[0-9a-f]{40}$ ]] || { echo 'IMAGE_TAG doit être un SHA complet publié par la CI' >&2; exit 1; }
[[ "$DOMAIN" != example.com && "$ACME_EMAIL" != ops@example.com ]] || { echo 'Remplacer les valeurs exemple de DOMAIN et ACME_EMAIL' >&2; exit 1; }
[[ "$GHCR_OWNER" =~ ^[a-zA-Z0-9][a-zA-Z0-9-]*$ ]] || { echo 'GHCR_OWNER invalide' >&2; exit 1; }
export DOMAIN
python3 scripts/prepare-realm.py
mkdir -p deploy-state
if [[ ${1:-} == --rollback ]]; then
  [[ -s deploy-state/previous-tag ]] || { echo 'Aucune version précédente' >&2; exit 1; }
  export IMAGE_TAG=$(cat deploy-state/previous-tag)
  echo "Rollback vers $IMAGE_TAG"
else
  if [[ -f deploy-state/current-tag ]]; then cp deploy-state/current-tag deploy-state/previous-tag; fi
fi
# IMAGE_TAG exported here overrides the env file during compose interpolation.
export IMAGE_TAG
docker compose config --quiet
docker compose pull
scripts/ensure-credit-databases.sh
# Flyway runs on app startup, before readiness. Migration failure blocks the deployment.
if ! docker compose up -d --wait --remove-orphans || ! scripts/health-check.sh; then
  if [[ -s deploy-state/previous-tag && ${1:-} != --rollback ]]; then
    export IMAGE_TAG=$(cat deploy-state/previous-tag)
    docker compose up -d --wait
    scripts/health-check.sh || true
    echo "Échec du déploiement; version précédente restaurée: $IMAGE_TAG" >&2
  fi
  exit 1
fi
printf '%s\n' "$IMAGE_TAG" > deploy-state/current-tag
printf 'Déploiement OK: %s (%s)\n' "$IMAGE_TAG" "$(date -u +%FT%TZ)"
docker compose ps --format 'table {{.Name}}\t{{.Status}}'
