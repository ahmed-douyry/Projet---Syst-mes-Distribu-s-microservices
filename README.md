# eBank — interface bancaire et assistant IA

Application à microservices Spring avec frontend Angular. La refonte visuelle couvre le dashboard des comptes, l’assistant, les parcours de crédit client et conseiller, les notifications, la liaison Telegram et les écrans d’authentification Keycloak.

Le document de référence est `Projet E-Bank - Suite.pdf`. Les parcours de crédit, Telegram et notifications sont préparés côté frontend ; leurs API, événements Kafka et contrôles de rôle côté serveur restent à réaliser pour achever le cahier des charges.

## Aperçu de la refonte

Captures Chromium avec réponses API de contrôle. Elles montrent l’interface et ne constituent pas une preuve d’intégration métier.

| Dashboard | Crédit client |
| --- | --- |
| ![Dashboard refondu](docs/screenshots/redesign-dashboard-desktop.png) | ![Parcours de crédit client](docs/screenshots/redesign-credit-desktop.png) |

| Conseiller | Authentification |
| --- | --- |
| ![Tableau de bord conseiller](docs/screenshots/redesign-advisor-desktop.png) | ![Connexion Keycloak personnalisée](docs/screenshots/redesign-keycloak-login.png) |

L’[assistant](docs/screenshots/redesign-assistant-desktop.png) et le [dashboard mobile](docs/screenshots/redesign-dashboard-mobile.png) sont également disponibles.

## Architecture

```mermaid
flowchart LR
  Angular[Frontend Angular] --> Gateway[API Gateway]
  Angular --> Keycloak[Keycloak / OIDC]
  Gateway --> Accounts[Service comptes]
  Gateway --> Assistant[Assistant IA]
  Gateway -. API à développer .-> Credit[Service crédit]
  Gateway -. API à développer .-> Notification[Service notification]
  Credit -. événements à développer .-> Kafka[Kafka]
  Kafka -. consommation à développer .-> Notification
  Telegram[Bot Telegram existant] -. liaison et crédit à développer .-> Credit
```

| Dossier | Rôle |
| --- | --- |
| `angualr-front/` | Angular 21, Design System, pages et contrat API |
| `design-system/` | Tokens CSS communs au frontend et à Keycloak |
| `keycloak/` | Thème de connexion et realm local de démonstration |
| `ebank-service/`, `customer-service/` | Services comptes et clients existants |
| `ebank-boot/` | Assistant IA et bot Telegram existants |
| `gateway-service/`, `discovery-service/` | Passerelle et découverte existantes |

## Lancer l’interface

```sh
cd angualr-front
npm ci
npm start
```

Ouvrir `http://localhost:4200`. Le build de développement laisse l’authentification désactivée pour inspecter les pages pendant l’implémentation des services. Le build de production active OIDC et attend Keycloak sur `http://localhost:8181`, realm `ebank`, et la passerelle sur `http://localhost:9999`. Adapter les fichiers `src/environments/` à l’environnement de déploiement.

Pour lancer le realm Keycloak local :

```sh
export KC_ADMIN_PASSWORD='mot-de-passe-local-à-choisir'
export DEMO_CLIENT_PASSWORD='mot-de-passe-client-local'
export DEMO_OTHER_PASSWORD='mot-de-passe-autre-client-local'
export DEMO_ADVISOR_PASSWORD='mot-de-passe-conseiller-local'
export DEMO_CLIENT_1_PASSWORD='mot-de-passe-local-client-1'
export DEMO_CLIENT_2_PASSWORD='mot-de-passe-local-client-2'
export DEMO_ADMIN_PASSWORD='mot-de-passe-admin-local'
docker compose -f keycloak/compose.yml up -d
```

Le realm importe trois comptes de démonstration (`client.demo`, `client.autre`, `conseiller.demo`) dont les mots de passe sont injectés via les variables `DEMO_*`. L’inscription locale attribue le rôle `CLIENT` par défaut. Ce fichier est destiné au développement local ; remplacer les identifiants, les origines autorisées et la configuration de stockage avant tout déploiement.

Le realm local inclut aussi `CLIENT_1`, `CLIENT_2`, `CONSEILLER` et `ADMIN` pour les essais multi-rôles. Leurs mots de passe sont fournis par `DEMO_CLIENT_1_PASSWORD`, `DEMO_CLIENT_2_PASSWORD`, `DEMO_ADVISOR_PASSWORD` et `DEMO_ADMIN_PASSWORD`. Ces comptes et secrets sont réservés au Keycloak local ; `scripts/prepare-realm.py` les exclut de l’import de production.

## Contrat des nouvelles API

Les pages Angular attendent les routes suivantes via la passerelle :

| Méthode | Route | Usage |
| --- | --- | --- |
| `POST` | `/CREDIT-SERVICE/api/credit-applications` | Déposer une demande de crédit |
| `GET` | `/CREDIT-SERVICE/api/credit-applications/mine` | Historique du client connecté |
| `GET` | `/CREDIT-SERVICE/api/credit-applications?from=&to=` | Tableau conseiller filtré par période |
| `POST` | `/CREDIT-SERVICE/api/credit-applications/{reference}/decision` | Décision et motif du conseiller |
| `GET` | `/CREDIT-SERVICE/api/telegram-link` | Statut de liaison du client |
| `GET` | `/EBANK-BOOT/api/telegram/link` | Statut de liaison du compte Telegram |
| `POST` | `/EBANK-BOOT/api/telegram/link-code` | Génération d’un code temporaire, JWT client requis |
| `GET` | `/NOTIFICATION-SERVICE/api/notifications/mine` | Notifications du client |

Les requêtes protégées portent un jeton Bearer en production. Le serveur doit vérifier le jeton, dériver l’identité client de celui-ci, restreindre les décisions au rôle `CONSEILLER` et interdire l’accès aux données des autres clients. Les interfaces ne remplacent pas ces contrôles serveur. Pour Telegram, le client génère un code depuis `/telegram`, puis envoie `/link CODE` à `@EbankAIAgent2026Bot` ou scanne le QR code. Les codes expirent après dix minutes et ne servent qu’une fois.

## Vérification

```sh
cd angualr-front
npm run build
npm test -- --watch=false
```

Dernière exécution : build réussi, **19 tests réussis**. Les contrôles visuels ont couvert Chromium à 1440 et 390 px, les parcours comptes, crédit, conseiller, assistant, et la connexion/inscription/récupération Keycloak. Le dashboard mobile a aussi été inspecté dans Firefox. La connexion et la déconnexion OIDC ont fonctionné avec le build de production et le realm local. Edge, Safari et l’intégration de bout en bout avec les nouveaux services restent à valider.

Voir [le guide frontend](angualr-front/README.md) et [les décisions de design](angualr-front/DESIGN.md).

## Déploiement DevOps

L'architecture Docker, les scripts Ubuntu, les workflows et les procédures sont décrits dans [docs/devops/ARCHITECTURE.md](docs/devops/ARCHITECTURE.md), [docs/devops/DOCKER.md](docs/devops/DOCKER.md) et [docs/devops/DEPLOYMENT.md](docs/devops/DEPLOYMENT.md). Démarrer l'environnement Docker local avec `docker compose -f compose.dev.yaml up -d --build`. Pour la production, renseigner `.env` et exécuter `scripts/deploy.sh` après publication des images GHCR. La procédure de sauvegarde et restauration est dans [docs/devops/BACKUP_RESTORE.md](docs/devops/BACKUP_RESTORE.md).
