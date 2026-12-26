# WellNest — Guide Keycloak pour l'équipe

> Basé sur les deux ateliers du cours : « Sécurisation d'un microservice avec Keycloak » et « Sécurisation d'une API Gateway avec Keycloak ».
> Le realm, les rôles, les utilisateurs de test et la page de connexion WellNest sont **déjà prêts** : vous n'avez rien à créer à la main dans la console Keycloak.

| Membre | Microservice | Ce que vous avez à faire |
|---|---|---|
| Fatma | MS1 Nutrition | §5 (sécuriser MS1) |
| Aziz B. T. | MS2 Physical Activity | ✅ fait (exemple complet à copier) |
| Jihen | MS3 Health Profile | §5 |
| Mohamed Aziz | MS4 Sleep & Wellness | ✅ fait (JWT + contrôle de `X-User-Id`, `config/UserAccessInterceptor.java`) |
| Hiba | MS5 Caregiver & Social | §6 (une ligne à changer) |
| Molka | MS6 Equipment Store | §5 |

---

## 1. Démarrer Keycloak (et Kafka) — sans Docker pour l'instant

> **Choix de l'équipe : pas de Docker Compose pendant le développement.** Tout tourne directement sur nos machines ; à la fin, tout le projet (Eureka, Gateway, microservices, MySQL, Keycloak, Kafka, frontend) sera lancé avec Docker Compose. Le `docker-compose.yml` actuel n'en est que le début.

**Prérequis** : Java **21** dans le PATH (`java -version`). Keycloak 26 ne démarre pas avec Java 17 ; nos microservices, eux, restent en Java 17 dans IntelliJ, aucun problème.

**Une seule fois** (télécharge Keycloak 26.8.2 et Kafka 4.1.1 dans `%USERPROFILE%\wellnest-infra`, ~320 Mo) :

```powershell
infra\local\setup.cmd
```

**À chaque session de travail**, chacun dans son propre terminal (laisser la fenêtre ouverte, Ctrl+C pour arrêter) :

```powershell
infra\local\start-keycloak.cmd
```

```powershell
infra\local\start-kafka.cmd
```

- Keycloak : http://localhost:8180, realm **`wellnest`** importé automatiquement depuis `infra/keycloak/realm-wellnest.json`, page de connexion WellNest (thème `infra/keycloak/themes/wellnest`). Console admin : identifiants de développement dans `infra/local/start-keycloak.cmd`.
- Kafka : `localhost:9092` (mode KRaft, sans ZooKeeper). Les topics `wellnest.*` sont créés par les microservices.

> ⚠️ Le realm n'est importé que s'il n'existe pas encore. Après une modification de `realm-wellnest.json` : arrêter Keycloak, supprimer le dossier `%USERPROFILE%\wellnest-infra\keycloak\data\h2`, relancer `start-keycloak.cmd`.

**Besoin de rien de tout ça pour coder votre CRUD ?** Tant que `wellnest.security.enabled=false` (valeur par défaut), la Gateway et MS2 répondent **sans Keycloak** (aucun token demandé). Sans Kafka, mettre `WELLNEST_KAFKA_ENABLED=false` dans la configuration de lancement IntelliJ de MS2 (*Environment variables*), sinon chaque événement attend ~3 s avant d'abandonner.

---

## 2. Rôles et utilisateurs de test

Rôles du realm (lus dans le token, claim `realm_access.roles`) :

| Rôle | Qui | Exemples de droits |
|---|---|---|
| `RETIREE` | Senior (rôle par défaut à l'inscription) | ses propres données uniquement |
| `CAREGIVER` | Aidant / proche | consulte les données des seniors qu'il accompagne |
| `SPECIALIST` | Professionnel qui suit le senior : médecin, kiné, nutritionniste, coach en activité physique adaptée | consignes professionnelles, profil santé |
| `ADMIN` | Administrateur | référentiels (catégories, produits…) |

Utilisateurs de test (mots de passe : dans `infra/keycloak/realm-wellnest.json`, champ `credentials`) :

| Username | Rôle | `sub` (= `userId` dans nos bases) |
|---|---|---|
| `senior` | RETIREE | `6f1c2a3e-0001-4a1b-9c1d-000000000001` |
| `aidant` | CAREGIVER | `6f1c2a3e-0002-4a1b-9c1d-000000000002` |
| `specialiste` | SPECIALIST | `6f1c2a3e-0004-4a1b-9c1d-000000000004` |
| `admin.wellnest` | ADMIN | `6f1c2a3e-0005-4a1b-9c1d-000000000005` |

Les `sub` sont fixes : utilisez-les dans vos données de test (`data.sql`, Postman) pour que tout se recoupe d'un microservice à l'autre.

**Senior suivi.** `aidant` et `specialiste` ont l'attribut Keycloak `followedUserId` = le `sub` de `senior`. Il arrive dans le token du front (claim `followed_user_id`) : connectés, ils voient les données de ce senior (le front envoie son `userId`, et vos microservices l'autorisent grâce au rôle `CAREGIVER` ou `SPECIALIST`). Seul l'admin peut modifier cet attribut (profil utilisateur `ADMIN_EDIT`), pas l'utilisateur lui-même.

