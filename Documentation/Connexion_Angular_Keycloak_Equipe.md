# WellNest — Connexion Angular ↔ Keycloak : ce que chacun doit faire

> Le frontend Angular est maintenant branché sur Keycloak (fait par Aziz B. T.).
> En ouvrant http://localhost:4200, on arrive sur la **page de connexion WellNest** ; après connexion, chaque appel à l'API part **avec le token**, **via l'API Gateway**.
> Complète `Keycloak_Guide_equipe.md` (sécurité côté microservices).

---

## 1. Ce qui a changé dans le frontend (rien à refaire)

| Fichier | Rôle |
|---|---|
| `Frontend/src/app/core/auth/auth.service.ts` | connexion Keycloak (Authorization Code + **PKCE**), renouvellement automatique du token, déconnexion, rôles |
| `Frontend/src/app/core/auth/auth.interceptor.ts` | ajoute `Authorization: Bearer <token>` à **tous** les appels `/api/...` |
| `Frontend/src/app/core/auth/role.guard.ts` | `roleGuard('ADMIN')` : réserver une page à un rôle |
| `Frontend/src/app/core/services/current-user.service.ts` | `userId()` = `sub` du token, `firstName()` = prénom du compte Keycloak |
| `Frontend/src/app/core/layout/sidebar.ts` | nom + rôle de l'utilisateur, « Mon compte », « Se déconnecter » |
| `Frontend/proxy.conf.json` | **tous** les `/api/...` partent vers la Gateway (`http://localhost:8888`) |
| `Frontend/proxy.direct.conf.json` | ancien fonctionnement (chaque `/api/...` vers son microservice), sans Gateway |

**Mode démonstration** : si Keycloak n'est pas lancé, l'application s'ouvre quand même, avec l'utilisateur de démonstration (Fatima, senior). Le menu affiche « Mode démonstration ». Personne n'est bloqué.

---

## 2. Récupérer et lancer (toutes les commandes)

Remplacez `<depot>` par le dossier où vous avez cloné le projet, par exemple `C:\Users\<vous>\Desktop\Prjt-Web-Distribuees`.
Prérequis : Java 21 dans le PATH (pour Keycloak), Node.js installé, `infra\local\setup.cmd` déjà lancé une fois (voir `Keycloak_Guide_equipe.md` §1).

**① Récupérer le code** (une fois) — PowerShell :

```powershell
cd <depot>
git checkout <votre-branche>
git pull origin master
```

**② Installer la nouvelle dépendance du frontend** (`keycloak-js`, une fois) :

```powershell
cd <depot>\Frontend
npm install
```

**③ Terminal n°1 — Keycloak** (laisser ouvert) :

```powershell
cd <depot>
.\infra\local\start-keycloak.cmd
```

Attendre la ligne `Keycloak 26.8.2 ... started` (≈ 20 s).

**④ Terminal n°2 — Kafka** (facultatif, seulement si vous testez les événements) :

```powershell
cd <depot>
.\infra\local\start-kafka.cmd
```

**⑤ IntelliJ** : lancer dans cet ordre **Eureka** (8761), **ApiGateway** (8888), puis **votre microservice** (et ceux dont votre page a besoin).

**⑥ Terminal n°3 — le frontend** (laisser ouvert) :

```powershell
cd <depot>\Frontend
npm start
```

Ouvrir http://localhost:4200 → page de connexion WellNest.

> Pas de Gateway lancée ? Utilisez à la place `npm run start:direct` (même dossier `<depot>\Frontend`) : les appels vont directement aux microservices, comme avant.

### Comptes de test

| Identifiant | Rôle | Pour tester |
|---|---|---|
| `senior` | RETIREE | les pages d'un senior (Fatima) |
| `aidant` | CAREGIVER | les pages de l'aidant (Karim) |
| `specialiste` | SPECIALIST | médecin / kiné / coach APA (Leila) |
| `admin.wellnest` | ADMIN | référentiels, catalogue… |

Mots de passe : dans `infra/keycloak/realm-wellnest.json` (champ `credentials` de chaque utilisateur).

---

## 3. Ce que **tout le monde** doit respecter dans le frontend

1. **Jamais d'URL absolue vers un microservice** (`http://localhost:8081/...`) : toujours une URL relative qui commence par `/api/...`.
   Sinon l'appel ne passe ni par la Gateway ni par l'intercepteur, et **le token n'est pas envoyé** (→ 401 quand la sécurité sera activée).

   ```ts
   // ✅ bon
   this.http.get<SuiviHydratation[]>(`${this.config.apiBaseUrl}/api/nutrition/water`, { params: { userId: this.user.userId() } });
   // ❌ mauvais
   this.http.get('http://localhost:8081/api/nutrition/water');
   ```

2. **L'utilisateur vient de `CurrentUserService`**, jamais d'un id écrit en dur (`'1'`, `'retiree-1'`…) :

   ```ts
   private readonly user = inject(CurrentUserService);
   ...
   const userId = this.user.userId();   // "6f1c2a3e-0001-..." pour le compte senior
   ```

