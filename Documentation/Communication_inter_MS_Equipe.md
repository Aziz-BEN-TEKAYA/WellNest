# WellNest : communication synchrone et asynchrone, travail de chacun

> **But.** Chaque communication entre microservices **sert une fonctionnalité métier avancée**.
> - **Synchrone** : OpenFeign + Eureka + circuit breaker Resilience4j, **toujours avec un fallback**.
> - **Asynchrone** : Kafka, pour le bonus (Kafka est utilisé à la place de RabbitMQ).
>
> Le résumé à valider est dans `Documentation/Recap_communications_a_valider.md`. Ce document-ci donne **le détail et le code** pour chacun.

## 0. Vue d'ensemble

**Rôles :**
- **MS3 Health Profile** est la **référence synchrone** : les autres l'interrogent pour décider.
- **MS5 Caregiver & Social** est le **centre des aidants** : il reçoit les alertes de tous les domaines, et ne prévient un aidant que s'il a le consentement.
- **Les autres** publient les événements de leur domaine.

```
SYNCHRONE (Feign)                         ASYNCHRONE (Kafka)

MS1 Nutrition ──┐                         MS3 ══ measurement-to-watch ═══▶ MS5
MS2 Activité  ──┼──▶ MS3 Profil santé     MS2 ══ mobility-alert-raised ══▶ MS5
MS6 Boutique  ──┘                         MS4 ══ poor-night-detected ════▶ MS5 + MS2
                                          MS6 ══ order-placed ═══════════▶ MS5
                                          MS2 ══ session-completed ══════▶ MS1
                                          MS2 ══ session-reviewed ═══════▶ MS5 (hub)
```

| Membre | Microservice | Synchrone | Asynchrone |
|---|---|---|---|
| **Jihen** | **MS3** Health Profile | **fournit** S1, S2, S3 | **produit** A1 |
| **Hiba** | **MS5** Caregiver & Social | — | **consomme** A1, A2, A3, A4, A6 |
| **Aziz Ben Tekaya** | **MS2** Physical Activity ✅ | **appelle** S2 | **produit** A2, A5, A6 · **consomme** A3 |
| **Fatma** | **MS1** Nutrition | **appelle** S1 | **consomme** A5 |
| **Molka** | **MS6** Equipment Store | **appelle** S3 | **produit** A4 |
| **Mohamed Aziz Garwachi** | **MS4** Sleep & Wellness | — | **produit** A3 |

| # | Communication | Fonctionnalité métier |
|---|---|---|
| S1 | MS1 → MS3 (Feign) | Un repas qui contient un allergène du senior est refusé |
| S2 | MS2 → MS3 (Feign) | Activités recommandées du jour selon la santé ✅ |
| S3 | MS6 → MS3 (Feign) | Équipements compatibles avec le poids du senior |
| A1 | MS3 → MS5 `wellnest.health.measurement-to-watch` | Aidant prévenu d'une mesure à surveiller |
| A2 | MS2 → MS5 `wellnest.activity.mobility-alert-raised` | Aidant prévenu d'une baisse de mobilité |
| A3 | MS4 → MS2 + MS5 `wellnest.sleep.poor-night-detected` | Activité douce (MS2) ; aidant prévenu après 3 nuits difficiles en 7 jours (MS5) |
| A4 | MS6 → MS5 `wellnest.store.order-placed` | Visite d'installation proposée à l'aidant |
| A5 | MS2 → MS1 `wellnest.activity.session-completed` | Hydratation adaptée à l'effort |
| A6 | MS2 → MS5 `wellnest.activity.session-reviewed` | Hub d'activités basé sur l'avis des seniors |

---

## 1. À faire par tout le monde

```powershell
git checkout <votre-branche>
git pull origin master
infra\local\setup.cmd           # une seule fois : installe Kafka et Keycloak (sans Docker)
infra\local\start-kafka.cmd     # a chaque session, terminal laisse ouvert : Kafka (9092)
infra\local\start-keycloak.cmd  # idem : Keycloak (8180)
```

