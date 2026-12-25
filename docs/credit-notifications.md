# Crédit et notifications

## Configuration locale

Le module de crédit utilise les limites de `ebank-boot/src/main/resources/application.properties` :
5 000 à 500 000 MAD et 12 à 84 mois. Le taux nominal annuel et la devise sont
fournis au démarrage par `EBANK_CREDIT_ANNUAL_RATE` et `EBANK_CREDIT_CURRENCY`.
Pour la démonstration locale, leurs valeurs sont `4.5` et `MAD`. Si le taux
manque, l'API de simulation signale son indisponibilité. Aucune demande de
crédit n'est acceptée automatiquement.

Le schéma H2 est créé ou complété par `ebank-boot/src/main/resources/schema.sql`.
Les nouvelles tables sont `credit_application`, `bank_notification` et
`telegram_alert_preference`. Une contrainte d'unicité sur `telegram_update_id`
évite de créer deux demandes à partir d'une même mise à jour Telegram.

## API

Toutes les routes ci-dessous sont servies par `EBANK-BOOT` derrière la Gateway.
Le sujet et les rôles proviennent du JWT Keycloak validé par Spring Security.

| Méthode | Route | Usage |
| --- | --- | --- |
| GET | `/api/credit/config` | Limites et taux configurés |
| POST | `/api/credit/simulate` | Simulation et amortissement |
| POST | `/api/credit/simulation.pdf` | Export PDF indicatif |
| POST | `/api/credit-applications` | Dépôt par un client |
| GET | `/api/credit-applications/mine` | Historique du client |
| GET | `/api/credit-applications/mine/{reference}` | Détail appartenant au client |
| GET | `/api/credit-applications` | Dossiers du conseiller |
| POST | `/api/credit-applications/{reference}/decision` | Décision du conseiller |
| GET | `/api/notifications/mine` | Notifications du client |
| GET | `/api/notifications/unread-count` | Compteur exact |
| GET | `/api/notifications/events` | Événements SSE privés |
| PATCH | `/api/notifications/{id}/read` | Lecture individuelle |
| POST | `/api/notifications/read-all` | Lecture collective |
| GET/PUT | `/api/telegram/alerts` | Consentement aux alertes Telegram |

Les commandes Telegram `/credit`, `/confirmer_credit`, `/mes_demandes`,
`/notifications` et `/alertes on|off` utilisent la liaison numérique vérifiée.
Les demandes en langage simple « Mes demandes » et « Mes notifications »
passent par le même service métier dans la conversation web et Telegram.
Le dépôt sur Telegram exige une confirmation explicite dans les dix minutes.
L'alerte de décision est désactivée par défaut, ne contient pas de données
bancaires sensibles et son consentement est effacé à la dissociation.

## Vérification locale

Exécuter `./mvnw test` et `./mvnw -DskipTests package` dans `ebank-boot`, puis
`npm test -- --watch=false` et `npm run build` dans `angualr-front`.
Le test HTTP du backend isole les connecteurs Telegram, Discord et MCP et
vérifie les rôles, le dépôt, la décision, la notification et l'isolation des
clients. Un parcours visuel avec les comptes Keycloak reste nécessaire pour
valider l'ergonomie en navigateur et la livraison Telegram réelle.
