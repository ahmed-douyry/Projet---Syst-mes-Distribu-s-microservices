#!/usr/bin/env python3
"""Materialize a local Keycloak realm with ignored, environment-supplied demo passwords."""
import json
import os
import pathlib
import re
import sys

ROOT = pathlib.Path(__file__).resolve().parents[1]
SOURCE = ROOT / "keycloak/realm-ebank.json"
DESTINATION = ROOT / "keycloak/realm-ebank.local.json"
PASSWORDS = {
    "DEMO_CLIENT_PASSWORD", "DEMO_OTHER_PASSWORD", "DEMO_ADVISOR_PASSWORD",
    "DEMO_CLIENT_1_PASSWORD", "DEMO_CLIENT_2_PASSWORD", "DEMO_ADMIN_PASSWORD",
}

values = {key: os.environ.get(key, "") for key in PASSWORDS}
missing = [key for key, value in values.items() if not value or value.startswith("REPLACE")]
if missing:
    sys.exit("Valeurs locales requises : " + ", ".join(sorted(missing)))

realm = json.loads(SOURCE.read_text(encoding="utf-8"))
pattern = re.compile(r"^\$\{([A-Z0-9_]+)\}$")

def replace(item):
    if isinstance(item, dict):
        return {key: replace(value) for key, value in item.items()}
    if isinstance(item, list):
        return [replace(value) for value in item]
    if isinstance(item, str):
        match = pattern.match(item)
        return values[match.group(1)] if match and match.group(1) in values else item
    return item

DESTINATION.write_text(json.dumps(replace(realm), ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
os.chmod(DESTINATION, 0o600)