### Dépendances (`pom.xml`, prenez seulement ce dont vous avez besoin)
```xml
<!-- Kafka (producteur ou consommateur) -->
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-kafka</artifactId>
</dependency>
<!-- Feign + circuit breaker (si vous appelez un autre MS) -->
<dependency>
    <groupId>org.springframework.cloud</groupId>
    <artifactId>spring-cloud-starter-openfeign</artifactId>
</dependency>
<dependency>
    <groupId>org.springframework.cloud</groupId>
    <artifactId>spring-cloud-starter-circuitbreaker-resilience4j</artifactId>
</dependency>
```

### `application.properties`
```properties
# Kafka
spring.kafka.bootstrap-servers=${KAFKA_BOOTSTRAP_SERVERS:localhost:9092}
# Producteur : texte JSON ; abandonner apres 3 s si Kafka est arrete (le CRUD continue)
spring.kafka.producer.key-serializer=org.apache.kafka.common.serialization.StringSerializer
spring.kafka.producer.value-serializer=org.apache.kafka.common.serialization.StringSerializer
spring.kafka.producer.properties.max.block.ms=3000
# Consommateur : un groupe par microservice
spring.kafka.consumer.group-id=<nom-du-ms>          # nutrition, caregiver-social, store...
spring.kafka.consumer.auto-offset-reset=earliest
spring.kafka.consumer.key-deserializer=org.apache.kafka.common.serialization.StringDeserializer
spring.kafka.consumer.value-deserializer=org.apache.kafka.common.serialization.StringDeserializer

# Feign + circuit breaker
spring.cloud.openfeign.circuitbreaker.enabled=true
spring.cloud.openfeign.client.config.MS3.connect-timeout=2000
spring.cloud.openfeign.client.config.MS3.read-timeout=3000
# "Introuvable" (404) est une reponse normale, pas une panne
resilience4j.circuitbreaker.configs.default.ignore-exceptions=feign.FeignException$NotFound
```
Dans les **tests** (`src/test/resources/application.properties`), ajoutez `spring.kafka.listener.auto-startup=false`.

### Conventions
- **Topic** : `wellnest.<domaine>.<evenement-au-passe>`. **Clé** = `userId` du senior.
- **Valeur** : JSON texte, avec toujours `eventId` (UUID), `occurredAt` (ISO-8601) et `userId`.
- **Publier après le commit.** Dans le service, après le `save`, appelez `events.publishEvent(monEvenement)` (`ApplicationEventPublisher`). Une classe séparée envoie ensuite le message avec `@TransactionalEventListener` (voir le modèle ci-dessous).
- **Consommateur** : ignorer un `eventId` déjà traité, et journaliser puis ignorer un message illisible.
- **Spring Boot 4** :
  - le mapper s'importe depuis `tools.jackson.databind.json.JsonMapper` ;
  - les annotations restent dans `com.fasterxml.jackson.annotation`.
- **Feign** : ajoutez `@EnableFeignClients` sur la classe main. On met le nom Eureka (`MS3`), jamais une URL.

### Modèle de producteur (copié de MS2 : `Backend/MS2/src/main/java/tn/esprit/ms2/event/`)
```java
@Slf4j
@Component
@RequiredArgsConstructor
public class MesEvenementsKafkaPublisher {
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final JsonMapper jsonMapper;

    @TransactionalEventListener                      // envoye seulement si la transaction est validee
    public void on(MonEvenement event) {
        try {
            kafkaTemplate.send("wellnest.<domaine>.<evenement>", event.userId(), jsonMapper.writeValueAsString(event))
                    .whenComplete((r, e) -> { if (e != null) log.warn("Non publie : {}", e.getMessage()); });
        } catch (Exception e) {
            log.warn("Non publie : {}", e.getMessage()); // Kafka arrete : on ne bloque pas la requete
        }
    }
}
```

### Modèle de client Feign (copié de MS2 : `Backend/MS2/src/main/java/tn/esprit/ms2/client/`)
```java
@FeignClient(name = "MS3", path = "/api/health", fallbackFactory = HealthClientFallbackFactory.class)
public interface HealthClient {
    @GetMapping("/profiles/user/{userId}/allergies")
    UserAllergies allergies(@PathVariable("userId") String userId);
}

@Component
public class HealthClientFallbackFactory implements FallbackFactory<HealthClient> {
    public HealthClient create(Throwable cause) {
        return userId -> cause instanceof FeignException.NotFound
                ? /* pas de profil */ ...
                : /* MS3 indisponible : mode prudent */ ...;
    }
}
```

---

