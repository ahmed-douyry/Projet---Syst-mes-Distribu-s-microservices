# Refonte visuelle eBank

## Direction artistique

L’interface utilise un bleu encre pour la navigation et les surfaces de confiance, un vert jade pour les actions et un fond minéral clair pour séparer les niveaux d’information. Manrope sert aux titres et au texte ; IBM Plex Mono distingue les références et les chiffres techniques. La forme du symbole `e.` traverse l’application et Keycloak.

Le [catalogue de 100 templates HTML](https://github.com/mmrahmanbappi/100-free-html-templates) a été parcouru par familles. Les modèles retenus pour l’application bancaire sont :

| Template | Idée retenue | Adaptation eBank |
| --- | --- | --- |
| Lookout, Analytics Dashboard | Sidebar sombre et lecture rapide des KPI | Dashboard comptes et conseiller |
| Orbit Admin, SaaS Admin Panel | Contraste clair/sombre, tables filtrables | Navigation, filtres et tableaux |
| Tallybook, Finance Dashboard | Hiérarchie des montants et contexte financier | Solde vedette, références et statuts |
| Mira, AI Chatbot | Espace de conversation aéré | Assistant bancaire |
| Relay, SaaS Product | Surfaces sobres et accent vert | Formulaires et pages Keycloak |

Il s’agit d’une composition originale en composants Angular et CSS, sans copie d’un template HTML dans le projet.

## Design System

`../design-system/tokens.css` est la source des couleurs, typographies, rayons, ombres et surfaces des modes clair et sombre. `src/design-system.css` contient les primitives communes : boutons, champs, cartes, badges, états vides, skeletons, dialogues et tableaux. `src/styles.css` porte le cadre global. Le script `../scripts/sync-keycloak-theme.mjs` copie les tokens et les polices nécessaires vers le thème Keycloak.

La barre latérale est rétractable et conserve son état local. Le menu mobile devient un panneau accessible avec bouton de fermeture. Les tables larges défilent dans leur propre zone ; les pages restent à la largeur de l’écran.

## Parcours et données

- `/accounts` conserve la lecture des comptes, les agrégats calculés sur la réponse API, la recherche, les filtres, le tri, la pagination et l’export CSV avec protection des cellules contre l’interprétation de formules.
- `/bot` conserve les réponses SSE, le rendu Markdown assaini, les erreurs et l’historique de conversation de la session.
- `/credit` valide montant et durée, montre un récapitulatif avant le dépôt et affiche l’historique avec statut et motif.
- `/advisor` agrège les statuts et calcule le délai moyen depuis `createdAt` et `decidedAt`. Le filtre de dates est transmis à l’API ; la recherche, le statut et la pagination portent sur la réponse reçue. La décision exige un motif.
- `/telegram` prépare la liaison par code temporaire et affiche le statut. `/notifications` expose les décisions reçues.

Les nouveaux parcours attendent le contrat API décrit dans le README racine. Les données de capture ont été interceptées dans Chromium ; aucune donnée factice n’est embarquée dans le frontend.

## Authentification

Le thème `../keycloak/themes/ebank/login` hérite de `keycloak.v2`, conserve les formulaires et actions natifs, puis adapte leurs styles et messages. Il couvre visuellement les écrans de connexion, inscription, mot de passe oublié et réinitialisation, vérification e-mail, OTP, informations et erreurs lorsque ces flux sont activés dans le realm. Le realm local active l’inscription et la réinitialisation ; la vérification e-mail et l’OTP demandent encore une configuration SMTP/flux Keycloak avant vérification fonctionnelle.

En production, l’application initialise `keycloak-js` avec OIDC Authorization Code et PKCE S256, protège les routes et ajoute le jeton Bearer aux appels de la passerelle. En développement, l’authentification est désactivée pour travailler sur le frontend sans services de crédit. La sécurité effective doit être ajoutée aux API Spring : validation des jetons, autorisation par rôle et portée client.

## Accessibilité et performances

Les pages utilisent des en-têtes hiérarchisés, labels explicites, annonces d’erreur, focus visible, lien d’évitement, dialogues natifs, tables légendées et `prefers-reduced-motion`. Les routes sont chargées à la demande et `keycloak-js` est importé seulement lorsque l’authentification est activée. Le build initial est de 499 kB brut environ ; les styles des composants comptes, assistant et navigation déclenchent encore des avertissements du budget Angular de 4 kB. Une revue CSS supplémentaire pourra réduire leur taille sans retirer des états utiles.

## Vérification observée

- `npm run build` : réussi, avec trois avertissements de budget CSS.
- `npm test -- --watch=false` : 19 tests réussis.
- Chromium : comptes, assistant, crédit et conseiller inspectés à 1440 px ; comptes, crédit, conseiller et connexion/inscription Keycloak inspectés à 390 px.
- Le dashboard mobile a également été inspecté dans Firefox. Le thème de récupération du mot de passe Keycloak a été inspecté dans Chromium.
- Le build de production a effectué une connexion et une déconnexion réelles avec le realm local ; l’import du rôle `CLIENT` par défaut a été vérifié.
- Les routes de crédit et notifications n’ont pas de backend dans ce dépôt ; la vérification navigateur avec données a utilisé des réponses de contrôle. Les erreurs de connexion aux services absents ont aussi été observées.
- La compatibilité Edge et Safari, la sécurité serveur et les flux e-mail/OTP restent à tester après intégration des services.
