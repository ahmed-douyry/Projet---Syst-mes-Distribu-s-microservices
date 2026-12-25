#!/usr/bin/env python3
"""Create a production realm without the checked-in demo users or localhost URLs."""
import json
import os
import pathlib
import sys

root = pathlib.Path(__file__).resolve().parents[1]
domain = os.environ.get('DOMAIN', '').strip()
if not domain or any(c not in 'abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789.-' for c in domain):
    sys.exit('DOMAIN invalide')
realm = json.loads((root / 'keycloak/realm-ebank.json').read_text())
realm['users'] = []
realm.pop('id', None)
for client in realm.get('clients', []):
    if client.get('clientId') == 'ebank-angular':
        client['redirectUris'] = [f'https://{domain}/*']
        client['webOrigins'] = [f'https://{domain}']
        client['rootUrl'] = f'https://{domain}'
        client['baseUrl'] = f'https://{domain}'
        client.pop('secret', None)
output = root / 'infra/keycloak/realm-production.json'
output.parent.mkdir(parents=True, exist_ok=True)
output.write_text(json.dumps(realm, indent=2) + '\n')
output.chmod(0o600)
print(f'Realm préparé : {output}')
