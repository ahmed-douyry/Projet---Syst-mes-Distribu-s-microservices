# Déploiement Ubuntu 24.04

Préparer DNS `DOMAIN`, `api.DOMAIN`, `auth.DOMAIN` pointant vers le serveur. Ouvrir 80 et 443. Installer Docker avec `sudo DEPLOY_USER=<utilisateur> SSH_PORT=<port> scripts/bootstrap-ubuntu.sh` ; conserver la session SSH ouverte pendant la vérification du pare-feu. Le groupe `docker` donne des droits équivalents à root, donc réserver ce compte au déploiement.

Copier ce dépôt dans `/opt/ebank` (ou les fichiers `compose.yaml`, `infra/`, `scripts/`, `keycloak/realm-ebank.json`, `keycloak/themes/`). Créer `/opt/ebank/.env` depuis `.env.example`, renseigner les valeurs réelles puis `chmod 600 .env`. Le mot de passe de chaque base est distinct. Connecter le serveur à GHCR :

```bash
printf '%s' "$GHCR_READ_TOKEN" | docker login ghcr.io -u "$GHCR_USER" --password-stdin
cd /opt/ebank
scripts/deploy.sh
scripts/health-check.sh
```

`GHCR_READ_TOKEN` est un jeton `read:packages`, stocké uniquement sur le serveur pendant la connexion ; ne pas l'inscrire dans `.env`. Les images doivent déjà être publiées sous le `IMAGE_TAG` sélectionné. Seuls les tags immuables `sha-<40 caractères hexadécimaux>` sont acceptés. Les migrations Flyway s'exécutent au démarrage avant le healthcheck. Lire `docker compose logs --tail=100 <service>` en cas d'échec.

Mise à jour : modifier `IMAGE_TAG=sha-<SHA>` dans `.env` puis `scripts/deploy.sh`. Retour applicatif : `scripts/deploy.sh --rollback`. **Une migration SQL n'est pas automatiquement annulée** lors du retour applicatif : sauvegarder et vérifier sa compatibilité avant chaque mise à jour. Ne jamais utiliser `down -v`.

Le workflow CD se déclenche après publication GHCR réussie, elle-même déclenchée uniquement par une CI réussie sur un push `main`. Il déploie le SHA exact testé et publié. Le déclenchement manuel (`workflow_dispatch`) demande le SHA complet et vérifie une exécution CI réussie sur `main` ainsi que la publication GHCR de ce SHA ; l’option rollback restaure le tag précédent enregistré par le serveur.

Configurer dans GitHub l’environnement `production` avec au moins un reviewer obligatoire et désactiver l’accès aux secrets depuis les branches non protégées. Secrets de cet environnement : `SERVER_HOST`, `SERVER_USER`, `SERVER_HOST_KEY` (ligne d’hôte connue et vérifiée) et `SERVER_SSH_KEY`. Donner au compte serveur les droits minimaux sur `/opt/ebank`, Docker et GHCR `read:packages`. Le serveur possède sa connexion GHCR et son `.env`. Aucun hôte Azure n'est présumé ici ; le workflow déploie sur la VM Azure via SSH, sans créer de ressource.

La valeur `INTERNAL_EVENTS_TOKEN` doit être identique pour `customer-service`, `ebank-service` et `ebank-boot`, aléatoire et distincte entre local et production. Elle protège l’endpoint HTTP interne de l’outbox. Les événements sont rejouables avec leur UUID stable ; les notifications dédupliquent les répétitions et l’ADMIN peut relancer les événements arrivés au maximum de 12 tentatives.

Dimensionnement initial estimé : 4 vCPU, 8 Go RAM, 40 Go disque SSD avec marge de sauvegarde, à confirmer par mesure. Prévoir davantage si les builds sont exécutés sur le serveur ; le flux prévu construit les images dans GitHub Actions.

Installer la sauvegarde automatique après le premier déploiement : `sudo cp infra/systemd/ebank-backup@.* /etc/systemd/system/ && sudo systemctl daemon-reload && sudo systemctl enable --now ebank-backup@<utilisateur>.timer`. Contrôler avec `systemctl list-timers` et `journalctl -u ebank-backup@<utilisateur>.service`. Les dumps doivent être copiés vers un stockage hors site chiffré.

## Variables

| Variable `.env` | Usage |
| --- | --- |
| `DOMAIN`, `ACME_EMAIL` | DNS public et Let's Encrypt |
| `GHCR_OWNER`, `IMAGE_TAG` | Namespace GHCR et version immuable `sha-<SHA complet>` |
| `POSTGRES_PASSWORD` | Administration locale PostgreSQL |
| `KC_DB_PASSWORD`, `CUSTOMER_DB_PASSWORD`, `ACCOUNT_DB_PASSWORD`, `CHAT_DB_PASSWORD` | Un mot de passe distinct par base |
| `KC_ADMIN_USER`, `KC_ADMIN_PASSWORD` | Bootstrap administrateur Keycloak |
| `GROQ_API_KEY`, `TELEGRAM_TOKEN`, `DISCORD_TOKEN` | Intégrations externes présentes |
| `INTERNAL_EVENTS_TOKEN` | Jeton partagé pour la livraison interne des événements outbox |
| `MCP_CLIENT_ENABLED` | `false` tant que les endpoints MCP privés ne sont pas validés |
| `GROQ_TIMEOUT` | Délai maximal Groq, format ISO-8601, par défaut `PT60S` |
| `DEMO_CLIENT_PASSWORD`, `DEMO_OTHER_PASSWORD`, `DEMO_ADVISOR_PASSWORD`, `DEMO_CLIENT_1_PASSWORD`, `DEMO_CLIENT_2_PASSWORD`, `DEMO_ADMIN_PASSWORD` | Développement uniquement |

Les URL internes PostgreSQL, Eureka et Keycloak sont définies dans Compose. Les URL publiques Angular sont générées à partir de `DOMAIN`. Utiliser des secrets aléatoires compatibles avec la syntaxe shell `.env` (par exemple hexadécimaux pour les mots de passe), sans espaces ni substitutions de commande.