## MS3 Health Profile : Jihen

Rôle : **fournisseur de référence**. Trois endpoints en lecture (S1, S2, S3) et un événement (A1).

Ajoutez d'abord dans `ProfileRepository` :
```java
Optional<Profile> findByUserId(String userId);
```
Pour les trois endpoints : si aucun profil n'existe pour ce `userId`, répondez **404**. Chaque appelant a prévu ce cas.

### S1 : allergies (appelé par MS1)
```
GET /api/health/profiles/user/{userId}/allergies
```
```json
{ "userId": "1", "allergies": ["Arachide", "Lactose"] }
```

### S2 : feu vert pour l'activité (appelé par MS2, déjà codé côté MS2)
```
GET /api/health/profiles/user/{userId}/activity-clearance
```
```json
{ "userId": "1", "status": "TO_WATCH",
  "reasons": ["Tension arterielle a surveiller (16 mmHg, mesuree le 2026-12-13)"] }
```
- `TO_WATCH` si au moins une mesure **des 7 derniers jours** a `status = TO_WATCH` (une phrase par mesure dans `reasons`).
- Sinon `STABLE` avec `reasons = []`.

```java
public ActivityClearance activityClearance(String userId) {
    Profile p = profileOrThrow(userId);
    LocalDateTime since = LocalDateTime.now().minusDays(7);
    List<String> reasons = p.getMeasurements().stream()
            .filter(m -> m.getStatus() == MeasurementStatus.TO_WATCH)
            .filter(m -> m.getTimestamp() != null && m.getTimestamp().isAfter(since))
            .map(m -> m.getName() + " a surveiller (" + m.getValue() + " " + m.getUnit()
                    + ", mesuree le " + m.getTimestamp().toLocalDate() + ")")
            .toList();
    return new ActivityClearance(userId, reasons.isEmpty() ? "STABLE" : "TO_WATCH", reasons);
}
```

### S3 : dernière mesure d'un type (appelé par MS6)
```
GET /api/health/profiles/user/{userId}/measurements/latest?type=WEIGHT
```
```json
{ "type": "WEIGHT", "value": 82.5, "unit": "kg", "timestamp": "2026-12-10T08:30:00" }
```
Renvoyez la mesure la plus récente de ce type. S'il n'y en a aucune, répondez **404**.

### A1 : publier `wellnest.health.measurement-to-watch` (lu par MS5)
Quand une mesure est **créée ou modifiée avec `status = TO_WATCH`** :
```json
{
  "eventId": "uuid", "occurredAt": "2026-12-14T08:00:00Z", "userId": "1",
  "measurementId": 12, "type": "BLOOD_PRESSURE", "name": "Tension arterielle",
  "value": 16.0, "unit": "mmHg", "measuredAt": "2026-12-14T07:45:00"
}
```

### Vérifier
1. Créer un profil `userId = 1`, une allergie « Arachide », un poids de 82.5 kg et une tension `TO_WATCH`.
2. Les trois `GET` via la Gateway (`http://localhost:8888/api/health/...`) répondent comme ci-dessus, et `userId = 999` donne 404.
3. Le message A1 apparaît avec `infra\local\kafka-messages.cmd <topic>`.

**À l'oral :** MS3 est le **fournisseur de trois microservices**. Chacun le protège par un circuit breaker : si MS3 tombe, personne ne tombe avec lui.

---

## MS1 Nutrition : Fatma

### S1 : repas sans allergène (appel Feign vers MS3)
**Règle métier.** À la création d'un repas (`POST /api/nutrition/meals`), MS1 appelle MS3 pour connaître les allergies de l'utilisateur :
- **Allergie trouvée** : si un `Aliment.nom` contient le nom d'une allergie (sans tenir compte des majuscules), le repas est **refusé** avec un **422** : « Ce repas contient Arachide : allergie declaree dans le profil sante ».
- **Pas de profil (404)** : le repas est accepté.
- **MS3 indisponible (fallback)** : le repas est accepté **avec un avertissement**, `"allergiesVerifiees": false`, et une `Recommandation` « Verifiez les allergenes de ce repas » est créée.

