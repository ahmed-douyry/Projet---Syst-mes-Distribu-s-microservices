# Docker

## Développement

Créer `.env` depuis `.env.example`, renseigner au minimum `KC_ADMIN_PASSWORD`, `GROQ_API_KEY`, `TELEGRAM_TOKEN` et `DISCORD_TOKEN`, ainsi que les trois mots de passe `DEMO_*`, puis :

```bash
docker compose -f compose.dev.yaml up -d --build
docker compose -f compose.dev.yaml ps
docker compose -f compose.dev.yaml logs -f ebank-boot
docker compose -f compose.dev.yaml down
```

Le profil Spring `development` correspond au Compose de développement. Le profil par défaut conserve les lancements Maven locaux existants ; `prod` active PostgreSQL et Flyway. Frontend `http://localhost:4200`, Keycloak `http://localhost:8181` (ou le port défini par `KEYCLOAK_HOST_PORT`), API Gateway `http://localhost:9999`. Le realm de démonstration n'est monté que dans ce fichier de développement. `docker compose down` conserve le volume H2 des conversations seulement. Les bases H2 de `customer-service` et `ebank-service` sont en mémoire et se réinitialisent au redémarrage. Les secrets restent dans `.env` non suivi par Git.

## Production

`compose.yaml` utilise les images GHCR au tag immuable `sha-<commit>`. Aucun port applicatif ou PostgreSQL n'est publié. Seuls 80/443 de Caddy sont publics. Les quatre bases sont dans un volume persistant ; Caddy conserve les certificats dans ses volumes. Les services Java disposent de limites RAM/CPU, d'un utilisateur non-root, d'un système de fichiers en lecture seule et de logs rotatifs. Les healthchecks Java interrogent `/actuator/health/readiness` en interne.

La configuration Angular est générée à chaque démarrage dans `runtime-config.js` à partir des variables `PUBLIC_*`. Ce fichier ne doit contenir aucun secret. Le serveur Nginx gère le routage Angular, le cache des assets et la compression. Pour stopper sans effacer les volumes : `docker compose down`.

Le Dockerfile Angular utilise la racine du dépôt comme contexte de build, car `src/styles.css` importe `design-system/tokens.css`. Construire cette image avec `docker build -f angualr-front/Dockerfile .` ; le `.dockerignore` racine exclut les dépendances et les artefacts locaux.
