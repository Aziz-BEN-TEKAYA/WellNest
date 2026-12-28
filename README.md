# WellNest— Architecture Microservices

[![CI](https://github.com/Aziz-BEN-TEKAYA/WellNest/actions/workflows/ci.yml/badge.svg)](https://github.com/Aziz-BEN-TEKAYA/WellNest/actions/workflows/ci.yml)

Equipe de **6 membres** — **6 microservices metier** (Spring Boot, 1 par membre) + **1 module commun : WellNest AI Engine** (Python , voir [Backend/MS7/README.md](Backend/MS7/README.md)).

## Organisation du depot

```
.
├── Backend/          # microservices
│   ├── eureka-server # annuaire des microservices (Netflix Eureka)
│   ├── config-server # configuration centralisee (Spring Cloud Config)
│   ├── ApiGateway    # point d'entree unique (Spring Cloud Gateway)
│   ├── MS1 ... MS6   # Spring Boot, une base dediee chacun (MySQL ou PostgreSQL)
│   └── MS7           # WellNest AI Engine (Python, FastAPI)
├── Frontend/         # application Angular
└── Documentation/
    ├── Presentation/ # presentation de la seance 4
    └── Diagrams/     # architecture globale et diagrammes du projet
```

> Eureka Server et l'API Gateway (atelier 6 : routage dynamique, load balancing, Swagger unifie,
> circuit breaker) sont en place. La securite (Keycloak) et le CORS seront ajoutes ensuite.

| Module        | Port | Base de donnees      | Responsable    |
|---------------|------|----------------------|----------------|
| Eureka Server | 8761 | -                    | collectif      |
| Config Server | 8890 | -                    | collectif      |
| API Gateway   | 8888 | -                    | collectif      |
| MS1           | 8081 | ms1_db (MySQL)       | Fatma Boussaada       |
| MS2           | 8082 | ms2_db (MySQL)       | Aziz ben Tekaya       |
| MS3           | 8083 | ms3_db (MySQL)       | Jihen Sliti       |
| MS4           | 8084 | ms4_db (PostgreSQL)       | Mohamed Aziz garwachi      |
| MS5           | 8085 | ms5_db (PostgreSQL)  | Hiba Ben Youssef       |
| MS6           | 8086 | ms6_db (PostgreSQL)       | Molka Jmal      |
| MS7 AI Engine | 8087 | PostgreSQL (SQLite en local) | collectif |



## Structure d'un microservice Spring Boot (MS1 a MS6)

```
tn.esprit.msX
├── client       # appels vers les autres MS (ex: le MS commun)
├── config       # SecurityConfig, OpenAPI, etc.
├── controller   # REST controllers
├── dto          # objets d'echange (ne jamais exposer les entites)
├── entity       # entites JPA
├── exception    # exceptions + @RestControllerAdvice
├── mapper       # conversions entity <-> dto
├── repository   # Spring Data JPA
└── service      # logique metier
```

## Demarrage

0. **IntelliJ** : ouvrir le dossier racine du depot. Le `pom.xml` racine (agregateur) importe
   automatiquement les 6 microservices Spring Boot (MS1 a MS6), sans « Add as Maven Project ».
   Depuis la racine, `mvn clean install` compile et teste tous les services.
1. MySQL sur `localhost:3306` (user `root`, mot de passe vide — a adapter dans `application.properties`).
   Pour MS4, MS5 et MS6 : PostgreSQL sur `localhost:5432` (user `postgres` / `postgres`),
   bases a creer une fois : `CREATE DATABASE ms4_db;` `CREATE DATABASE ms5_db;` `CREATE DATABASE ms6_db;`
   Les bases MySQL (MS1, MS2, MS3) sont creees automatiquement.
2. Lancer d'abord Eureka Server, puis le microservice :

```bash
cd Backend/eureka-server && ./mvnw spring-boot:run
```

```bash
cd Backend/MS1 && ./mvnw spring-boot:run
```

Tableau de bord Eureka : `http://localhost:8761` (chaque microservice lance y apparait sous son `spring.application.name`).

3. (Facultatif) Lancer la Gateway pour appeler tous les microservices par un seul port :

```bash
cd Backend/ApiGateway && ./mvnw spring-boot:run
```

| Prefixe d'URL via `http://localhost:8888` | Microservice |
|---|---|
| `/api/nutrition/**` | MS1 |
| `/api/v1/activity/**` | MS2 |
| `/api/health/**` | MS3 |
| `/api/v1/sleep-wellness/**` | MS4 |
| `/api/v1/store/**` | MS6 |

Exemple : `http://localhost:8888/api/v1/activity/categories` est transmis a MS2.
Liste des routes : `http://localhost:8888/actuator/gateway/routes`.
Si le microservice vise n'est pas lance (ou pas encore vu par Eureka, ~30 s), la Gateway repond 503.

| Fonction de la Gateway | Ou / comment |
|---|---|
| Swagger unifie (tous les MS) | `http://localhost:8888/swagger-ui.html` (liste deroulante en haut a droite) |
| Collection Postman | `Documentation/Postman/WellNest_API_Gateway.postman_collection.json` |
| Load balancing | Round Robin par defaut ; Random pour MS2 (`wellnest.loadbalancer.ms2-random`) |
| Circuit breaker (MS2) | MS2 arrete : message de repli au lieu d'une erreur ; etat sur `/actuator/circuitbreakers` |

**Pour chaque microservice** : ajouter `server.forward-headers-strategy=framework` dans son
`application.properties`, afin que « Try it out » du Swagger unifie passe par la Gateway (deja fait pour MS2).

Swagger : `http://localhost:808X/swagger-ui.html`

## Tout lancer avec Docker

Le `docker-compose.yml` de la racine demarre WellNest complet : Kafka (+ Kafka UI), Keycloak, MySQL
(MS1 a MS3), PostgreSQL (MS4 a MS7), Eureka, le serveur de configuration, la Gateway, les 7 microservices
et le front (nginx). Il suit la structure de l'atelier docker-compose (build, image, container_name, ports,
depends_on, environment). Chaque service a son `Dockerfile` (build Maven ou Python en deux etapes, utilisateur sans droits).

