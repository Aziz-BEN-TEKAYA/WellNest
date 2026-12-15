# AI Engine (MS7) : ce que chaque membre doit ajouter

MS7 fonctionne déjà, avec des données simulées pour les domaines manquants. Pour qu'il utilise **vos** données,
il suffit d'un endpoint `GET .../export/ai` dans votre microservice. Vous n'avez rien à coder dans MS7.

| Membre | Microservice | État | À faire |
|---|---|---|---|
| Fatma | MS1 | ✅ export prêt | Rien |
| Aziz Ben Tekaya | MS2 | ✅ export prêt | Rien |
| Jihen | MS3 | ✅ export prêt | Rien |
| Mohamed Aziz Garwachi | MS4 | ☐ | `GET /api/v1/sleep-wellness/export/ai` (§2) |
| Hiba | MS5 | ☐ | `GET /api/ms5/export/ai` (§3), puis l'événement (§4) |
| Molka | MS6 | — | Rien : les commandes ne sont pas analysées |

## 1. Essayer MS7 tout de suite

Prérequis : Python 3.12.

```powershell
cd <depot>
git pull
```
```powershell
cd <depot>\Backend\MS7
.\start-ms7.cmd demo
```

Le premier lancement installe les bibliothèques (environ 400 Mo). Ensuite, ouvrir http://localhost:8087/swagger-ui.html
et appeler `GET /users/demo-02/daily-report`.

Pour collecter vos vraies données : démarrer Eureka, votre microservice, puis MS7, et appeler `POST /sync`.
`GET /sync/{id}` donne le résultat de chaque microservice :

| Statut | Signification |
|---|---|
| `OK` | Données lues. `rejected` = lignes qui ne respectent pas le format |
| `NOT_AVAILABLE` | Le microservice tourne, mais l'endpoint n'existe pas encore |
| `UNREACHABLE` | Microservice arrêté ou absent d'Eureka |
| `ERROR` | Réponse inattendue, par exemple 401 ou 403 |

## 2. MS4 : sommeil, humeur, stress

| `metric` | Valeur | `unit` | Date utilisée |
|---|---|---|---|
| `sleep_minutes` | `SleepRecord.durationMinutes` | `min` | `sleepDate` |
| `mood_score` | `MoodEntry.moodScore` (1 à 5) | `score` | `recordedAt` |
| `stress_level` | `StressEntry.stressLevel` (1 à 5) | `score` | `recordedAt` |

Le DTO, identique dans tous les microservices :

```java
public record ExportRecord(String userId, LocalDateTime timestamp, String metric, Double value,
                           String unit, String source, String quality) {
}
```

Le contrôleur (les noms des repositories sont à adapter) :

```java
@RestController
@RequestMapping(ApiConstants.BASE_PATH + "/export")
@RequiredArgsConstructor
public class ExportController {

    private final SleepRecordRepository sleepRecords;
    private final MoodEntryRepository moodEntries;
    private final StressEntryRepository stressEntries;

    @GetMapping("/ai")
    public List<ExportRecord> exportForAi() {
        List<ExportRecord> out = new ArrayList<>();
        sleepRecords.findAll().forEach(s -> add(out, s.getUserId(), s.getSleepDate().atStartOfDay(),
                "sleep_minutes", s.getDurationMinutes(), "min"));
        moodEntries.findAll().forEach(m -> add(out, m.getUserId(), m.getRecordedAt(),
                "mood_score", m.getMoodScore(), "score"));
        stressEntries.findAll().forEach(s -> add(out, s.getUserId(), s.getRecordedAt(),
                "stress_level", s.getStressLevel(), "score"));
        return out;
    }

    private static void add(List<ExportRecord> out, String userId, LocalDateTime time, String metric,
                            Integer value, String unit) {
        if (value != null) {   // une valeur absente n'est jamais exportée comme 0
            out.add(new ExportRecord(userId, time, metric, value.doubleValue(), unit, "MANUAL", "COMPLETE"));
        }
    }
}
```

Cet endpoint n'utilise pas `X-User-Id` : il renvoie les données de tous les seniors.

## 3. MS5 : contacts avec les proches

Une ligne par senior et par jour : `metric = social_interactions`, `value` = nombre d'`Interaction` du jour
(`occurredAt`), `unit = count`, `userId` = `ownerId`.

**Attention** : entre la première interaction du senior et hier, exporter aussi les jours **sans** interaction,
avec la valeur `0`. Sinon MS7 ne peut pas voir une baisse des contacts.

## 4. MS5 : prévenir l'aidant quand le rapport est prêt

MS7 publie dans `wellnest.ai.daily-report-ready` (clé = `userId`) :

```json
{ "eventId": "…", "occurredAt": "2026-12-15T01:00:12+00:00", "userId": "…",
  "reportId": 1, "date": "2026-12-15", "pointsToWatch": 1 }
```

L'événement ne contient aucune donnée de santé. MS5 vérifie le consentement du senior avant de prévenir l'aidant.
Le code d'un consommateur est dans `Kafka_Guide_equipe.md`.

MS7 écoute aussi `mobility-alert-raised`, `poor-night-detected` et `measurement-to-watch` : il refait son analyse
quand l'un de ces événements arrive.

## 5. Quand la sécurité sera activée

`/export/ai` renvoie les données de **tous** les seniors. Il doit être réservé au compte technique de MS7,
qui a le rôle `AI_ENGINE`. Dans votre `SecurityConfig` :

1. ajouter `"AI_ENGINE"` à la liste des rôles reconnus (`WELLNEST_ROLES`, ou l'enum `SecurityRole` pour MS5) ;
2. ajouter cette règle **avant** `anyRequest()` :

```java
.requestMatchers("/api/<votre-prefixe>/export/**").hasAnyRole("AI_ENGINE", "ADMIN")
```

Le rôle et le client `ai-engine` sont dans `infra/keycloak/realm-wellnest.json`. Keycloak n'importe ce fichier
qu'une fois : pour les recevoir, arrêter Keycloak, supprimer sa base locale, puis le redémarrer.
Les comptes créés à la main dans Keycloak sont perdus.

```powershell
Remove-Item -Recurse "$env:USERPROFILE\wellnest-infra\keycloak\data\h2"
```
```powershell
cd <depot>
.\infra\local\start-keycloak.cmd
```

## 6. IA locale (facultatif)

Avec [Ollama](https://ollama.com), un modèle installé sur la machine reformule le résumé du rapport.
Les données de santé ne quittent pas le PC. Le modèle ne décide de rien : si son texte contient un chiffre
inventé ou un mot médical, MS7 garde la phrase écrite par ses règles.

```powershell
ollama pull qwen2.5:3b
```

Dans le rapport, `generatedBy` vaut alors `LOCAL_LLM` au lieu de `RULES`.
