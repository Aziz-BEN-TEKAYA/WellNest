# WellNest : Kafka (communication asynchrone), guide pour l'équipe

## 1. Démarrer l'infra (une seule commande)

Il faut que **Docker Desktop** soit lancé. Ensuite, à la racine du dépôt :

```powershell
docker compose up -d
```

| Service  | Adresse                 | Rôle                                              |
|----------|-------------------------|---------------------------------------------------|
| Kafka    | `localhost:9092`        | broker, en mode KRaft (sans Zookeeper)            |
| Kafka UI | http://localhost:8089   | voir les topics et lire les messages              |
| Keycloak | http://localhost:8180   | prochaine étape (console : admin / admin, dev)    |

Commandes utiles :
- `docker compose ps` : vérifier que tout est *healthy* ou *Up*.
- `docker compose down` : tout arrêter (les données sont gardées).

Les microservices continuent de tourner depuis IntelliJ, comme avant.

## 2. Pourquoi Kafka et pas un appel REST ?

| Appel REST / Feign (synchrone)         | Événement Kafka (asynchrone)                                 |
|----------------------------------------|--------------------------------------------------------------|
| L'appelant attend la réponse           | Le producteur publie, puis continue son travail              |
| Si le service appelé est arrêté → erreur | Si le consommateur est arrêté, il lira le message à son retour |
| On parle à un seul service             | Plusieurs services peuvent lire le même événement            |

Exemple : quand Activité détecte une baisse de mobilité, Accompagnement familial (prévenir l'aidant) **et** l'AI Engine sont intéressés. Activité n'a pas besoin de les connaître.

## 3. Conventions communes (à respecter par tous)

- **Nom du topic** : `wellnest.<domaine>.<evenement-au-passe>`, par exemple `wellnest.activity.mobility-alert-raised`.
- **Clé du message** : `userId`, en texte. Les messages d'un même senior arrivent ainsi dans l'ordre.
- **Valeur** : du **JSON en texte**, lisible par Java comme par Python (AI Engine).
- **Champs obligatoires** dans chaque événement :
  - `eventId` (UUID), pour ignorer un doublon ;
  - `occurredAt` (date ISO-8601) ;
  - `userId`.
- **Ne jamais publier une entité JPA** : on publie un `record` avec les seuls champs utiles.
- **Le producteur publie *après* le commit en base** (`@TransactionalEventListener`). Si la base fait un rollback, on n'annonce rien.
- **Kafka arrêté ne doit pas casser le CRUD.** L'échec est journalisé et la requête HTTP répond quand même.

## 4. Événements déjà publiés (Physical Activity & Mobility)

### `wellnest.activity.session-completed`
Publié quand une séance d'activité est enregistrée (`POST /api/v1/activity/sessions`).
```json
{
  "eventId": "10c5816c-6230-4ea3-819f-55373b8e7052",
  "occurredAt": "2026-12-14T08:54:56.454Z",
  "userId": "kc-3f2a9c1e-senior",
  "sessionId": 1,
  "activityType": "Aquagym",
  "intensity": "MODERATE",
  "startTime": "2026-12-14T09:00:00",
  "durationMinutes": 45,
  "distanceMeters": 0.0,
  "perceivedEffort": 4
}
```
Consommateurs proposés :
- **Nutrition** : augmenter l'objectif d'hydratation du jour.
- **Sommeil & Bien-être** : relier l'activité au sommeil.
- **AI Engine**.

### `wellnest.activity.mobility-alert-raised`
Publié quand une alerte de mobilité est créée (`POST /api/v1/activity/alerts`).
```json
{
  "eventId": "fc05e74e-d3a3-400f-b279-b4ed61b9f144",
  "occurredAt": "2026-12-14T08:54:56.768Z",
  "userId": "kc-3f2a9c1e-senior",
  "alertId": 1,
  "alertType": "STEP_DROP",
  "detectedOn": "2026-12-14",
  "baselineValue": 4200.0,
  "observedValue": 2100.0,
  "deviationPercent": -50.0
}
```
Consommateurs proposés :
- **Accompagnement familial** : prévenir l'aidant (une interaction ou une notification).
- **AI Engine**.

### `wellnest.activity.session-reviewed`
Publié quand un senior donne ou modifie son avis sur une séance (`PUT /api/v1/activity/sessions/{id}/feedback`). Il contient `sessionId`, `activityTypeId`, `activityType`, `category`, `intensity`, `rating` (1 à 5), `comment` et `recommended`. Un avis modifié est republié avec le même `sessionId`.

Consommateurs proposés :
- **Accompagnement familial** : le hub d'activités ;
- **AI Engine**.

Le code de référence se trouve dans `Backend/MS2/src/main/java/tn/esprit/ms2/event/`.

## 5. Consommer un événement dans votre microservice (modèle à copier)

**a) `pom.xml`**
```xml
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-kafka</artifactId>
</dependency>
```

