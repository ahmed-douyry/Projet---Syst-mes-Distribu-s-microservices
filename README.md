# eBank — interface bancaire et assistant IA

Application à microservices Spring avec frontend Angular. La refonte visuelle couvre le dashboard des comptes, l’assistant, les parcours de crédit client et conseiller, les notifications, la liaison Telegram et les écrans d’authentification Keycloak.

Les parcours de profil/KYC, ouverture de compte, revue conseiller, supervision ADMIN, RIB PDF et notifications persistantes sont reliés aux services métier. Les événements des comptes et du KYC utilisent leur outbox HTTP existante. Les demandes de crédit déposées depuis Angular ou Telegram et les décisions du conseiller sont enregistrées dans une outbox dédiée, puis publiées vers Apache Kafka avec la référence de la demande comme clé. Le consommateur crée les notifications de décision sans doublon.

## Aperçu de la refonte

Captures Chromium avec réponses API de contrôle. Elles montrent l’interface et ne constituent pas une preuve d’intégration métier.

| Dashboard | Crédit client |
| --- | --- |
| ![Dashboard refondu](docs/screenshots/redesign-dashboard-desktop.png) | ![Parcours de crédit client](docs/screenshots/redesign-credit-desktop.png) |

| Conseiller | Authentification |
| --- | --- |
| ![Tableau de bord conseiller](docs/screenshots/redesign-advisor-desktop.png) | ![Connexion Keycloak personnalisée](docs/screenshots/redesign-keycloak-login.png) |

L’[assistant](docs/screenshots/redesign-assistant-desktop.png) et le [dashboard mobile](docs/screenshots/redesign-dashboard-mobile.png) sont également disponibles.


## Démonstration et rapport académique

Le rapport présente les besoins, l’architecture, les parcours métier, la sécurité, la validation et le déploiement sur VM Azure.

- [Rapport PDF](docs/rapport/rapport.pdf)
- [Source LaTeX](docs/rapport/rapport.tex)

Les captures locales proviennent de l’interface de démonstration. Les données de démonstration sont conservées. Les identifiants Azure et Keycloak, les coordonnées personnelles identifiables ont été masqués. Elles illustrent les écrans observés et ne remplacent pas les résultats des tests automatisés.

### Parcours locaux

#### Vue d’ensemble client

Synthèse des soldes et des comptes de démonstration.

![Vue d’ensemble client](docs/screenshots/rapport/dashboard-client.webp)

#### Liste des comptes

Recherche, filtre par type, tri et export CSV.

![Liste des comptes](docs/screenshots/rapport/liste-comptes.webp)

#### Détail du compte

Fiche du compte et téléchargement du RIB fictif en PDF.

![Détail du compte](docs/screenshots/rapport/detail-compte.webp)

#### Profil client

Saisie des informations personnelles du profil.

![Profil client](docs/screenshots/rapport/profil.webp)

#### Vérification KYC

Soumission de la pièce et historique des décisions.

![Vérification KYC](docs/screenshots/rapport/kyc.webp)

#### Ouverture de compte

Sélection du type et suivi du parcours de demande.

![Ouverture de compte](docs/screenshots/rapport/ouverture-compte.webp)

#### Historique des ouvertures

Statuts et transitions des demandes de compte.

![Historique des ouvertures](docs/screenshots/rapport/historique-comptes.webp)

#### Assistant client

Consultation des comptes dans la conversation.

![Assistant client](docs/screenshots/rapport/assistant-comptes.webp)

#### Demandes de crédit

Historique, filtres et statuts des demandes.

![Demandes de crédit](docs/screenshots/rapport/demandes-credit.webp)

#### Détail du crédit

Référence, durée et chronologie de la décision.

![Détail du crédit](docs/screenshots/rapport/detail-credit.webp)

#### Telegram associé

État de liaison et conversation intégrée.

![Telegram associé](docs/screenshots/rapport/telegram-associe.webp)

#### Liaison Telegram

Génération d’un code temporaire et affichage du QR code.

![Liaison Telegram](docs/screenshots/rapport/telegram-liaison.webp)

#### Menu des notifications

Accès rapide aux notifications non lues.

![Menu des notifications](docs/screenshots/rapport/notifications-menu.webp)

#### Liste des notifications

Consultation et marquage comme lu.

![Liste des notifications](docs/screenshots/rapport/notifications-liste.webp)

#### Vue administrateur

Synthèse des comptes depuis le contexte administrateur.

![Vue administrateur](docs/screenshots/rapport/dashboard-admin.webp)

#### Assistant conseiller

Consultation des clients selon les droits de la session. Une adresse personnelle a été masquée.

![Assistant conseiller](docs/screenshots/rapport/assistant-clients.webp)

#### Dossiers du conseiller

File des dossiers KYC et demandes d’ouverture.

