#!/bin/sh
set -eu
: "${PUBLIC_API_URL:?PUBLIC_API_URL required}"
: "${PUBLIC_AUTH_URL:?PUBLIC_AUTH_URL required}"
: "${PUBLIC_AUTH_REALM:?PUBLIC_AUTH_REALM required}"
: "${PUBLIC_AUTH_CLIENT_ID:?PUBLIC_AUTH_CLIENT_ID required}"
cat > /tmp/runtime-config.js <<EOF
window.__EBANK_CONFIG__ = {
  apiBaseUrl: "${PUBLIC_API_URL}",
  authUrl: "${PUBLIC_AUTH_URL}",
  authRealm: "${PUBLIC_AUTH_REALM}",
  authClientId: "${PUBLIC_AUTH_CLIENT_ID}"
};
EOF
