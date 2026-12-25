# Frontend eBank

Frontend Angular 21 du dashboard, de l’assistant bancaire et des parcours de crédit du projet E-Bank. Le Design System est partagé avec le thème Keycloak via `../design-system/tokens.css`.

## Pages

| Route | Fonction |
| --- | --- |
| `/accounts` | Dashboard, consultation, recherche, filtres, tri, pagination et export CSV |
| `/bot` | Assistant bancaire avec réponse SSE et Markdown |
| `/credit` | Dépôt et suivi des demandes du client |
| `/telegram` | Liaison du compte Telegram |
| `/notifications` | Décisions reçues par le client |
| `/advisor` | Indicateurs, filtres, pagination et décisions motivées |

Les pages d’erreur 403 et 404 sont personnalisées. Les rôles `CLIENT` et `CONSEILLER` guident la navigation et les routes ; le backend reste responsable de l’autorisation effective.

## Démarrer et valider

```sh
npm ci
npm start
npm run build
npm test -- --watch=false
```

La passerelle est configurée sur `http://localhost:9999`. Les routes de crédit et de notification attendent des services non présents dans ce dépôt. Le frontend affiche alors des états d’erreur avec action de reprise.

Le build de développement désactive Keycloak pour prévisualiser les interfaces. Le build de production active l’authentification OIDC, PKCE S256 et le renouvellement du jeton. Les valeurs se trouvent dans `src/environments/`. Pour tester un build de production, lancer le realm local décrit dans le [README racine](../README.md#lancer-linterface).

Voir [DESIGN.md](DESIGN.md) pour les inspirations, tokens, composants, comportements et limites de validation.