![Dossiers du conseiller](docs/screenshots/rapport/conseiller-dossiers.webp)

#### Décisions récentes

Consultation des décisions et de leur historique.

![Décisions récentes](docs/screenshots/rapport/conseiller-decisions.webp)

#### Suivi des dossiers

Indicateurs et filtres par période.

![Suivi des dossiers](docs/screenshots/rapport/conseiller-indicateurs.webp)

#### Décisions de crédit

Acceptation ou refus des demandes en attente.

![Décisions de crédit](docs/screenshots/rapport/conseiller-credit.webp)

#### Statuts des comptes

Modification du statut et consultation du journal d’audit.

![Statuts des comptes](docs/screenshots/rapport/admin-statuts.webp)

#### Règles métier

Paramètres de plafonds, taux et nombre maximal de comptes.

![Règles métier](docs/screenshots/rapport/admin-regles.webp)


### Azure et livraison continue

#### Machine virtuelle Azure

VM Ubuntu 24.04, Standard D2as v6, 2 vCPU et 8 Gio affichés dans Sweden Central.

![Machine virtuelle Azure](docs/screenshots/rapport/azure-vm.webp)

#### Console Keycloak

Utilisateurs du realm eBank. Les identités sont masquées.

![Console Keycloak](docs/screenshots/rapport/keycloak-utilisateurs.webp)

#### Publication OCI

Six tâches de publication réussies. Cette capture ne confirme pas le déploiement CD.

![Publication OCI](docs/screenshots/rapport/publication-oci.webp)


### Chaîne de livraison

1. Le workflow CI vérifie les services Maven, Angular, Compose et les scans de sécurité.
2. Après une CI réussie sur un push de `main`, le workflow de publication pousse six images dans GHCR avec le SHA du commit.
3. Le workflow de déploiement vérifie le SHA publié et utilise SSH vers le serveur configuré dans l’environnement GitHub `production`.
4. Sur la VM, `scripts/deploy.sh` récupère les images et démarre Compose. Vérifier le résultat du workflow et `scripts/health-check.sh`.

La capture Azure montre la VM en cours d’exécution. La capture GitHub montre la publication des images. La réussite du workflow CD et la disponibilité des services doivent être contrôlées séparément.

### Contrôle sur la VM

Le relevé SSH fourni montre la connexion à Ubuntu et la commande `docker ps`. Les cinq services Java, le frontend, Keycloak et PostgreSQL sont affichés comme sains. Caddy est actif. Les images applicatives portent le SHA `8a59379d8652c877bb82a93e307772007dee4992`.

Les visuels ci-dessous sont des transcriptions mises en forme du texte fourni. Les adresses et le chemin de clé sont masqués.

![Connexion SSH](docs/rapport/images/terminal-ssh.jpg)

![Conteneurs applicatifs](docs/rapport/images/terminal-docker-1.jpg)

![Suite des conteneurs](docs/rapport/images/terminal-docker-2.jpg)

Le relevé confirme l’état affiché à cet instant. Pour valider la chaîne CD, consulter aussi l’exécution GitHub Actions et tester les parcours depuis le domaine public.

### Compiler le rapport

Installer LuaLaTeX avec Noto Serif, Noto Sans, Noto Sans Mono, Font Awesome 5 et les extensions LaTeX du préambule. Depuis `docs/rapport`, exécuter deux fois `lualatex rapport.tex`. Les images nécessaires sont incluses dans `images/`.


## Architecture

```mermaid
flowchart LR
  Angular[Frontend Angular] --> Gateway[API Gateway]
  Angular --> Keycloak[Keycloak / OIDC]
  Gateway --> Accounts[Service comptes]
  Gateway --> Customers[Customer service · profil et KYC]
  Gateway --> Assistant[Assistant IA et notifications]
  Assistant --> CreditService[Service de crédit · base dédiée]
  CreditService --> CreditOutbox[Outbox des crédits]
  CreditOutbox --> Kafka[Kafka · ebank.credit.events]
  Kafka --> CreditNotifications[Service de notifications de crédit]
  CreditNotifications -->|jeton interne · idempotence| Notification
  Accounts --> CustomerEligibility[Éligibilité KYC via Feign et JWT transmis]
  Accounts --> OutboxA[Outbox comptes]
  Customers --> OutboxC[Outbox KYC]
  OutboxA -->|jeton interne · retries| Notification[Notifications persistantes]
  OutboxC -->|jeton interne · retries| Notification
  Telegram -->|confirmation explicite| Assistant
  Telegram[Bot Telegram existant] --> Assistant
```