3. **Afficher selon le rôle** (confort d'affichage, la vraie sécurité est côté backend) :

   ```ts
   protected readonly auth = inject(AuthService);
   ```
   ```html
   @if (auth.hasRole('ADMIN')) { <button>Ajouter un produit</button> }
   ```

4. **Réserver une page à un rôle** dans votre fichier `*.routes.ts` :

   ```ts
   import { roleGuard } from '../../core/auth/role.guard';
   { path: 'gestion', canActivate: [roleGuard('ADMIN')], loadComponent: () => import('./pages/gestion-page').then(m => m.GestionPage) }
   ```

5. **Pas de `@CrossOrigin`** à ajouter dans vos contrôleurs : le frontend passe par le proxy Angular puis la Gateway.

---

## 4. Ce que **chacun** doit faire

### Fatma — MS1 Nutrition (`/api/nutrition`)
- Frontend (`features/nutrition/`) : remplacer les données simulées par des appels `HttpClient` relatifs `/api/nutrition/...` (ex. `/api/nutrition/water?userId=...`) avec `userId = this.user.userId()`.
- Backend : `Keycloak_Guide_equipe.md` §5 (sécuriser MS1). L'identifiant à stocker est le `sub` du token (texte UUID).
- Vérifier : connectée en `senior`, la page « Repas et eau » affiche/enregistre les données de Fatima.

### Aziz B. T. — MS2 Physical Activity (`/api/v1/activity`)
- ✅ fait : la page Activité appelle déjà l'API via la Gateway avec le token.

### Jihen — MS3 Health Profile (`/api/health`)
- Frontend (`features/health-profile/`) : appels relatifs `/api/health/...` avec `this.user.userId()`.
- Afficher les boutons de modification médicale seulement si `auth.hasRole('SPECIALIST')`.
- Backend : `Keycloak_Guide_equipe.md` §5.

### Mohamed Aziz — MS4 Sleep & Wellness (`/api/v1/sleep-wellness`)
- MS4 lit l'en-tête `X-User-Id`. Frontend (`features/sleep-wellness/`) : appels relatifs `/api/v1/sleep-wellness/...` en envoyant `X-User-Id: this.user.userId()`.
  - Sécurité désactivée (par défaut) : la Gateway transmet votre en-tête tel quel.
  - Sécurité activée : pour un senior, la Gateway **remplace** l'en-tête par le `sub` du token (impossible à falsifier) ; pour un aidant, un spécialiste ou un admin, elle garde le senior demandé. MS4 revérifie de son côté (`config/UserAccessInterceptor.java`) : 401 sans token, 403 si un senior demande les données d'un autre ✅ fait.
- Backend : `Keycloak_Guide_equipe.md` §5.

### Hiba — MS5 Caregiver & Social (`/api/ms5`, `/api/contacts`, `/api/visits`…)
- `application.properties` : `issuer-uri=http://localhost:8180/realms/wellnest` (au lieu de `<realm>`).
- MS5 lit déjà les rôles du token : en profil **dev**, continuer avec les en-têtes `X-Dev-*` ; sans le profil dev (Keycloak), le token envoyé par le frontend suffit.
- Frontend (`features/caregiver/`) : page « Mes proches » pour le senior ; espace aidant affiché si `auth.hasRole('CAREGIVER')` (ou route protégée par `roleGuard('CAREGIVER')`).

### Molka — MS6 Equipment Store (`/api/v1/store`)
- Frontend (`features/store/`) : le panier utilise déjà `CurrentUserService` ✅ ; vérifier qu'aucun appel n'utilise d'URL absolue.
- Gestion du catalogue (ajout / modification de produits) : `roleGuard('ADMIN')` + `auth.hasRole('ADMIN')`.
- Backend : `Keycloak_Guide_equipe.md` §5 (écritures du catalogue réservées à `ADMIN`).

---

## 5. Activer la sécurité pour de vrai (quand tout le monde est prêt)

Par défaut `wellnest.security.enabled=false` : la Gateway et les microservices acceptent les appels sans token. Pour tester avec la sécurité, dans IntelliJ : *Run → Edit Configurations…* → votre application → *Environment variables* :

```
WELLNEST_SECURITY_ENABLED=true
```

(à mettre sur **ApiGateway** et sur **votre microservice**). Résultat attendu : sans connexion → 401 ; connecté avec le bon rôle → 200 ; mauvais rôle → 403.

---

## 6. Dépannage

| Symptôme | Cause / solution |
|---|---|
| Le menu affiche « Mode démonstration » | Keycloak n'est pas lancé → terminal n°1 (§2 ③), puis recharger la page |
| Page Keycloak « Invalid parameter: redirect_uri » | le frontend doit tourner sur **http://localhost:4200** (pas un autre port) |
| 401 sur un appel | URL absolue (le token n'est pas ajouté), ou sécurité activée et utilisateur non connecté |
| 403 | connecté, mais sans le rôle demandé (essayer un autre compte de test) |
| 503 / page de secours de la Gateway | le microservice n'est pas lancé ou pas encore inscrit dans Eureka (attendre 30 s) |
| `npm start` : erreur `keycloak-js` introuvable | refaire `cd <depot>\Frontend` puis `npm install` |
| Le realm ne contient pas un changement récent | arrêter Keycloak, supprimer `%USERPROFILE%\wellnest-infra\keycloak\data\h2`, relancer `.\infra\local\start-keycloak.cmd` |
