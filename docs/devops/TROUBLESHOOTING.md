# Dépannage

- `docker compose config --quiet` : détecte une variable manquante ou un montage absent.
- `docker compose ps` et `docker compose logs --tail=150 <service>` : examiner healthcheck et stack traces sans publier les secrets.
- Keycloak non prêt : vérifier PostgreSQL, le realm initial et `KC_HOSTNAME` ; vérifier les enregistrements DNS et TLS depuis un navigateur.
- Service Java non prêt : contrôler sa base, la migration Flyway et Eureka. Une migration échouée bloque l'application ; corriger le SQL ou restaurer une sauvegarde validée.
- Connexion Angular refusée : inspecter `runtime-config.js` dans le navigateur, les redirect URIs Keycloak et l'origine CORS `APP_PUBLIC_ORIGIN`.
- Groq ou Telegram indisponible : vérifier les variables et la sortie HTTPS du serveur ; Telegram utilise long polling, pas un webhook.
- Certificat non émis : vérifier que les ports 80/443 rejoignent Caddy, que les trois noms DNS pointent au serveur, et les journaux `docker compose logs caddy`.
