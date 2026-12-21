# MS7 — WellNest AI Engine (module commun)

Lit les données des 6 microservices, les compare aux habitudes de chaque senior et rédige un rapport du jour
en langage simple. **Python 3.12, FastAPI, scikit-learn**, port **8087**, base d'URL `/api/v1/ai`.

> Guide pour l'équipe (quoi ajouter dans chaque microservice) : [AI_Engine_Guide_equipe.md](../../Documentation/AI_Engine_Guide_equipe.md)

## Démarrer

```powershell
cd <depot>\Backend\MS7
.\start-ms7.cmd demo
```

`demo` crée 12 seniors simulés. Sans argument, MS7 n'utilise que les vraies données.
Swagger : http://localhost:8087/swagger-ui.html, ou via la Gateway http://localhost:8888/swagger-ui.html.
Eureka, Kafka, Keycloak et Ollama sont **facultatifs** pour démarrer.

## Fonctionnement

```
2 h du matin, POST /sync ou événement Kafka
   └─ collector.py : GET .../export/ai de MS1 à MS6 (adresses trouvées dans Eureka)
        └─ pipeline.py
             ├─ analysis/habits.py     référence sur 28 jours, 7 derniers jours, tendance (régression linéaire)
             ├─ analysis/anomalies.py  journées inhabituelles (Isolation Forest)
             ├─ analysis/clusters.py   profils de comportement (K-Means)
             └─ analysis/report.py     rapport du jour et conseils croisés
   └─ events.py : publie wellnest.ai.daily-report-ready
   └─ llm.py    : IA locale (facultative) qui reformule le résumé
```

| Méthode | Endpoint | Rôle |
|---|---|---|
| POST | `/sync` | Lancer la collecte (202) — ADMIN |
| GET | `/sync/{jobId}` | Suivre une collecte, résultat par microservice — ADMIN |
| GET | `/users/{id}/baseline` | Référence des habitudes |
| GET | `/users/{id}/anomalies` | Journées inhabituelles (`from`, `to`, `onlyAnomalies`) |
| GET | `/users/{id}/cluster` | Profil de comportement |
| GET | `/users/{id}/trends` | Tendance et prévision à 7 jours (`metric`) |
| GET | `/users/{id}/recommendations` | Conseils, avec leur raison |
| GET | `/users/{id}/daily-report` | Rapport du jour (`date`) |
| POST | `/models/train` | Ré-entraîner — ADMIN |
| GET | `/models/metrics` | Scores des modèles — ADMIN |

Avec la sécurité activée, un senior ne lit que ses propres analyses. CAREGIVER, SPECIALIST et ADMIN peuvent lire
celles d'un autre senior.

## Format d'échange commun (contrat avec les 6 MS)

| Champ       | Type                     | Exemple               |
|-------------|--------------------------|-----------------------|
| `userId`    | string (`sub` Keycloak)  | `6f1c2a3e-0001-...`   |
| `timestamp` | ISO-8601, heure de Tunis | `2026-11-10T00:00:00` |
| `metric`    | string                   | `daily_steps`         |
| `value`     | number                   | 4210                  |
| `unit`      | string                   | `steps`               |
| `source`    | string                   | `MANUAL`              |
| `quality`   | string                   | `COMPLETE`            |

L'export contient **toutes** les données : MS7 remplace l'ancien contenu du domaine à chaque collecte.
Les métriques analysées sont dans [app/catalog.py](app/catalog.py).

## Variables d'environnement

| Variable | Défaut |
|---|---|
| `MS7_DATABASE_URL` | SQLite, fichier `data/ms7.db`. PostgreSQL : `postgresql+psycopg://user:motdepasse@localhost:5432/ms7_db` |
| `WELLNEST_SECURITY_ENABLED` | `false` |
| `WELLNEST_KAFKA_ENABLED`, `WELLNEST_EUREKA_ENABLED`, `WELLNEST_SCHEDULING_ENABLED` | `true` |
| `MS7_SYNC_HOUR` | `2` |
| `MS7_LLM_ENABLED`, `MS7_LLM_MODEL` | `true`, `qwen2.5:3b` (Ollama) |

## Tests

```powershell
cd <depot>\Backend\MS7
.venv\Scripts\python -m pip install -r requirements-dev.txt
.venv\Scripts\python -m pytest
```

## Limites

- Une absence de données n'est ni une absence d'activité ni une urgence : MS7 n'en parle pas.
- Aucun résultat n'est un diagnostic médical.
- Les scores de `/models/metrics` sont calculés sur des anomalies fabriquées : il n'existe pas de vraies anomalies étiquetées.
- Les profils K-Means demandent au moins 6 seniors, et une référence au moins 7 jours de données.
