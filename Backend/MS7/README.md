# MS7 — WellNest AI Engine (module commun)

Lit les données des 6 microservices, les compare aux habitudes de chaque senior, rédige un rapport du jour
en langage simple et répond aux questions du retraité (assistant). **Python 3.12, FastAPI, scikit-learn**, port **8087**, base d'URL `/api/v1/ai`.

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
| POST | `/users/{id}/assistant` | Poser une question à l'assistant du retraité (`{"message": "..."}`) |
| GET | `/assistant/questions` | Questions toutes prêtes |
| GET | `/assistant/model` | Scores du modèle de l'assistant (validation croisée) |

Avec la sécurité activée, un senior ne lit que ses propres analyses. CAREGIVER, SPECIALIST et ADMIN peuvent lire
celles d'un autre senior.

## Assistant du retraité (« Une question ? »)

Bouton présent sur toutes les pages du front. La personne pose sa question avec ses mots (ou au micro) ;
l'assistant répond avec **ses propres données** et peut lire la réponse à voix haute.

```
question
  ├─ assistant/safety.py   règles fixes, AVANT le modèle :
  │     urgence (chute, douleur à la poitrine, malaise, idées noires) -> 190 (SAMU) et lien vers « Mes proches »
  │     question médicale (dose, arrêt d'un traitement, « est-ce grave ») -> renvoi au médecin
  ├─ assistant/model.py    compréhension : TF-IDF (mots + morceaux de 2 à 5 lettres, tolérant aux fautes)
  │                         + régression logistique, 15 intentions ; confiance < 0,35 -> « je n'ai pas compris »
  └─ assistant/answers.py  réponse construite avec les données :
        habitudes et bilan : données déjà analysées par MS7 (pas, sommeil, eau, rapport du jour)
        activités du jour (MS2), allergies, traitements et rendez-vous (MS3), sorties et invitations (MS5) :
        lus en direct via Eureka, avec le jeton de la personne (chaque service garde ses règles d'accès)
```

- Les phrases d'entraînement sont dans `assistant/intents.py` (environ 25 par intention) : pour apprendre une
  nouvelle façon de poser une question, il suffit d'ajouter une phrase. Le modèle est entraîné au démarrage (< 1 s).
- Scores (`GET /assistant/model`) : validation croisée stratifiée à 5 plis, exactitude d'environ 0,95. Ce chiffre est
  optimiste : les phrases d'entraînement se ressemblent entre elles, les vraies questions seront plus variées.
- Les questions ne sont pas enregistrées. Aucun service externe, aucune donnée ne quitte la machine.
- L'assistant ne donne jamais de conseil médical ; la sécurité ne dépend pas d'une probabilité (règles testées).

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
| `MS7_DATABASE_URL` | SQLite, fichier `data/ms7.db` (local). Docker : PostgreSQL `postgresql+psycopg://postgres:postgres@postgres:5432/ms7_db` ; la base est creee au demarrage si elle manque |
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
- L'assistant ne comprend que les 15 sujets appris ; il ne tient pas de conversation libre (pas de LLM).