**b) `application.properties`**
```properties
spring.kafka.bootstrap-servers=${KAFKA_BOOTSTRAP_SERVERS:localhost:9092}
# Un groupe par microservice : chaque MS recoit sa propre copie de chaque message
spring.kafka.consumer.group-id=caregiver-social
# Premiere fois : lire depuis le debut du topic
spring.kafka.consumer.auto-offset-reset=earliest
spring.kafka.consumer.key-deserializer=org.apache.kafka.common.serialization.StringDeserializer
spring.kafka.consumer.value-deserializer=org.apache.kafka.common.serialization.StringDeserializer
```

**c) Un `record` avec les champs dont *vous* avez besoin.** Les champs inconnus sont ignorés.
```java
@JsonIgnoreProperties(ignoreUnknown = true)
public record MobilityAlertRaised(String eventId, String userId, String alertType,
                                  LocalDate detectedOn, double deviationPercent) { }
```

**d) Le consommateur**
```java
@Slf4j
@Component
@RequiredArgsConstructor
public class MobilityAlertListener {

    private final JsonMapper jsonMapper;          // tools.jackson.databind.json.JsonMapper (Spring Boot 4)
    private final MonService monService;          // votre service metier

    @KafkaListener(topics = "wellnest.activity.mobility-alert-raised")
    public void onAlert(String json) {
        MobilityAlertRaised event = jsonMapper.readValue(json, MobilityAlertRaised.class);
        log.info("Alerte recue pour {} : {} %", event.userId(), event.deviationPercent());
        monService.traiterAlerte(event);          // ex. creer une interaction pour l'aidant
    }
}
```

**e) Tests :** ajoutez `spring.kafka.listener.auto-startup=false` dans `src/test/resources/application.properties`. Les tests passent alors sans Kafka.

## 6. Publier vos propres événements (si vous en avez)

Copiez le modèle d'Activité :
1. un `record` pour l'événement ;
2. `events.publishEvent(...)` dans le service, après le `save` ;
3. un `@TransactionalEventListener` qui envoie le JSON avec `KafkaTemplate<String, String>`.

Idées d'événements par microservice (à valider ensemble) :

| Microservice            | Événement possible                         | Intéressés                      |
|-------------------------|--------------------------------------------|---------------------------------|
| Nutrition               | `wellnest.nutrition.hydration-goal-missed` | Accompagnement familial, AI Engine |
| Profil santé            | `wellnest.health.profile-updated`          | Activité (restrictions), AI Engine |
| Sommeil & Bien-être     | `wellnest.sleep.poor-night-detected`       | Activité, AI Engine             |
| Boutique                | `wellnest.store.order-placed`              | Accompagnement familial         |

## 7. Vérifier que ça marche

1. Ouvrir http://localhost:8089 → **Topics** → choisir le topic → **Messages**.
2. Ou en ligne de commande :
   ```powershell
   docker exec wellnest-kafka /opt/kafka/bin/kafka-console-consumer.sh --bootstrap-server localhost:9092 --topic wellnest.activity.mobility-alert-raised --from-beginning
   ```

## 8. Questions probables à l'oral

- **Pourquoi Kafka plutôt que RabbitMQ ?** Kafka garde les messages sur disque. Un service arrêté, ou ajouté plus tard comme l'AI Engine, peut relire l'historique. Les partitions répartissent la charge entre plusieurs instances d'un même consommateur (même `group-id`).
- **Que se passe-t-il si Kafka est arrêté ?** Le CRUD fonctionne toujours. L'envoi abandonne après 3 s (`max.block.ms`) et l'échec est journalisé.
- **Et si un message arrive deux fois ?** Le producteur est idempotent (`enable.idempotence=true`). Côté consommateur, l'`eventId` permet d'ignorer un doublon.
- **Pourquoi la clé = userId ?** Kafka garantit l'ordre seulement à l'intérieur d'une partition. Avec la même clé, tous les événements d'un senior vont dans la même partition.
