# Architecture et audit

Dépôt GitHub applicatif : `ahmed-douyry/Projet---Syst-mes-Distribu-s-microservices`. Les autres dépôts GitHub trouvés avec « microservices » dans leur nom (`tp2-microservices-spring-cloud`, `orderflow-cqrs-sdia`) sont des projets distincts. L'application est ici dans un seul dépôt avec plusieurs modules indépendants ; le POM racine n'est pas un agrégateur Maven.

| Composant | Version / rôle | Flux |
| --- | --- | --- |
| `angualr-front` | Angular 21, npm 10 | Navigateur → Gateway et Keycloak |
| `gateway-service` | Spring Boot 4.1.1, Cloud 2025.1.3 | Discovery locator → services métier |
| `discovery-service` | Eureka | Résolution des services |
| `customer-service` | Spring Boot 4.1.1, JPA, MCP intégré | PostgreSQL `customer` |
| `ebank-service` | Spring Boot 4.1.1, JPA, Feign, MCP intégré | PostgreSQL `account`, Feign → customer |
| `ebank-boot` | Spring AI 2.0.1, JDBC, Telegram/Discord | PostgreSQL `chat`, Groq, Keycloak, MCP optionnel |
| Keycloak | 26.8.1 | OIDC et PostgreSQL `keycloak` |
| Caddy | 2.10.2 | TLS et routes publiques |

Le bot Telegram utilise le long polling ; aucun webhook Telegram n'existe dans ce dépôt. Aucun conteneur MCP autonome n'est nécessaire. Les endpoints MCP des deux services métier restent privés. Le client MCP est désactivé par défaut, conformément à la configuration existante, et ne doit être activé qu'après validation de l'authentification interne et des outils exposés.

Les profils originaux utilisent H2, avec un schéma JDBC local pour `ebank-boot`. Le profil `prod` bascule sur PostgreSQL et Flyway. Aucun transfert automatique des données H2 existantes n'est inclus : exporter et valider les données avant la première migration de données réelles.

Les `CommandLineRunner` qui injectent des clients et comptes de démonstration sont désactivés sous le profil `prod`. En production, les services métier exigent un JWT ; `ebank-service` transmet le jeton au service client via Feign pour conserver les appels internes existants.