Clients :

| Client | Type | Usage |
|---|---|---|
| `gateway` | confidentiel (secret dans le JSON) | Postman (atelier), appels de service |
| `ai-engine` | confidentiel, compte de service | l'AI Engine lit les `/export/ai` (rôle `AI_ENGINE` seulement) |
| `wellnest-frontend` | public + PKCE | connexion depuis Angular (http://localhost:4200) |

> ⚠️ Realm importé avant le 24 décembre : il lui manque `ai-engine`, `AI_ENGINE` et `followedUserId`. Réinitialisez-le (encadré du § 1).

---

## 3. Obtenir un token dans Postman (comme dans l'atelier)

Onglet **Authorization** → Type **OAuth 2.0** → *Configure New Token* :

| Champ | Valeur |
|---|---|
| Grant type | **Password Credentials** (un utilisateur, avec ses rôles) ou **Client Credentials** (le client seul) |
| Access Token URL | `http://localhost:8180/realms/wellnest/protocol/openid-connect/token` |
| Client ID | `gateway` |
| Client Secret | voir `infra/keycloak/realm-wellnest.json` (client `gateway`) |
| Username / Password | ex. `senior` + son mot de passe (Password Credentials seulement) |
| Client Authentication | Send as Basic Auth header |

*Get New Access Token* → *Use Token*. Le token dure 15 minutes. Pour le lire : https://jwt.io (vérifier `sub` et `realm_access.roles`).

> Client Credentials donne un token **sans rôle métier** (seulement `offline_access`) : utile pour tester la Gateway, pas les règles par rôle.

---

## 4. La Gateway (déjà faite)

- La Gateway valide le token (`spring-boot-starter-security-oauth2-resource-server`, `issuer-uri` du realm `wellnest`).
- Public : `/eureka/**`, `/actuator/**`, Swagger (`/swagger-ui.html`, `/docs/**`), `/fallback/**`, requêtes CORS `OPTIONS`.
- Elle **transmet le token** (`Authorization: Bearer …`) au microservice.
- Elle ajoute deux en-têtes calculés à partir du token :
  - `X-User-Id` = `sub` du token ;
  - `X-User-Roles` = rôles WellNest, séparés par des virgules (ex. `CAREGIVER`).
- Les en-têtes `X-User-*` envoyés par le client sont **supprimés** avant : personne ne peut se faire passer pour un autre senior.
- CORS est géré à la Gateway pour `http://localhost:4200` : ne pas ajouter de `@CrossOrigin` dans les microservices.

Interrupteur : `wellnest.security.enabled` (variable d'environnement `WELLNEST_SECURITY_ENABLED`).
**Par défaut `false`** tant que le frontend n'est pas branché sur Keycloak : rien ne casse pour personne. On passera à `true` ensemble.

---

## 5. Sécuriser votre microservice (atelier « microservice »)

### a) `pom.xml`

```xml
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-security</artifactId>
</dependency>
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-security-oauth2-resource-server</artifactId>
</dependency>
<!-- tests (Spring Boot 4) -->
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-security-test</artifactId>
    <scope>test</scope>
</dependency>
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-security-oauth2-resource-server-test</artifactId>
    <scope>test</scope>
</dependency>
```

### b) `application.properties`

```properties
spring.security.oauth2.resourceserver.jwt.issuer-uri=${KEYCLOAK_ISSUER_URI:http://localhost:8180/realms/wellnest}
wellnest.security.enabled=${WELLNEST_SECURITY_ENABLED:false}
```

Et dans `src/test/resources/application.properties` : `wellnest.security.enabled=false` (vos tests actuels continuent de passer).

### c) `SecurityConfig`

Modèle complet : `Backend/MS2/src/main/java/tn/esprit/ms2/security/SecurityConfig.java`. L'essentiel :

```java
@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    private static final List<String> WELLNEST_ROLES = List.of("RETIREE", "CAREGIVER", "SPECIALIST", "ADMIN");

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http,
            @Value("${wellnest.security.enabled:true}") boolean enabled) throws Exception {
        http.csrf(AbstractHttpConfigurer::disable)
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS));
        if (!enabled) {
            http.authorizeHttpRequests(auth -> auth.anyRequest().permitAll());
            return http.build();
        }
        http.authorizeHttpRequests(auth -> auth
                .requestMatchers("/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**",
                                 "/actuator/health/**", "/actuator/info").permitAll()
                // vos regles : ex. .requestMatchers(HttpMethod.POST, "/api/v1/store/products/**").hasRole("ADMIN")
                .anyRequest().authenticated())
            .oauth2ResourceServer(o -> o.jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter())));
        return http.build();
    }

    /** realm_access.roles -> ROLE_RETIREE, ROLE_SPECIALIST... (utilisable avec hasRole / @PreAuthorize) */
    @Bean
    public JwtAuthenticationConverter jwtAuthenticationConverter() {
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(jwt -> {
            Map<String, Object> realmAccess = jwt.getClaimAsMap("realm_access");
            if (realmAccess == null || !(realmAccess.get("roles") instanceof Collection<?> roles)) {
                return List.of();
            }
            return roles.stream().map(String::valueOf).filter(WELLNEST_ROLES::contains)
                    .<GrantedAuthority>map(r -> new SimpleGrantedAuthority("ROLE_" + r)).toList();
        });
        return converter;
    }
}
```

### d) Savoir qui appelle

- Dans un contrôleur : `@AuthenticationPrincipal Jwt jwt` puis `jwt.getSubject()` = le `userId`.
- Ou l'en-tête `X-User-Id` posé par la Gateway : le `sub` pour un senior, le senior demandé pour un aidant, un spécialiste ou un admin. MS4 l'utilise et le revérifie avec le token.
- Règle conseillée : un `RETIREE` n'accède qu'à **ses** données (`userId == sub`), sinon **403**. Exemple dans MS2 : `security/CurrentUser.java` + `security/UserOwnershipGuard.java`.

### e) Appels Feign vers un autre microservice

Transmettre le token de l'utilisateur, sinon le microservice appelé répondra 401 :
copier `Backend/MS2/src/main/java/tn/esprit/ms2/client/TokenRelayInterceptor.java` et, si vous utilisez le circuit breaker Resilience4j avec Feign, ajouter
`spring.cloud.circuitbreaker.resilience4j.disable-thread-pool=true`.

### f) Tester

Avec MockMvc, sans Keycloak, grâce aux starters de test sécurité :

```java
@TestPropertySource(properties = "wellnest.security.enabled=true")
...
mockMvc.perform(get("/api/...")
        .with(jwt().jwt(j -> j.subject("6f1c2a3e-0001-4a1b-9c1d-000000000001"))
                   .authorities(new SimpleGrantedAuthority("ROLE_RETIREE"))))
       .andExpect(status().isOk());
```

Exemple complet : `Backend/MS2/src/test/java/tn/esprit/ms2/controller/SecurityTests.java` (401 sans token, 403 mauvais rôle, 200/201 bon rôle).

---

## 6. Note pour Hiba (MS5)

MS5 lit déjà `realm_access.roles` (`KeycloakRoles`) et ses rôles RETIREE / CAREGIVER / SPECIALIST / ADMIN sont exactement ceux du realm : rien à ajouter. Seule chose : dans `application.properties`, remplacer `<realm>` par `wellnest` dans l'`issuer-uri`.

---

## 7. Règles déjà appliquées dans MS2 (pour exemple)

| Action | RETIREE | CAREGIVER | SPECIALIST | ADMIN |
|---|---|---|---|---|
| Lire catégories / types d'activité | ✅ | ✅ | ✅ | ✅ |
| Créer / modifier / supprimer catégories et types | ❌ 403 | ❌ | ❌ | ✅ |
| Ses séances, objectifs, recommandations du jour | ✅ (les siennes) | ✅ | ✅ | ✅ |
| Données d'un **autre** senior | ❌ 403 | ✅ | ✅ | ✅ |
| Consigne `PROFESSIONAL` | ❌ 403 | ❌ | ✅ | ❌ |
| Consigne `PERSONAL` (la sienne) | ✅ | ✅ | ✅ | ✅ |

Vérifié avec de vrais tokens du realm `wellnest` : 401 sans token, 401 avec un token falsifié, 403 / 200 / 201 selon le rôle.
