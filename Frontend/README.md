# Frontend — WellNest

Application web Angular 22 de la plateforme WellNest, adaptée aux seniors et fidèle à la maquette
(`Documentation/Maquette/`).

## Démarrer

```bash
cd Frontend
npm install          # une seule fois (et apres chaque git pull qui modifie package.json)
npm start            # http://localhost:4200, appels /api/... via l'API Gateway (localhost:8888)
npm run start:direct # variante sans Gateway : chaque /api/... va directement a son microservice
```

- **Connexion** : si Keycloak tourne (`.\infra\local\start-keycloak.cmd` a la racine du depot), l'application
  redirige vers la page de connexion WellNest. Sinon elle s'ouvre en **mode demonstration** (utilisateur Fatima, senior).
  Tout est explique dans `Documentation/Connexion_Angular_Keycloak_Equipe.md`.

- **Sans backend** : les pages pas encore branchées affichent des données de démonstration (étiquette « Données simulées »).
- **Avec Physical Activity (MS2)** : lancer Eureka, la Gateway puis MS2 (port 8082). La page « Activité » utilise alors les vraies données
  (catégories, types d'activité, séances, résumés quotidiens, objectifs, consignes, alertes).
- **Avec l'AI Engine (MS7)** : lancer Eureka, la Gateway puis `Backend\MS7\start-ms7.cmd demo` (port 8087). La page
  « Mon rapport » affiche alors le rapport du jour. L'étiquette « Données simulées » disparaît quand toutes les données sont réelles.

Autres commandes : `npm run build` (compilation de production), `npm test` (tests unitaires avec Vitest).

## Organisation : chacun travaille dans son dossier

```
src/app/
├── core/                         commun : à modifier en concertation
│   ├── config/app-config.ts        URL de l'API, utilisateur de démonstration
│   ├── layout/                     menu latéral et mise en page
│   ├── navigation/feature-registry.ts   le registre des fonctionnalités (menu + routes)
│   └── services/                   utilisateur connecté, préférences (taille du texte, mode sombre)
├── shared/                       commun : kit d'interface réutilisable
│   ├── ui/                         cartes, encadrés, graphiques, pastilles, icônes…
│   ├── pipes/ et utils/            nombres et dates au format français
└── features/                     UN DOSSIER PAR MICROSERVICE
    ├── home/                       Accueil (commun)
    ├── health-profile/             MS1 « Ma santé »          — Fatma Boussaada
    ├── physical-activity/          MS2 « Activité »          — Aziz Ben Tekaya (branché sur l'API)
    ├── nutrition/                  MS3 « Repas et eau »      — Jihen Sliti
    ├── sleep-wellness/             MS4 « Sommeil et humeur » — Mohamed Aziz Garwachi
    ├── caregiver/                  MS5 « Mes proches »       — Hiba Ben Youssef
    ├── store/                      MS6 « Boutique »          — Molka Jmal (branché sur l'API)
    └── daily-report/               MS7 « Mon rapport »       — collectif (AI Engine)
```

Chaque fonctionnalité est **chargée à la demande** (lazy loading) et a la même structure :

```
features/<dossier>/
├── <dossier>.routes.ts        ses routes (pages)
├── data-access/               ses modèles et son service de données
└── pages/                     ses pages (.ts, .html, .scss)
```

### Règles pour ne pas casser l'application des autres

1. **Ne modifier que son dossier `features/<dossier>/`.** Aucune fonctionnalité n'importe le code d'une autre.
2. `core/` et `shared/` sont communs : une modification se discute en équipe (elle touche toutes les pages).
3. Pour un composant spécifique à sa page, le créer dans son dossier, pas dans `shared/`.
4. Couleurs, tailles et polices : utiliser les variables CSS de `src/styles.scss` (`var(--wn-primary)`…) et les
   classes `wn-card`, `wn-btn`, `wn-grid`… Jamais de couleur codée en dur : le mode sombre et le contraste AAA en dépendent.
5. Avant de pousser : `npm run build` doit passer sans erreur.

### Brancher sa fonctionnalité sur son microservice

Aujourd'hui, `data-access/<dossier>.data.ts` renvoie des données simulées avec `of(...)`. Pour brancher l'API :

1. Remplacer le contenu de `load()` par des appels `HttpClient` (exemple complet :
   `features/physical-activity/data-access/activity-api.service.ts`).
2. Garder la même interface (`HealthProfile`, `NutritionDay`…) : la page n'a alors rien à changer.
3. Utiliser une URL **relative** `/api/...` (jamais `http://localhost:808x`) : le token Keycloak est ajouté automatiquement.
4. Retirer l'étiquette « Données simulées » de sa page.

L'identifiant de l'utilisateur s'obtient avec `inject(CurrentUserService).userId()` (le `sub` du token Keycloak,
ou l'utilisateur de démonstration si Keycloak n'est pas lancé). Les rôles : `inject(AuthService).hasRole('ADMIN')`.

### Ajouter une fonctionnalité

Créer son dossier dans `features/`, puis ajouter **une entrée** dans `core/navigation/feature-registry.ts`
(chemin, libellé du menu, icône, chargement des routes). Le menu et les routes se mettent à jour tout seuls.

## Appels au backend

En développement, `proxy.conf.json` envoie **tous** les appels `/api/...` à l'API Gateway (`localhost:8888`),
qui les route vers le bon microservice (pas de problème de CORS). L'intercepteur `core/auth/auth.interceptor.ts`
ajoute `Authorization: Bearer <token>` à chacun de ces appels.

Sans Gateway : `npm run start:direct` utilise `proxy.direct.conf.json` (un préfixe par microservice, ports 8081 à 8086).

## Principes d'interface (maquette UI/UX)

- Police Atkinson Hyperlegible (Next et Mono pour les chiffres), texte de 20 px minimum, agrandissable (A / A+ / A++)
- Contraste du texte d'au moins 7:1 (WCAG AAA), en mode clair comme en mode sombre
- Boutons d'au moins 60 px de haut, toujours une icône + un mot
- Une action principale par écran, bouton « Retour à l'accueil » toujours visible
- Navigation au clavier (lien « Aller au contenu », focus visible), graphiques doublés d'un tableau pour les lecteurs d'écran