```java
@FeignClient(name = "MS3", path = "/api/health", fallbackFactory = HealthClientFallbackFactory.class)
public interface HealthClient {
    @GetMapping("/profiles/user/{userId}/allergies")
    UserAllergies allergies(@PathVariable("userId") String userId);
}

@JsonIgnoreProperties(ignoreUnknown = true)
public record UserAllergies(String userId, List<String> allergies, boolean verified) {
    // verified = false quand la reponse vient du fallback (MS3 indisponible)
}
```

### A5 : consommer `wellnest.activity.session-completed` (publié par MS2)
**Règle métier :**
- Eau à ajouter = **250 ml par tranche de 30 min**, multipliés par le coefficient de l'intensité : LOW × 1, MODERATE × 1,5, HIGH × 2.
- Augmentez l'`objectifEau` de l'`ObjectifNutritionnel` **ACTIF** de l'utilisateur (`utilisateurId` = `userId` du message).
- Créez une `Recommandation` avec `categorie = "HYDRATATION"`.
- Exemple : 45 min d'aquagym (MODERATE) → 2 tranches × 250 × 1,5 = **750 ml**.

```json
{ "eventId": "...", "userId": "1", "sessionId": 1, "activityType": "Aquagym",
  "intensity": "MODERATE", "startTime": "2026-12-14T09:00:00", "durationMinutes": 45, ... }
```
```java
@KafkaListener(topics = "wellnest.activity.session-completed")   // group-id=nutrition
public void onSession(String json) {
    hydratationService.adapterApresEffort(jsonMapper.readValue(json, ActivitySessionCompleted.class));
}
```

