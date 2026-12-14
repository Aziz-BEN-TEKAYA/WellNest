# WellNest : communication synchrone et asynchrone, travail de chacun

> **But.** Chaque communication entre microservices doit **servir une fonctionnalité métier avancée**, et pas seulement « appeler un autre service ».
> - **Synchrone** : OpenFeign + Eureka + circuit breaker Resilience4j (avec un fallback).
> - **Asynchrone** : Kafka, pour le bonus (Kafka est utilisé à la place de RabbitMQ).

## 0. Vue d'ensemble

| Membre | Microservice | Fonctionnalité avancée | Type | Sens |
|---|---|---|---|---|
| **Aziz Ben Tekaya** | **MS2** Physical Activity | Activités recommandées du jour + avis des seniors sur les séances | Feign + Kafka | MS2 → MS3, MS4 → MS2, MS2 → MS1/MS5 |
| **Jihen** | **MS3** Health Profile | Feu vert santé pour l'activité | Synchrone (fournisseur) | MS2 → MS3 |
| **Mohamed Aziz Garwachi** | **MS4** Sleep & Wellness | Détection d'une nuit difficile | Kafka (producteur) | MS4 → MS2 |
| **Hiba** | **MS5** Caregiver & Social | **Hub d'activités** (avis des seniors) + aidant prévenu d'une baisse de mobilité | Kafka (consommateur) | MS2 → MS5 |
| **Fatma** | **MS1** Nutrition | Hydratation adaptée à l'effort | Kafka (consommateur) | MS2 → MS1 |
| **Molka** | **MS6** Equipment Store | Équipement recommandé selon la mobilité | Feign (client) | MS6 → MS2 |

```
            Feign (sync)                         Kafka (async)
   MS2 ───────────────────▶ MS3        MS2 ══ session-completed ══▶ MS1
   MS6 ───────────────────▶ MS2        MS2 ══ mobility-alert-raised ══▶ MS5
                                       MS2 ══ session-reviewed ══▶ MS5 (hub)
                                       MS4 ══ poor-night-detected ══▶ MS2
```

**À faire par tout le monde, avant de commencer :**
```powershell
git checkout <votre-branche>
git pull origin master
docker compose up -d      # a la racine : Kafka (9092), Kafka UI (8089), Keycloak (8180)
```
Les conventions Kafka sont décrites dans `Documentation/Kafka_Guide_equipe.md` :
- clé du message = `userId` ;
- valeur = JSON texte ;
- les champs `eventId`, `occurredAt` et `userId` sont obligatoires ;
- on publie **après** le commit.

**Spring Boot 4** utilise Jackson 3 :
- le mapper s'importe depuis `tools.jackson.databind.json.JsonMapper` ;
- les annotations (`@JsonIgnoreProperties`…) restent dans `com.fasterxml.jackson.annotation`.

**Tests sans Kafka.** Dans `src/test/resources/application.properties`, ajoutez :
```properties
spring.kafka.listener.auto-startup=false
```

---

## MS2 Physical Activity : Aziz Ben Tekaya (✅ fait)

**Fonctionnalité : « Activités recommandées du jour »**, `GET /api/v1/activity/recommendations/daily?userId=...`

L'intensité maximale part de HIGH et ne peut que baisser. Chaque baisse est expliquée dans `reasons` :

| Source | Communication | Règle |
|---|---|---|
| Consignes (`ActivityRestriction`) | locale | intensité max + catégories exclues |
| Alerte de mobilité non traitée | locale | MODERATE max |
| Nuit difficile | **Kafka**, reçue de MS4 | LOW max (activité douce) |
| État de santé | **Feign** vers MS3 | TO_WATCH → MODERATE max |
| MS3 arrêté ou pas de profil | **fallback** du circuit breaker | mode prudent : MODERATE max |
| Avis des seniors sur les séances | locale | activités les mieux notées en premier (`averageRating`, `reviewCount`) |

**Avis du senior sur une séance :** `PUT /api/v1/activity/sessions/{id}/feedback`, avec `{"rating": 1-5, "comment": "...", "recommended": true}`.

