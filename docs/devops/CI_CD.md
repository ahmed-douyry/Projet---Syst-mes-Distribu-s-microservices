# CI/CD

`ci.yml` exécute les tests Maven des cinq modules, les tests/TypeScript/build Angular, valide Compose et cherche les vulnérabilités critiques et secrets avec Trivy. Les images sont construites et scannées sur `main` ou manuellement. Il n'y a pas de tâche lint Angular, car le projet ne définit pas de script lint ; TypeScript est vérifié directement.

Après succès de la CI sur un push `main`, `publish.yml` publie six images GHCR sous `sha-<SHA complet>`. `deploy.yml` est manuel et déploie le tag saisi après validation de l'environnement GitHub `production`. Le rollback rappelle `scripts/deploy.sh --rollback`.

L'analyse des dépendances npm utilise `npm audit --omit=dev --audit-level=critical`. Trivy couvre le dépôt et les images. Les caches Maven, npm et BuildKit réduisent le temps des exécutions répétées. Les jobs Docker coûteux ne s'exécutent pas sur `develop` ou les PR. Aucune exécution de workflow n'est déclenchée par l'écriture de ces fichiers.
