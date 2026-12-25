# eBank — interface bancaire et assistant IA

Application à microservices Spring avec frontend Angular. La refonte visuelle couvre le dashboard des comptes, l’assistant, les parcours de crédit client et conseiller, les notifications, la liaison Telegram et les écrans d’authentification Keycloak.

Les parcours de profil/KYC, ouverture de compte, revue conseiller, supervision ADMIN, RIB PDF et notifications persistantes sont reliés aux services métier. Les événements sont persistés dans un Transactional Outbox puis livrés avec retry à `ebank-boot` par un endpoint interne protégé par jeton partagé. Compose ne contient pas de broker Kafka ; aucun broker n’est requis pour cette livraison HTTP.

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
  Gateway --> Customers[Customer service · profil et KYC]
  Gateway --> Assistant[Assistant IA et notifications]
  Accounts --> CustomerEligibility[Éligibilité KYC via Feign et JWT transmis]
  Accounts --> OutboxA[Outbox comptes]
  Customers --> OutboxC[Outbox KYC]
  OutboxA -->|jeton interne · retries| Notification[Notifications persistantes]
  OutboxC -->|jeton interne · retries| Notification
  Telegram[Bot Telegram existant] --> Assistant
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

Le realm local inclut aussi `CLIENT_1`, `CLIENT_2`, `CONSEILLER` et `ADMIN` pour les essais multi-rôles. Leurs mots de passe sont fournis par `DEMO_CLIENT_1_PASSWORD`, `DEMO_CLIENT_2_PASSWORD`, `DEMO_ADVISOR_PASSWORD` et `DEMO_ADMIN_PASSWORD`. `scripts/start-dev.sh` génère un import Keycloak local ignoré par Git avec les mots de passe injectés, puis lance Compose. Ces comptes et secrets restent locaux ; `scripts/prepare-realm.py` les exclut de l’import de production.

Pour démarrer tous les microservices avec ces comptes, compléter les variables locales dans `.env`, puis exécuter `scripts/start-dev.sh`. Groq, Telegram et Discord sont optionnels en développement ; les laisser vides désactive leurs appels externes. Les secrets de démo ne doivent jamais être réutilisés sur Azure.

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
| `GET` | `/EBANK-BOOT/api/notifications/mine` | Notifications du client |
| `GET`, `PUT` | `/CUSTOMER-SERVICE/profile/me`, `/profile/me/kyc` | Profil authentifié, soumission KYC |
| `GET` | `/CUSTOMER-SERVICE/profile/me/kyc/history` | Historique KYC du client |
| `GET`, `POST` | `/CUSTOMER-SERVICE/kyc/pending`, `/customers/{id}/kyc/decision` | Revue conseiller |
| `POST`, `GET` | `/EBANK-SERVICE/account-requests`, `/account-requests/mine` | Demandes du client |
| `GET`, `POST` | `/EBANK-SERVICE/account-requests/pending`, `/account-requests/{id}/decision` | Revue conseiller |
| `GET` | `/EBANK-SERVICE/bankAccounts/mine`, `/bankAccounts/mine/{id}/rib.pdf` | Comptes et RIB fictif du client |
| `GET`, `PUT`, `PATCH` | `/EBANK-SERVICE/bankAccounts/admin/rules`, `/bankAccounts/{id}/status` | Règles et statuts ADMIN |
| `GET` | `/EBANK-SERVICE/bankAccounts/admin/audit` | Audit des changements de statut ADMIN |

Les requêtes protégées portent un jeton Bearer. L’identité client est dérivée du JWT et les contrôles de rôle/propriété sont appliqués côté service. La création effective du compte suit une approbation conseiller et démarre à zéro. RIB, IBAN et numéros `DEMO-*` sont fictifs et ne peuvent servir à des paiements. Les migrations et l’outbox sont dans Flyway ; l’envoi d’événements est au moins une fois et la notification déduplique sur l’UUID stable d’événement.

## Vérification

```sh
docker compose --env-file .env.example config --quiet
bash -n scripts/deploy.sh
cd angualr-front
npm run build
npm test -- --watch=false
```

Le parcours E2E Playwright utilise un environnement local complet et les quatre mots de passe de démonstration fournis par variables. Après `scripts/start-dev.sh`, charger les mêmes variables dans le shell puis, depuis `angualr-front/`, lancer `npm run test:e2e`. Le test attend que le service de comptes soit prêt et couvre profil/KYC, validation conseiller, compte, notification, RIB PDF, refus, annulation, isolation CLIENT_2 et actions ADMIN. Il ne contient aucun identifiant de production.

Dernière validation locale : 31 tests Angular passent, le build de production réussit et le scénario E2E mis à jour passe avec les identités locales. Le build du frontend a été servi localement et testé contre les API déjà actives, car le daemon Docker ne répondait plus pour reconstruire Compose. Les résultats détaillés et cinq avertissements CSS restants figurent dans `IMPLEMENTATION_PROGRESS.md`.

Voir [le guide frontend](angualr-front/README.md) et [les décisions de design](angualr-front/DESIGN.md).

## Déploiement DevOps

L'architecture Docker, les scripts Ubuntu, les workflows et les procédures sont décrits dans [docs/devops/ARCHITECTURE.md](docs/devops/ARCHITECTURE.md), [docs/devops/DOCKER.md](docs/devops/DOCKER.md) et [docs/devops/DEPLOYMENT.md](docs/devops/DEPLOYMENT.md). Démarrer l'environnement Docker local avec `docker compose -f compose.dev.yaml up -d --build`. Pour la production, renseigner `.env` et exécuter `scripts/deploy.sh` après publication des images GHCR. La procédure de sauvegarde et restauration est dans [docs/devops/BACKUP_RESTORE.md](docs/devops/BACKUP_RESTORE.md).
