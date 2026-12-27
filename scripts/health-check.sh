#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
: "${DOMAIN:?DOMAIN missing}"
for host in "$DOMAIN" "auth.$DOMAIN" "api.$DOMAIN"; do
  curl --fail --silent --show-error --max-time 15 "https://$host/" >/dev/null || {
    if [[ "$host" != "api.$DOMAIN" ]]; then exit 1; fi
  }
done
curl --fail --silent --show-error --max-time 15 "https://auth.$DOMAIN/realms/ebank/.well-known/openid-configuration" >/dev/null
for service in discovery-service customer-service ebank-service credit-service ebank-boot credit-notification-service gateway-service; do
  status=$(docker compose exec -T "$service" bash -ec 'exec 3<>/dev/tcp/127.0.0.1/$SERVER_PORT; printf "GET /actuator/health/readiness HTTP/1.0\r\n\r\n" >&3; read -r status <&3; printf "%s" "$status"')
  [[ "$status" == *200* ]] || { echo "$service: $status" >&2; exit 1; }
done
for path in /EBANK-SERVICE/bankAccounts /CUSTOMER-SERVICE/customers; do
  code=$(curl --silent --output /dev/null --write-out '%{http_code}' --max-time 15 "https://api.$DOMAIN$path")
  [[ "$code" == 200 || "$code" == 401 || "$code" == 403 ]] || { echo "$path: HTTP $code" >&2; exit 1; }
done
code=$(curl --silent --output /dev/null --write-out '%{http_code}' "https://api.$DOMAIN/EBANK-BOOT/actuator/health")
[[ "$code" == 404 ]] || { echo 'Actuator est accessible depuis Internet' >&2; exit 1; }
echo 'Smoke test HTTP, Keycloak et services: OK'