Arreter d'abord ce qui tourne deja sur le PC avec les memes ports (IntelliJ, Keycloak et Kafka locaux, `ng serve`), puis :

```bash
docker compose up -d --build
```

| Adresse | Contenu |
|---|---|
| `http://localhost:4200` | Front (connexion Keycloak ; nginx relaie `/api` vers la Gateway) |
| `http://localhost:8888/swagger-ui.html` | Swagger de tous les services |
| `http://localhost:8761` | Eureka : les microservices, la Gateway et le serveur de configuration |
| `http://localhost:8890/MS2/default` | Configuration servie a MS2 par le serveur de configuration |
| `http://localhost:8180` | Keycloak (realm `wellnest` importe au premier demarrage) |
| `http://localhost:8089` | Kafka UI |
| `localhost:8091`, `8082` a `8087` | MS1 (8081 du PC est souvent pris par Oracle), MS2 a MS7 en direct |

**Serveur de configuration** (`Backend/config-server`, Spring Cloud Config en profil `native`) : la configuration
commune (Eureka, Kafka, Keycloak, activation de la securite) est dans
`Backend/config-server/src/main/resources/config-repo/application.properties`. Sous Docker, chaque microservice Spring
la lit au demarrage (`SPRING_CONFIG_IMPORT=optional:configserver:http://config-server:8890`) ; un fichier
`config-repo/<nom du service>.properties` (ex. `MS2.properties`) ajouterait une valeur pour un seul service.
Depuis IntelliJ, sans cette variable, les services gardent leurs valeurs `localhost`. MS7 (Python) n'utilise que
ses variables d'environnement.

Les bases restent internes au reseau Docker (aucun conflit avec un MySQL ou PostgreSQL local). Le premier
build prend une dizaine de minutes ; ensuite, les services sont prets en 3 a 5 minutes.
`docker compose down` arrete tout en gardant les donnees (volumes) ; `docker compose up -d kafka keycloak`
ne lance que l'infrastructure, pour travailler depuis IntelliJ.

