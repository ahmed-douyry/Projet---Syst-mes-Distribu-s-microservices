#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
DEV_ENV_FILE=${DEV_ENV_FILE:-.env}
[[ -f "$DEV_ENV_FILE" ]] || { echo "Fichier local absent: $DEV_ENV_FILE" >&2; exit 1; }
set -a
source "$DEV_ENV_FILE"
set +a
python3 scripts/prepare-demo-realm.py
docker compose --env-file "$DEV_ENV_FILE" -f compose.dev.yaml up -d --build "$@"