### Vérifier
- Repas contenant « Arachide » pour `userId = 1` → **422**.
- Arrêter MS3 → le même repas est accepté avec `allergiesVerifiees = false`.
- `POST http://localhost:8888/api/v1/activity/sessions` (45 min d'aquagym) → l'objectif d'eau augmente de 750 ml.

---

## MS6 Equipment Store : Molka

### S3 : équipements compatibles avec le poids (appel Feign vers MS3)
**Règle métier.** Nouvel endpoint `GET /api/v1/store/products/compatible?userId=1` :
1. Appel de `GET lb://MS3/api/health/profiles/user/{userId}/measurements/latest?type=WEIGHT`.
2. On écarte les produits dont `maxLoadKg` est **inférieur au poids** du senior. Les produits sans `maxLoadKg` sont gardés.
3. **Pas de poids connu (404)** ou **MS3 indisponible (fallback)** : on renvoie tous les produits avec `"weightChecked": false` et le message « Verifiez la charge maximale ».

```java
@FeignClient(name = "MS3", path = "/api/health", fallbackFactory = HealthClientFallbackFactory.class)
public interface HealthClient {
    @GetMapping("/profiles/user/{userId}/measurements/latest")
    LatestMeasurement latest(@PathVariable("userId") String userId, @RequestParam("type") String type);
}
```

### A4 : publier `wellnest.store.order-placed` (lu par MS5)
Quand une commande est **confirmée**, avec la clé = `beneficiaryUserId` :
```json
{
  "eventId": "uuid", "occurredAt": "2026-12-14T10:00:00Z",
  "userId": "1", "orderId": 33, "buyerUserId": "7", "beneficiaryUserId": "1",
  "totalAmount": 149.90,
  "items": [ { "productId": 4, "name": "Barre d'appui salle de bain", "quantity": 1, "installationRequired": true } ]
}
```
`userId` = le bénéficiaire, c'est-à-dire le senior.

### Vérifier
- Poids de 82.5 kg dans MS3 : un produit avec `maxLoadKg = 80` n'apparaît pas dans `/products/compatible`.
- Arrêter MS3 : tous les produits apparaissent avec `weightChecked = false`.
- Confirmer une commande : le message apparaît avec `infra\local\kafka-messages.cmd <topic>`.

---

## MS4 Sleep & Wellness : Mohamed Aziz Garwachi

### A3 : publier `wellnest.sleep.poor-night-detected` (lu par MS2 et MS5)
**Règle métier.** À la création d'un `SleepRecord`, la nuit est **difficile** si au moins une condition est vraie :
- `sleepQuality <= 2` ;
- `nightWakings >= 3` ;
- `durationMinutes < 300`.

Dans ce cas, publiez l'événement (clé = `userId`). **Deux microservices le liront**, chacun pour son usage : c'est la force de Kafka.
```json
{
  "eventId": "uuid", "occurredAt": "2026-12-14T07:00:00Z", "userId": "1",
  "sleepRecordId": 5, "sleepDate": "2026-12-13",
  "sleepQuality": 1, "nightWakings": 4, "durationMinutes": 250
}
```
Le contrat est exact : MS2 le lit déjà. Utilisez le modèle de producteur de la section 1.

### Vérifier
- Créer une nuit avec `sleepQuality = 1` (en-tête `X-User-Id: 1`).
- `GET http://localhost:8888/api/v1/activity/recommendations/daily?userId=1` → `maxIntensity = LOW`.
- Le message apparaît avec `infra\local\kafka-messages.cmd <topic>`. Après 3 nuits difficiles, MS5 crée une interaction pour l'aidant.

**Idée en option, pour élargir votre part :** consommer aussi `wellnest.activity.session-completed` pour relier l'activité de la journée à la qualité du sommeil.

---

## MS5 Caregiver & Social : Hiba

Rôle : **centre des aidants**. MS5 consomme 5 topics (`group-id=caregiver-social`). **Règle commune** : un aidant n'est prévenu que si c'est un contact **actif**, avec `caregiver = true`, et une `SharingPermission` à `granted = true` **pour la catégorie concernée**. Sans consentement, il ne reçoit rien (RGPD). Gardez l'`eventId` pour ignorer les doublons.

| Topic reçu | Catégorie de consentement | Action |
|---|---|---|
| A1 `wellnest.health.measurement-to-watch` (MS3) | `HEALTH_PROFILE` | `Interaction` de type `PHONE_CALL` : « Tension arterielle a surveiller (16 mmHg) : prendre des nouvelles » |
| A2 `wellnest.activity.mobility-alert-raised` (MS2) | `PHYSICAL_ACTIVITY` | `Interaction` de type `PHONE_CALL` : « Baisse de mobilite (STEP_DROP, -50 %) : prendre des nouvelles » |
| A3 `wellnest.sleep.poor-night-detected` (MS4) | `SLEEP_WELLNESS` | Prévenir **seulement à partir de 3 nuits difficiles en 7 jours** (gardez les nuits reçues), par une `Interaction` de type `PHONE_CALL` |
| A4 `wellnest.store.order-placed` (MS6) | `HOME_SAFETY` | Si un article a `installationRequired`, créer une `Visit` `PLANNED` : « Installation : Barre d'appui salle de bain » |
| A6 `wellnest.activity.session-reviewed` (MS2) | — (avis anonymisés) | Alimenter le **hub d'activités** (voir ci-dessous) |

Les messages de A1 à A4 sont décrits dans les sections de leurs producteurs.

### Hub d'activités (A6) : l'avis des seniors
Après une séance, le senior donne son avis dans MS2 (`PUT /api/v1/activity/sessions/{id}/feedback`). MS2 publie alors :
```json
{
  "eventId": "d2e2a7a0-...", "occurredAt": "2026-12-14T09:34:24Z", "userId": "1",
  "sessionId": 1, "activityTypeId": 11, "activityType": "Aquagym",
  "category": "Activites aquatiques", "intensity": "MODERATE",
  "rating": 5, "comment": "Tres agreable, pas fatigant", "recommended": true
}
```
⚠️ Un avis **modifié** revient avec le **même `sessionId`** : il faut le **remplacer** (upsert), et non l'ajouter.

1. **Stockage.** Entité `PhysicalActivityReview` : `sessionId` (unique), `userId`, `activityTypeId`, `activityType`, `category`, `intensity`, `rating`, `comment`, `recommended`, `reviewedAt`, `lastEventId`.
2. **`GET /api/ms5/hub?userId=1`** renvoie :
   - **`physicalActivities`** : par type d'activité, la note moyenne, le nombre d'avis, le nombre de « je recommande » et les 3 derniers commentaires, **sans `userId`** ;
   - **`socialActivities`** : vos `Activity` `SCHEDULED` avec la note moyenne de leurs `Review` ;
   - **`lovedByMyCircle`** : les activités notées **4 ou plus et recommandées** par les contacts du senior, reconnus grâce à `linkedUserId` ;
   - **`suggestions`** : quand au moins **2 proches** recommandent la même activité et qu'aucune `Activity` à venir ne porte ce titre → « Organiser une sortie de groupe : Aquagym ».

```java
@KafkaListener(topics = "wellnest.activity.session-reviewed")
public void onReview(String json) { hubService.saveOrReplace(jsonMapper.readValue(json, SessionReviewed.class)); }

@KafkaListener(topics = "wellnest.activity.mobility-alert-raised")
public void onMobilityAlert(String json) { caregiverAlerts.notify(DataCategory.PHYSICAL_ACTIVITY, ...); }
// meme principe pour measurement-to-watch, poor-night-detected, order-placed
```

### Vérifier
- Un aidant **avec** consentement et un aidant **sans** consentement pour le senior `1`. Créer une alerte de mobilité dans MS2 : seul le premier a une interaction.
- 3 nuits difficiles dans MS4 → une interaction. Avec 1 seule nuit, il ne se passe rien.
- Deux proches (`linkedUserId` 2 et 3) notent l'aquagym 5/5 → le hub montre une moyenne de 5.0, `lovedByMyCircle` et une suggestion de sortie de groupe.

---

## MS2 Physical Activity : Aziz Ben Tekaya (✅ fait et poussé)

- **S2 (appelle MS3)** : `GET /api/v1/activity/recommendations/daily?userId=...`, les activités du jour. L'intensité est limitée par :
  - les consignes ;
  - les alertes de mobilité ;
  - une nuit difficile (A3) ;
  - la santé (S2, avec un mode prudent si MS3 est indisponible).

  Les activités sont ensuite triées par **note moyenne des seniors**.
- **Avis sur une séance** : `PUT /api/v1/activity/sessions/{id}/feedback`, avec `{"rating": 1-5, "comment": "...", "recommended": true}`.
- **Publie** :
  - A2 `mobility-alert-raised` ;
  - A5 `session-completed` ;
  - A6 `session-reviewed`.
- **Écoute** A3 `poor-night-detected`, avec le groupe `physical-activity`.
- Le code de référence pour tous est dans `Backend/MS2/src/main/java/tn/esprit/ms2/client/` (Feign) et `.../event/` (Kafka).

---

## Scénario de démo complet (3 minutes)

1. **MS3** : profil avec une allergie « Arachide », un poids de 82.5 kg et une tension `TO_WATCH` → **MS5** prévient l'aidant (A1).
2. **MS1** : un repas avec de l'arachide est **refusé** (S1).
3. **MS6** : `/products/compatible` cache les produits limités à 80 kg (S3). Une commande avec une barre d'appui → **MS5** planifie une visite d'installation (A4).
4. **MS4** : nuit difficile → **MS2** ne propose plus que des activités douces (A3), et **MS5** compte les nuits.
5. **MS2** : alerte de mobilité → **MS5** prévient l'aidant (A2). Séance d'aquagym → **MS1** ajoute 750 ml d'eau (A5).
6. **MS2** : deux proches notent l'aquagym 5/5 → le **hub de MS5** propose une sortie de groupe (A6).
7. **Arrêter MS3** : MS1, MS2 et MS6 répondent toujours, grâce aux fallbacks.
8. **Kafka** : montrer les 6 topics (Kafka UI sur http://localhost:8089 une fois le projet sous Docker Compose, sinon `infra\local\kafka-messages.cmd`).

## Questions probables à l'oral

- **Pourquoi Feign à un endroit et Kafka à un autre ?**
  - Feign quand on a **besoin de la réponse pour décider tout de suite** (allergie, poids, santé).
  - Kafka quand on **annonce un fait** à qui veut l'entendre (une alerte, une nuit, une commande).
- **Pourquoi Kafka plutôt que RabbitMQ ?**
  - Un même message est lu par plusieurs services (A3 : MS2 et MS5), chacun avec son propre groupe.
  - Les messages restent sur disque : un service arrêté, ou ajouté plus tard comme l'AI Engine, peut les relire.
- **Que se passe-t-il si un service est arrêté ?**
  - Feign : le fallback répond, et le circuit s'ouvre après plusieurs échecs.
  - Kafka : les messages attendent le consommateur.
- **Pourquoi MS5 ne prévient-il pas tous les aidants ?** À cause du consentement, `SharingPermission` par catégorie de données.
- **Pourquoi ne pas lire la base d'un autre microservice ?** Chaque microservice possède ses données (*database per service*). On passe par son API ou ses événements.
