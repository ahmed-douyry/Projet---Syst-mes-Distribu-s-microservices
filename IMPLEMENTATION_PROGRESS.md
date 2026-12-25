# eBank — état d'implémentation

Mise à jour : 25 décembre 2026. Ce fichier distingue le code présent, les contrôles exécutés et les vérifications externes qui nécessitent les secrets ou l'environnement Azure.

## Grand lot A — backend et sécurité

- [x] Profil client lié exclusivement au `sub` Keycloak ; champs personnels, mise à jour, soumission KYC, décision conseiller et historique KYC.
- [x] Éligibilité profil/KYC vérifiée à la demande d'ouverture puis à l'approbation.
- [x] Demandes courant/épargne, états, annulation, refus motivé, historique persistant, idempotence et création du compte à solde zéro après approbation.
- [x] RIB/IBAN marocains fictifs, checksum vérifié, unicité en base et PDF marqué comme inutilisable pour les paiements.
- [x] API « mes comptes », détails/RIB protégés par propriété et anciennes créations directes désactivées.
- [x] Limite et plafonds configurables ; verrouillage/idempotence et index PostgreSQL pour les courses concurrentes.
- [x] Historique d'audit, Outbox transactionnelle, envoi asynchrone avec retries, jeton interservice et déduplication des notifications sur l'UUID d'événement.
- [x] Statut KYC remis à `NOT_STARTED` après changement de données d'identité déterminantes ; pas de rapprochement automatique par email.
- [x] Permissions CLIENT/CONSEILLER/ADMIN et endpoints OpenAPI présents. Les endpoints sensibles dérivent le propriétaire du JWT.
- [x] Corrigé le transfert du JWT Feign dans les profils `development` et `prod` après le 401 découvert par Playwright.
- [x] Corrigé la transition admin d'un ancien compte sans statut : audit `UNKNOWN` au lieu d'une `NullPointerException`.
- [x] Retiré le runner local qui injectait quinze comptes bancaires aléatoires à chaque démarrage. Les comptes de démo viennent maintenant du workflow réel d'ouverture.

## Grand lot B — Angular et expérience utilisateur

- [x] Parcours client relié aux API : profil, KYC, demandes/timeline, comptes, solde, RIB/IBAN, PDF et notifications. L’ouverture de compte utilise maintenant un stepper de six étapes avec contrôle profil/KYC et acceptation du récapitulatif.
- [x] Espace conseiller pour examiner/valider/refuser KYC et comptes, consulter le client autorisé, voir les historiques et visualiser un graphique dynamique des files et décisions API.
- [x] Espace ADMIN pour comptes, statuts, paramètres, audit et événements en échec.
- [x] Light Mode initial indépendant du système ; Dark Mode manuel persistant, navigation par rôle, états d'erreur/chargement et pages Keycloak harmonisées.
- [x] Scénario Playwright multi-rôles idempotent mis à jour pour parcourir le stepper : 1 test E2E passé contre le build local actuel et les API déjà actives. Un proxy temporaire de test a servi le build et relayé les appels ; la redirection Keycloak ajoutée pour le port de test a été restaurée automatiquement.
- [ ] Avertissements de budget CSS encore présents (adviser 4,22 kB ; Telegram 7,13 ; comptes 7,73 ; crédit 6,20 ; assistant 4,81 ; navbar 6,53, budget 4 kB). Ils ne sont pas masqués par une hausse artificielle du budget.

## Grand lot C — qualité, Compose et CD

- [x] Migrations Flyway PostgreSQL des profils/KYC, demandes, audits, règles et outbox.
- [x] Tests Testcontainers PostgreSQL pour concurrence/limite, migrations et idempotence des notifications.
- [x] Compose de développement évalué avec `docker compose config --quiet`; services frontend et passerelle répondent 200 après démarrage.
- [x] Workflows `ci.yml`, `publish.yml` et `deploy.yml` analysés comme YAML valide. Le CD utilise le SHA complet après CI et publication réussies sur `main`, un environnement `production`, un verrou de concurrence et le script de santé/rollback.
- [x] Scripts shell et Python vérifiés ; audit npm de production : aucune vulnérabilité (`npm audit --omit=dev --audit-level=critical`).
- [x] Documentation de démarrage, événements, secrets, workflow et limites locales/production mise à jour.
- [ ] Pas de déploiement Azure exécuté (consigne explicite). Les secrets SSH et l'approbation GitHub Environment `production` restent à configurer dans GitHub ; ce contrôle ne peut pas être vérifié dans le dépôt local.

## Validation exécutée

| Vérification | Résultat observé |
| --- | --- |
| `customer-service` Maven | 13 tests, 0 échec/erreur ; inclut PostgreSQL Testcontainers |
| `ebank-service` Maven | 22 tests, 0 échec/erreur ; inclut 2 tests PostgreSQL de concurrence et les tests de propriété, PDF, double décision et statut hérité |
| `ebank-boot` Maven | 46 tests, 0 échec/erreur ; inclut test PostgreSQL des notifications Outbox |
| `gateway-service` Maven | 1 test, 0 échec/erreur |
| `discovery-service` Maven | 1 test, 0 échec/erreur |
| Angular | 31 tests répartis sur 15 fichiers, tous passés (dont stepper KYC et graphique conseiller) |
| Angular production | Build réussi ; bundle initial 429,59 kB ; cinq avertissements CSS listés ci-dessus ; aucun avertissement sur le conseiller |
| Playwright E2E | 1 scénario passé après l’ajout du stepper : rôles CLIENT/CONSEILLER/ADMIN, compte, notification, détail, PDF, refus, annulation, isolation CLIENT_2 et actions ADMIN. Build local servi sur un port de test avec proxy vers les API déjà actives. |
| Compose / workflows / scripts | Configuration Compose validée précédemment ; trois workflows YAML lisibles ; `bash -n` et compilation Python réussis. Le daemon Docker ne répond pas actuellement à la socket locale, donc Compose n’a pas pu être reconstruit dans ce passage. |

Le daemon Docker est indisponible dans l’environnement actuel (`/home/douyry/.docker/desktop/docker.sock` absent) ; l’E2E a donc utilisé les conteneurs API encore actifs et un serveur temporaire du build local, fermé après le test. Le profil H2 local de `ebank-service` est en mémoire et se réinitialise au redémarrage ; les tests de concurrence ci-dessus utilisent PostgreSQL, pas H2. Les conversations de `ebank-boot` restent dans `chat_dev`. Aucun push GitHub, pipeline distant, déploiement Azure ou création de ressource payante n'a été effectué.

## Configuration externe restante

- Créer/protéger l'environnement GitHub `production` avec approbateur obligatoire.
- Configurer `SERVER_HOST`, `SERVER_USER`, `SERVER_HOST_KEY`, `SERVER_SSH_KEY` et l'accès serveur GHCR `read:packages`.
- Définir `INTERNAL_EVENTS_TOKEN` identique pour les trois services concernés, unique à la production.
- Préparer `.env` de production avec les URL, bases, mots de passe et intégrations nécessaires ; effectuer ensuite les validations Azure autorisées.
