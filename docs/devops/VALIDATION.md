# Validation locale du 25 décembre 2026

| Contrôle | Résultat |
| --- | --- |
| `mvn verify` sur les cinq modules Java | Réussi |
| `npm test -- --watch=false` | 23 tests réussis sur 11 fichiers |
| `npm run build -- --configuration production` | Réussi, avertissements de budgets CSS/bundle |
| `npm audit --omit=dev --audit-level=critical` | 0 vulnérabilité signalée |
| `docker compose config --quiet` (production et développement) | Réussi avec variables factices |
| `bash -n scripts/*.sh`, JSON realm, `git diff --check` | Réussi |
| Build des six images et smoke test conteneur | Non validés : le moteur Docker Desktop s'est arrêté pendant le build, puis son socket est resté indisponible |
| Connexion Groq, MCP, Telegram, HTTPS public, Keycloak et migrations PostgreSQL | Non exécutés : aucune configuration réelle ni serveur disponible |

Les tests Java ont été relancés pour `customer-service` et `ebank-service` après les changements de sécurité ; le package `ebank-boot` a été recompilé après l'ajout du timeout Groq. Avant une mise en production, exécuter la CI sur `main`, tester le déploiement sur un serveur de préproduction et contrôler les autorisations par propriétaire des ressources métier.

Mise à jour du 25 décembre 2026 : `mvn verify` a réussi sur les cinq services après la mise à jour vers Spring Boot 4.1.4. Le contexte Docker Angular a été corrigé. Les scans des nouvelles images doivent être vérifiés par la CI.