**Docker Hub** (etape 4 de l'atelier) : les images s'appellent `azizbentekaya/wellnest-<service>:1.0` ;
`docker login` puis `docker compose build` et `docker compose push` les publient.

### Donnees de demonstration

Une fois les services prets (Docker ou IntelliJ), ce script remplit 4 semaines de donnees pour 30 retraite(e)s :
8 profils tres differents (sportif, sedentaire, en reeducation, fragile, diabetique...) et 22 variantes de ces familles,
pour que l'apprentissage de MS7 (K-Means, Isolation Forest) ait de la matiere : pas, seances, sommeil, humeur,
repas, eau et dossier de sante. Il cree dans Keycloak les comptes du realm qui manquent, puis lance la collecte de MS7.

```bash
python infra/local/seed-demo.py --list   # les profils
python infra/local/seed-demo.py          # tous les comptes (relancable : les jours deja remplis sont sautes)
```

## Comptes de test

Le realm `wellnest` (exporte dans [Documentation/Keycloak/realm-wellnest.json](Documentation/Keycloak/realm-wellnest.json),
importe automatiquement par Docker) contient ces comptes. Les mots de passe sont dans le fichier du realm.

| Compte | Role | Usage dans la demo |
|---|---|---|
| `senior` | RETIREE | Retraite(e) : activite, repas, sommeil, sante, boutique, rapport |
| `aidant` | CAREGIVER | Proche : alertes, invitations, consultation en lecture seule |
| `specialiste` | SPECIALIST | Professionnel de sante (dossier partage) |
| `admin.wellnest` | ADMIN | Administration : tableau de bord et gestion de la boutique, comptes |
| client `ai-engine` | AI_ENGINE | Compte technique de l'AI Engine (lecture des `.../export/ai`) |

Les 29 autres retraite(e)s de demonstration (`mongi.trabelsi`, `saida.gharbi`...) sont crees par `infra/local/seed-demo.py`.

## Validation 2 : demonstration

1. `docker compose up -d --build`, puis ouvrir Eureka (`http://localhost:8761`) et Keycloak (`http://localhost:8180`).
2. **Securite** : elle est active par defaut (`WELLNEST_SECURITY_ENABLED=true`). La collection
   [Documentation/Postman](Documentation/Postman/WellNest_API_Gateway.postman_collection.json) obtient les jetons
   (dossier « 0 - Jetons »), montre le **401** sans jeton et le **403** avec un mauvais role (dossier « 1 - Securite »),
   puis appelle chaque microservice via la Gateway. Remplir d'abord ses variables (secret du client `gateway`, mots de passe).
3. **Scenarios** (diagrammes de sequence dans [Documentation/Diagrams](Documentation/Diagrams)) :
   - connexion Keycloak et controle d'acces (`sequence_1_connexion_et_securite.png`) ;
   - nuit difficile : un evenement Kafka, deux reactions, activite physique et proche (`sequence_2_nuit_difficile_kafka.png`) ;
   - idees de repas : OpenFeign vers Health Profile par Eureka, avec repli (`sequence_3_repas_openfeign.png`) ;
   - rapport du jour par l'AI Engine, microservice partage (`sequence_4_rapport_ai_engine.png`).
4. **Arret d'un service** : `docker stop wellnest-ms3` (les repas restent disponibles grace au repli OpenFeign),
   ou `docker stop wellnest-ms5` puis une nuit difficile, puis `docker start wellnest-ms5` : l'alerte arrive,
   le message attendait dans Kafka.

## Ecarts par rapport a la validation 1

| Ecart | Justification |
|---|---|
| Asynchrone avec **Kafka** au lieu de RabbitMQ | Les messages restent sur disque : un service arrete, ou ajoute plus tard comme l'AI Engine, relit l'historique ; un meme evenement est lu par plusieurs services (groupes de consommateurs) sans rien changer au producteur |
| **Serveur de configuration** (Spring Cloud Config) ajoute | Configuration commune (Eureka, Kafka, Keycloak) a un seul endroit pour les 7 services Spring |
| AI Engine en **Python / FastAPI** | Bibliotheques d'analyse (scikit-learn) ; il s'enregistre quand meme dans Eureka et passe par la Gateway et Keycloak |
| Deux moteurs de base : MySQL (MS1 a MS3), PostgreSQL (MS4 a MS7) | Une base dediee par microservice ; chaque membre a garde le moteur choisi |
| `docker-compose.yml` a la racine du depot (et non dans `Backend/`) | Il construit aussi le front (`Frontend/`) et monte `infra/keycloak` |
| Branche principale `master` | Nom de la branche par defaut du depot |

## Tests

Les tests utilisent une base **H2 en memoire** (`src/test/resources/application.properties`),
donc `./mvnw test` fonctionne sans MySQL.

## Convention Git

- `master` : branche stable, pas de push direct
- une branche par membre / fonctionnalite : `feature/ms3-gestion-xxx`
- Pull Request + relecture par un autre membre avant merge
- Chacun ne modifie **que son dossier `Backend/MSx`** ; les changements sur le module commun (`Backend/MS7`, AI Engine) et sur `Frontend/` se font en concertation.
- Le contrat d'echange avec l'AI Engine (format commun) est defini dans `Backend/MS7/README.md`.

## Integration continue (GitHub Actions)

Le workflow [.github/workflows/ci.yml](.github/workflows/ci.yml) se lance a chaque push et a chaque pull request vers `master`. Chaque partie a son propre job, en parallele :

| Job | Contenu |
|---|---|
| Java · eureka-server, config-server, ApiGateway, MS1 a MS6 | `./mvnw verify` : compilation, tests JUnit (H2 en memoire), paquet `.jar` |
| Python · MS7 AI Engine | `pytest` (SQLite temporaire) |
| Angular · Frontend | `npm ci`, tests Vitest, build de production (budgets de taille) |

Les tests n'utilisent aucun service externe : Eureka, Kafka et Keycloak y sont desactives. Sur `master`, les `.jar` et le front compile sont gardes 7 jours comme artefacts du pipeline. Si un job echoue, ses rapports de tests sont telechargeables depuis l'onglet **Actions**.
