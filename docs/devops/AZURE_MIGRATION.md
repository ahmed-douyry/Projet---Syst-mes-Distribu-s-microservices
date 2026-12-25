# Préparation Azure

Aucune ressource Azure n'est provisionnée. Les images OCI et les variables externes peuvent être transférées de GHCR à Azure Container Registry. Une première cible raisonnable est Azure Container Apps (services Java, Gateway, frontend, Keycloak si conservé), Azure Database for PostgreSQL, Key Vault et Azure Monitor/Application Insights. Stocker les secrets dans Key Vault et remplacer les volumes locaux par stockage managé. Le DNS/TLS public peut passer par Container Apps ou Azure Front Door si plusieurs régions ou une politique WAF le justifient.

Container Apps réduit l'administration pour quelques services HTTP et workers. AKS devient pertinent si les besoins imposent des contrôleurs Kubernetes spécifiques, une topologie réseau ou un volume et des politiques complexes. La découverte Eureka pourra être remplacée ultérieurement par la découverte native de Container Apps, mais cela demande un test de routage. Prévoir d'abord les migrations de données H2 historiques, la base Keycloak et les sessions/event streams.

Le dossier `infra/azure/` recevra ultérieurement Bicep ou Terraform, après définition du tenant, abonnement, régions, coûts et exigences réseau.

Références de conception : [choix de plateforme microservices](https://learn.microsoft.com/en-us/azure/architecture/microservices/design/compute-options), [sécurité de Container Apps](https://learn.microsoft.com/en-us/azure/container-apps/security) et [secrets Key Vault dans Container Apps](https://learn.microsoft.com/azure/container-apps/manage-secrets).