**Ce que MS2 publie :**
- `wellnest.activity.session-completed` ;
- `wellnest.activity.mobility-alert-raised` ;
- `wellnest.activity.session-reviewed` (hub d'activités de MS5).

**Ce que MS2 écoute :** `wellnest.sleep.poor-night-detected`.

**Ce que MS2 appelle :** `GET lb://MS3/api/health/profiles/user/{userId}/activity-clearance`.

---

## MS3 Health Profile : Jihen

**Fonctionnalité : « Feu vert santé pour l'activité ».** MS2 vous appelle avant de recommander des activités.

### Ce qu'il faut ajouter : un endpoint
```
GET /api/health/profiles/user/{userId}/activity-clearance
```

**Réponse 200 (contrat exact, MS2 l'attend tel quel) :**
```json
{
  "userId": "1",
  "status": "TO_WATCH",
  "reasons": ["Tension arterielle a surveiller (16/10, mesuree le 2026-12-13)"]
}
```

**Règle métier :**
- `status = "TO_WATCH"` si **au moins une mesure des 7 derniers jours** a le statut `MeasurementStatus.TO_WATCH`. Dans `reasons`, mettez une phrase par mesure concernée (nom, valeur, unité, date).
- Sinon `status = "STABLE"` et `reasons = []`.
- Si aucun profil n'existe pour ce `userId`, renvoyez **404**. MS2 passe alors en mode prudent.

### Code proposé
```java
// ProfileRepository
Optional<Profile> findByUserId(String userId);

// DTO
public record ActivityClearance(String userId, String status, List<String> reasons) { }

// ProfileService
@Transactional(readOnly = true)
public ActivityClearance activityClearance(String userId) {
    Profile profile = repository.findByUserId(userId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Profil introuvable"));
    LocalDateTime since = LocalDateTime.now().minusDays(7);
    List<String> reasons = profile.getMeasurements().stream()
            .filter(m -> m.getStatus() == MeasurementStatus.TO_WATCH)
            .filter(m -> m.getTimestamp() != null && m.getTimestamp().isAfter(since))
            .map(m -> m.getName() + " a surveiller (" + m.getValue() + " " + m.getUnit()
                    + ", mesuree le " + m.getTimestamp().toLocalDate() + ")")
            .toList();
    return new ActivityClearance(userId, reasons.isEmpty() ? "STABLE" : "TO_WATCH", reasons);
}

// ProfileController
@GetMapping("/profiles/user/{userId}/activity-clearance")
public ActivityClearance activityClearance(@PathVariable String userId) {
    return service.activityClearance(userId);
}
```

### Vérifier
- Créer un profil et une mesure avec `status = TO_WATCH`.
- `GET http://localhost:8888/api/health/profiles/user/1/activity-clearance` doit renvoyer `TO_WATCH`.
- `GET http://localhost:8888/api/v1/activity/recommendations/daily?userId=1` doit afficher votre phrase dans `reasons`, avec `maxIntensity = MODERATE`.

**À l'oral :** MS3 est le **fournisseur** d'un appel synchrone. S'il est arrêté, MS2 continue en mode prudent grâce au circuit breaker.

---

## MS4 Sleep & Wellness : Mohamed Aziz Garwachi

**Fonctionnalité : « Détection d'une nuit difficile ».** Une mauvaise nuit doit adapter l'activité du lendemain.

### Règle métier
À la création d'un `SleepRecord` (dans `SleepRecordService.create`), la nuit est **difficile** si au moins une de ces conditions est vraie :
- `sleepQuality <= 2` (échelle de 1 à 5) ;
- `nightWakings >= 3` ;
- `durationMinutes < 300` (moins de 5 h).

Dans ce cas, publiez un événement dans **`wellnest.sleep.poor-night-detected`** (clé = `userId`).

### Message attendu par MS2 (contrat exact)
```json
{
  "eventId": "uuid",
  "occurredAt": "2026-12-14T07:00:00Z",
  "userId": "1",
  "sleepRecordId": 5,
  "sleepDate": "2026-12-13",
  "sleepQuality": 1,
  "nightWakings": 4,
  "durationMinutes": 250
}
```

### Code proposé (même modèle que MS2 : `Backend/MS2/.../event/`)
```xml
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-kafka</artifactId>
</dependency>
```
```properties
spring.kafka.bootstrap-servers=${KAFKA_BOOTSTRAP_SERVERS:localhost:9092}
spring.kafka.producer.key-serializer=org.apache.kafka.common.serialization.StringSerializer
spring.kafka.producer.value-serializer=org.apache.kafka.common.serialization.StringSerializer
spring.kafka.producer.properties.max.block.ms=3000
```
```java
public record PoorNightDetectedEvent(String eventId, Instant occurredAt, String userId, Long sleepRecordId,
                                     LocalDate sleepDate, Integer sleepQuality, Integer nightWakings,
                                     Integer durationMinutes) { }

// Dans SleepRecordService.create(...), apres repository.save(record) :
if (isPoorNight(saved)) {
    events.publishEvent(new PoorNightDetectedEvent(UUID.randomUUID().toString(), Instant.now(),
            saved.getUserId(), saved.getId(), saved.getSleepDate(), saved.getSleepQuality(),
            saved.getNightWakings(), saved.getDurationMinutes()));   // events = ApplicationEventPublisher
}

// Classe @Component separee : envoi APRES le commit
@TransactionalEventListener
public void on(PoorNightDetectedEvent e) {
    kafkaTemplate.send("wellnest.sleep.poor-night-detected", e.userId(), jsonMapper.writeValueAsString(e));
}
```

### Vérifier
- Créer une nuit avec `sleepQuality = 1` (en-tête `X-User-Id: 1`).
- Le message apparaît dans Kafka UI (http://localhost:8089).
- `GET http://localhost:8888/api/v1/activity/recommendations/daily?userId=1` doit renvoyer `maxIntensity = LOW` avec la raison « Nuit difficile… ».

---

## MS5 Caregiver & Social : Hiba

Hiba a **deux fonctionnalités**, toutes deux alimentées par Kafka depuis MS2 :
- **A. Le hub d'activités**, construit avec l'avis des seniors (c'est la principale) ;
- **B. L'aidant prévenu** d'une baisse de mobilité.

Configuration commune (dans `application.properties`) :
```properties
spring.kafka.bootstrap-servers=${KAFKA_BOOTSTRAP_SERVERS:localhost:9092}
spring.kafka.consumer.group-id=caregiver-social
spring.kafka.consumer.auto-offset-reset=earliest
spring.kafka.consumer.key-deserializer=org.apache.kafka.common.serialization.StringDeserializer
spring.kafka.consumer.value-deserializer=org.apache.kafka.common.serialization.StringDeserializer
```

### A. Hub d'activités : l'avis des seniors

Après une séance, le senior donne son avis dans MS2 : `PUT /api/v1/activity/sessions/{id}/feedback`, avec une note de 1 à 5, un commentaire et « je recommande ». MS2 publie alors **`wellnest.activity.session-reviewed`**. Hiba garde ces avis et construit un **hub** qui réunit les activités physiques (avis venus de MS2) et ses activités sociales (ses `Review`).

**Message envoyé par MS2 (contrat exact) :**
```json
{
  "eventId": "d2e2a7a0-b472-4a6e-ad98-7d6b3b148cc6",
  "occurredAt": "2026-12-14T09:34:24Z",
  "userId": "1",
  "sessionId": 1,
  "activityTypeId": 11,
  "activityType": "Aquagym",
  "category": "Activites aquatiques",
  "intensity": "MODERATE",
  "rating": 5,
  "comment": "Tres agreable, pas fatigant",
  "recommended": true
}
```
⚠️ Un senior peut **modifier** son avis. Un nouveau message arrive alors avec le **même `sessionId`** : il faut **remplacer** l'avis existant (upsert par `sessionId`) et non en ajouter un.

**Règles métier :**
1. **Stockage.** Nouvelle entité `PhysicalActivityReview` dans MS5 : `sessionId` (unique), `userId`, `activityTypeId`, `activityType`, `category`, `intensity`, `rating`, `comment`, `recommended`, `reviewedAt`, `lastEventId`. MS5 garde sa propre copie et ne lit jamais la base de MS2.
2. **Hub** : `GET /api/ms5/hub?userId=1` renvoie :
   - **`physicalActivities`** : pour chaque type d'activité, la note moyenne, le nombre d'avis, le nombre de « je recommande » et les 3 derniers commentaires, **anonymes** (sans `userId`).
   - **`socialActivities`** : vos `Activity` à venir (`SCHEDULED`) avec la note moyenne de leurs `Review`.
   - **`lovedByMyCircle`** : les activités notées **4 ou plus et recommandées** par les **proches** du senior, c'est-à-dire ses `Contact` actifs dont le `linkedUserId` correspond à l'auteur de l'avis. Exemple : « Fatima (votre voisine) a adoré l'aquagym ».
   - **`suggestions`** : si **au moins 2 proches** recommandent le même type d'activité et qu'aucune `Activity` sociale à venir ne porte ce titre, proposez : « Organiser une sortie de groupe : Aquagym (recommandée par 2 proches) ». C'est le lien entre l'activité physique et le lien social.
3. **Doublons** : si `lastEventId` est déjà connu, ignorez le message.

**Code proposé :**
```java
@JsonIgnoreProperties(ignoreUnknown = true)
public record SessionReviewed(String eventId, String userId, Long sessionId, Long activityTypeId,
                              String activityType, String category, String intensity,
                              int rating, String comment, Boolean recommended) { }

@KafkaListener(topics = "wellnest.activity.session-reviewed")
public void onReview(String json) {
    SessionReviewed review = jsonMapper.readValue(json, SessionReviewed.class);
    hubService.saveOrReplace(review);   // upsert par sessionId, @Transactional
}

// Repository : agregats pour le hub
@Query("""
        select r.activityTypeId as activityTypeId, r.activityType as activityType, avg(r.rating) as averageRating,
               count(r) as reviewCount, sum(case when r.recommended = true then 1 else 0 end) as recommendCount
        from PhysicalActivityReview r group by r.activityTypeId, r.activityType
        order by avg(r.rating) desc
        """)
List<ActivityRatingView> ratings();
```

**Vérifier :**
1. Créer pour le senior `1` deux contacts actifs avec `linkedUserId = "2"` et `linkedUserId = "3"`.
2. Pour les utilisateurs `2` et `3` : `POST http://localhost:8888/api/v1/activity/sessions` (aquagym), puis `PUT .../sessions/{id}/feedback` avec `{"rating": 5, "recommended": true}`.
3. `GET http://localhost:8888/api/ms5/hub?userId=1` doit montrer :
   - l'aquagym avec une moyenne de 5.0 et 2 avis ;
   - l'aquagym dans `lovedByMyCircle` ;
   - une **suggestion de sortie de groupe**.
4. Modifier un avis (note 3) : la moyenne passe à 4.0 et il y a **toujours 2 avis**, pas 3.

### B. Aidant prévenu d'une baisse de mobilité (consentement respecté)

Quand vous recevez **`wellnest.activity.mobility-alert-raised`** :
1. Cherchez les contacts **actifs** du senior qui sont **aidants** : `findByOwnerIdAndActiveTrue(userId)` puis filtre `caregiver == true`.
2. Gardez seulement ceux qui ont **un consentement** `SharingPermission` avec `granted = true` pour `DataCategory.PHYSICAL_ACTIVITY`. **Sans consentement, l'aidant ne reçoit rien** (RGPD).
3. Pour chacun, créez une `Interaction` :
   - `type = PHONE_CALL` (l'aidant doit appeler le senior) ;
   - `source = DERIVED` ;
   - `notes = "Baisse de mobilite detectee (STEP_DROP, -50 %) le 2026-12-14 : prendre des nouvelles"`.
4. Gardez l'`eventId` pour ignorer un message reçu deux fois.

**Message envoyé par MS2 :**
```json
{
  "eventId": "fc05e74e-...",
  "occurredAt": "2026-12-14T08:54:56Z",
  "userId": "1",
  "alertId": 1,
  "alertType": "STEP_DROP",
  "detectedOn": "2026-12-14",
  "baselineValue": 4200.0,
  "observedValue": 2100.0,
  "deviationPercent": -50.0
}
```
```java
@JsonIgnoreProperties(ignoreUnknown = true)
public record MobilityAlertRaised(String eventId, String userId, String alertType,
                                  LocalDate detectedOn, double deviationPercent) { }

@KafkaListener(topics = "wellnest.activity.mobility-alert-raised")
public void onAlert(String json) {
    caregiverAlertService.notifyCaregivers(jsonMapper.readValue(json, MobilityAlertRaised.class));
}
```

**Vérifier :**
- Créer un aidant **avec** le consentement `PHYSICAL_ACTIVITY` et un aidant **sans** consentement pour `ownerId = 1`.
- `POST http://localhost:8888/api/v1/activity/alerts` avec `userId = 1`.
- Une interaction est créée **seulement** pour le premier aidant.

**À l'oral :** MS5 est le consommateur de **deux topics**. Si MS5 est arrêté, les avis et les alertes attendent dans Kafka et sont traités à son redémarrage. Aucun avis n'est perdu pour le hub.

---

## MS1 Nutrition : Fatma

**Fonctionnalité : « Hydratation adaptée à l'effort ».**

### Règle métier
Quand vous recevez **`wellnest.activity.session-completed`** :
1. Calculez l'eau à ajouter : **250 ml par tranche de 30 minutes**, multipliés selon l'intensité :
   - `LOW` × 1 ;
   - `MODERATE` × 1,5 ;
   - `HIGH` × 2.
   - Exemple : 45 min d'aquagym (MODERATE) → 2 tranches × 250 × 1,5 = **750 ml**.
2. Augmentez `objectifEau` de l'`ObjectifNutritionnel` **ACTIF** de l'utilisateur. Attention : chez vous le champ s'appelle `utilisateurId` = le `userId` du message.
3. Créez une `Recommandation` avec `categorie = "HYDRATATION"` et `contenu = "Seance Aquagym de 45 min : buvez 750 ml de plus aujourd'hui"`.
4. Gardez l'`eventId` pour ignorer un doublon.

### Message envoyé par MS2
```json
{
  "eventId": "10c5816c-...",
  "occurredAt": "2026-12-14T08:54:56Z",
  "userId": "1",
  "sessionId": 1,
  "activityType": "Aquagym",
  "intensity": "MODERATE",
  "startTime": "2026-12-14T09:00:00",
  "durationMinutes": 45,
  "distanceMeters": 0.0,
  "perceivedEffort": 4
}
```

### Code proposé
Même configuration que MS5, avec `spring.kafka.consumer.group-id=nutrition`.
```java
@JsonIgnoreProperties(ignoreUnknown = true)
public record ActivitySessionCompleted(String eventId, String userId, String activityType,
                                       String intensity, int durationMinutes) { }

@KafkaListener(topics = "wellnest.activity.session-completed")
public void onSession(String json) {
    hydratationService.adapterApresEffort(jsonMapper.readValue(json, ActivitySessionCompleted.class));
}
```

### Vérifier
- `POST http://localhost:8888/api/v1/activity/sessions` avec 45 min d'aquagym pour `userId = 1`.
- L'objectif d'eau actif augmente de 750 ml et une recommandation apparaît.

---

## MS6 Equipment Store : Molka

**Fonctionnalité : « Équipement recommandé selon la mobilité ».**

### Règle métier
Nouvel endpoint `GET /api/v1/store/products/recommended?userId=...` :
1. Appel **Feign** vers MS2 : `GET lb://MS2/api/v1/activity/alerts?userId={userId}&status=NEW`. Cet endpoint existe déjà.
2. Convertissez chaque `alertType` en besoins (`AutonomyNeed`) :

| alertType (MS2) | Besoins (MS6) |
|---|---|
| `STEP_DROP` | `WALKING_AID`, `BALANCE_FALL_PREVENTION` |
| `ACTIVITY_DROP` | `WALKING_AID` |
| `SEDENTARY_INCREASE` | `BALANCE_FALL_PREVENTION` |

3. Renvoyez les produits **en stock** qui couvrent ces besoins, avec la raison (« Baisse des pas détectée le … »).
4. **Fallback** (MS2 arrêté) : renvoyez les produits les plus vendus ou une liste vide avec `"source": "fallback"`. **La boutique ne doit jamais tomber.**

### Code proposé
```xml
<dependency>
    <groupId>org.springframework.cloud</groupId>
    <artifactId>spring-cloud-starter-openfeign</artifactId>
</dependency>
<dependency>
    <groupId>org.springframework.cloud</groupId>
    <artifactId>spring-cloud-starter-circuitbreaker-resilience4j</artifactId>
</dependency>
```
```properties
spring.cloud.openfeign.circuitbreaker.enabled=true
```
```java
@SpringBootApplication
@EnableFeignClients                    // sur la classe main

@FeignClient(name = "MS2", path = "/api/v1/activity", fallback = ActivityClientFallback.class)
public interface ActivityClient {
    @GetMapping("/alerts")
    List<MobilityAlertDto> openAlerts(@RequestParam("userId") String userId,
                                      @RequestParam("status") String status);   // status = "NEW"
}

@JsonIgnoreProperties(ignoreUnknown = true)
public record MobilityAlertDto(Long id, String userId, String alertType, LocalDate detectedOn,
                               double deviationPercent) { }

@Component
class ActivityClientFallback implements ActivityClient {
    public List<MobilityAlertDto> openAlerts(String userId, String status) { return List.of(); }
}
```
Le code complet d'un client Feign avec circuit breaker est dans `Backend/MS2/src/main/java/tn/esprit/ms2/client/`.

### Vérifier
- `POST http://localhost:8888/api/v1/activity/alerts` avec `alertType = STEP_DROP` pour `userId = 1`.
- `GET http://localhost:8888/api/v1/store/products/recommended?userId=1` renvoie les aides à la marche.
- Arrêter MS2 : la boutique répond quand même (fallback).

---

## Scénario de démo complet (2 minutes)

1. **MS4** : nuit difficile enregistrée → l'événement Kafka part.
2. **MS2** : `recommendations/daily` → activité douce uniquement (LOW), avec la raison.
3. **MS3** : une mesure de tension « à surveiller » → la raison santé apparaît dans la recommandation (Feign).
4. **MS3 arrêté** → la recommandation répond toujours, en mode prudent (circuit breaker).
5. **MS2** : alerte de mobilité → **MS5** crée une interaction pour l'aidant qui a donné son consentement, et **MS6** propose une aide à la marche.
6. **MS2** : deux proches notent l'aquagym 5/5 → **le hub de MS5** propose une sortie de groupe, et l'aquagym remonte en tête des recommandations de MS2.
7. **MS2** : séance d'aquagym → **MS1** augmente l'objectif d'eau.
8. **Kafka UI** (http://localhost:8089) : montrer les messages dans chaque topic.

## Questions probables à l'oral

- **Pourquoi Feign à un endroit et Kafka à un autre ?**
  - Feign quand on a **besoin de la réponse tout de suite** pour décider (l'état de santé avant de recommander).
  - Kafka quand on **annonce un fait** à qui veut l'entendre, sans attendre (une alerte, une séance, une nuit).
- **Que se passe-t-il si un service est arrêté ?**
  - Feign : le circuit breaker répond à sa place (fallback). Après plusieurs échecs, le circuit s'ouvre et on n'appelle même plus le service.
  - Kafka : les messages attendent dans le topic, et le consommateur les lit à son redémarrage.
- **Comment éviter de traiter deux fois le même message ?** Chaque événement a un `eventId` unique, et le consommateur ignore ceux qu'il a déjà vus.
- **Pourquoi ne pas lire directement la base d'un autre service ?** Chaque microservice possède ses données (*database per service*). On passe par son API ou ses événements.