| Dossier | Rôle |
| --- | --- |
| `angualr-front/` | Angular 21, Design System, pages et contrat API |
| `design-system/` | Tokens CSS communs au frontend et à Keycloak |
| `keycloak/` | Thème de connexion et realm local de démonstration |
| `ebank-service/`, `customer-service/` | Services comptes et clients existants |
| `ebank-boot/` | Assistant IA et bot Telegram existants |
| `credit-service/` | Demandes de crédit, décisions, base dédiée et outbox Kafka |
| `credit-notification-service/` | Consommateur Kafka indépendant, journal de livraison et reprise |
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
| `POST` | `/EBANK-BOOT/api/credit-applications` | Déposer une demande de crédit |
| `GET` | `/EBANK-BOOT/api/credit-applications/mine` | Historique du client connecté |
| `GET` | `/EBANK-BOOT/api/credit-applications?from=&to=` | Tableau conseiller filtré par période |
| `POST` | `/EBANK-BOOT/api/credit-applications/{reference}/decision` | Décision et motif du conseiller |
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

## Événements Kafka des crédits

`compose.dev.yaml` et `compose.yaml` fournissent un broker Kafka interne. Le nouveau `credit-service` possède sa propre base et publie sur `ebank.credit.events` avec trois partitions. Chaque message utilise la référence `CR-…` comme clé et contient un UUID, la référence, le `sub` Keycloak, le type `CREATED` ou `DECIDED`, le statut et le canal. Aucun jeton, email, montant ou document d’identité n’est publié. L’API Gateway continue à exposer les routes Angular historiques via `ebank-boot`, qui transmet les opérations au service de crédit avec un jeton interne. Le bot Telegram utilise ce même service après confirmation.

Le dépôt Angular et le dépôt Telegram confirmé passent par `credit-service`. L’écriture de la demande et celle de l’événement dans `credit_kafka_outbox` sont dans la même transaction. Le dispatcher publie après commit, avec retry exponentiel ; un événement impossible à envoyer reste dans l’outbox après douze tentatives pour diagnostic. Le service indépendant `credit-notification-service` consomme les décisions, conserve leur UUID et leur notification dans sa base, puis transmet la notification à l’API interne existante. Celle-ci la rend visible dans Angular. La transaction et l’UUID stable empêchent les doublons après rejeu et permettent de reprendre après une indisponibilité temporaire. Les anciennes demandes restent lisibles et traitables depuis la base historique de `ebank-boot` ; les nouveaux dépôts utilisent la base dédiée.

En production, définir `CREDIT_DB_PASSWORD` et `CREDIT_NOTIFICATION_DB_PASSWORD` dans `.env`. Le déploiement crée les bases `credit` et `credit_notification` sur le serveur PostgreSQL existant, même si son volume est déjà initialisé. Aucune nouvelle instance PostgreSQL n’est nécessaire.

Pour la démonstration locale : lancer `scripts/start-dev.sh`, déposer une demande dans Angular, puis une autre via Telegram avec `/credit MONTANT MOIS` et `/confirmer_credit`. Traiter la seconde dans l’espace conseiller et vérifier le statut, les indicateurs et la notification côté client. Les données sont fictives. L’extension « suivi des demandes via Telegram » est disponible avec la commande de suivi des demandes.

Pour tester la reprise : arrêter `credit-notification-service`, traiter une demande, puis redémarrer ce service. La notification doit ensuite apparaître une seule fois. Son groupe Kafka est `ebank-credit-notification-service` ; les événements invalides sont ignorés sans afficher leur contenu et les erreurs temporaires sont retentées avec backoff.

## Vérification

```sh
docker compose --env-file .env.example config --quiet
bash -n scripts/deploy.sh
cd angualr-front
npm run build
npm test -- --watch=false
```

Le parcours E2E Playwright utilise un environnement local complet et les quatre mots de passe de démonstration fournis par variables. Après `scripts/start-dev.sh`, charger les mêmes variables dans le shell puis, depuis `angualr-front/`, lancer `npm run test:e2e`. Le test attend que le service de comptes soit prêt et couvre profil/KYC, validation conseiller, compte, notification, RIB PDF, refus, annulation, isolation CLIENT_2 et actions ADMIN. Il ne contient aucun identifiant de production.

Voir [le guide frontend](angualr-front/README.md) et [les décisions de design](angualr-front/DESIGN.md).

## Déploiement DevOps

L'architecture Docker, les scripts Ubuntu, les workflows et les procédures sont décrits dans [docs/devops/ARCHITECTURE.md](docs/devops/ARCHITECTURE.md), [docs/devops/DOCKER.md](docs/devops/DOCKER.md) et [docs/devops/DEPLOYMENT.md](docs/devops/DEPLOYMENT.md). Démarrer l'environnement Docker local avec `docker compose -f compose.dev.yaml up -d --build`. Pour la production, renseigner `.env` et exécuter `scripts/deploy.sh` après publication des images GHCR. La procédure de sauvegarde et restauration est dans [docs/devops/BACKUP_RESTORE.md](docs/devops/BACKUP_RESTORE.md).
