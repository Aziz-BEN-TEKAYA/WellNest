# WellNest : communications entre microservices (proposition à valider)

## 1. La logique d'ensemble

Chaque microservice joue un **rôle naturel** dans la plateforme. Les communications découlent de ces rôles et ne tournent pas autour d'un seul microservice :

| Microservice | Rôle dans les échanges | Pourquoi |
|---|---|---|
| **MS3 Health Profile** (Jihen) | **Fournisseur de données de référence**, en synchrone | Allergies, mesures, poids : les autres en ont besoin **tout de suite** pour décider |
| **MS5 Caregiver & Social** (Hiba) | **Centre de notification des aidants**, en asynchrone | Son modèle de consentement (`DataCategory`) couvre déjà HEALTH_PROFILE, PHYSICAL_ACTIVITY, NUTRITION, SLEEP_WELLNESS… : il est fait pour recevoir les alertes de tous les domaines |
| **MS1, MS2, MS4, MS6** | **Producteurs d'événements** de leur domaine, et consommateurs quand l'événement d'un autre domaine les concerne | Chacun annonce ce qui se passe chez lui, sans savoir qui écoute |
| **MS7 AI Engine** (commun) | Consommateur de **tous** les topics, plus tard | Analyse transversale |

**Quand utiliser quel type :**
- **Synchrone (Feign + circuit breaker)** quand on a besoin d'une **réponse immédiate pour décider**, par exemple « ce senior est-il allergique à… ? ».
- **Asynchrone (Kafka)** quand on **annonce un fait** que d'autres pourront traiter, par exemple « une nuit difficile a été détectée ».

## 2. Schéma

```
SYNCHRONE (Feign)                         ASYNCHRONE (Kafka)

MS1 Nutrition ──┐                         MS3 ══ measurement-to-watch ═══▶ MS5
MS2 Activité  ──┼──▶ MS3 Profil santé     MS2 ══ mobility-alert-raised ══▶ MS5
MS6 Boutique  ──┘                         MS4 ══ poor-night-detected ════▶ MS5 + MS2
                                          MS6 ══ order-placed ═══════════▶ MS5
                                          MS2 ══ session-completed ══════▶ MS1
                                          MS2 ══ session-reviewed ═══════▶ MS5 (hub)
```

## 3. Communications synchrones : 3 appels, tous vers le fournisseur de référence MS3

| # | Appelant → appelé | Endpoint (MS3) | Fonctionnalité métier | Fallback si MS3 est arrêté |
|---|---|---|---|---|
| **S1** | **MS1** (Fatma) → **MS3** (Jihen) | `GET /api/health/profiles/user/{userId}/allergies` | **Repas sans allergène** : un repas qui contient un aliment auquel le senior est allergique est refusé (422) | Le repas est accepté avec `allergiesVerifiees = false` et une recommandation « Vérifiez les allergènes » |
| **S2** | **MS2** (Aziz) → **MS3** (Jihen) | `GET /api/health/profiles/user/{userId}/activity-clearance` | **Activités recommandées du jour** selon les mesures à surveiller | Mode prudent : intensité MODERATE maximum |
| **S3** | **MS6** (Molka) → **MS3** (Jihen) | `GET /api/health/profiles/user/{userId}/measurements/latest?type=WEIGHT` | **Équipement compatible avec le poids** : MS6 écarte les produits dont `maxLoadKg` est inférieur au poids du senior | Afficher tous les produits avec « vérifiez la charge maximale » |

MS3 devient ainsi le **fournisseur de trois microservices**, et chaque appel est protégé par un circuit breaker.

## 4. Communications asynchrones : 6 topics, 5 producteurs différents

| # | Topic | Producteur | Consommateur(s) | Fonctionnalité métier |
|---|---|---|---|---|
| **A1** | `wellnest.health.measurement-to-watch` | **MS3** (Jihen) | **MS5** (Hiba) | Une mesure passe à TO_WATCH → l'aidant qui a le consentement **HEALTH_PROFILE** est prévenu |
| **A2** | `wellnest.activity.mobility-alert-raised` | **MS2** (Aziz) ✅ | **MS5** (Hiba) | Baisse de mobilité → l'aidant qui a le consentement **PHYSICAL_ACTIVITY** est prévenu |
| **A3** | `wellnest.sleep.poor-night-detected` | **MS4** (Mohamed Aziz) | **MS2** ✅ et **MS5** (Hiba) | **Un même événement, deux usages** : MS2 propose une activité douce ; MS5 prévient l'aidant (consentement **SLEEP_WELLNESS**) après **3 nuits difficiles en 7 jours** |
| **A4** | `wellnest.store.order-placed` | **MS6** (Molka) | **MS5** (Hiba) | Commande passée par un proche pour le senior (`buyerUserId` ≠ `beneficiaryUserId`), ou équipement avec `installationRequired` → une visite d'installation est proposée à l'aidant |
| **A5** | `wellnest.activity.session-completed` | **MS2** (Aziz) ✅ | **MS1** (Fatma) | Hydratation adaptée à l'effort (+250 ml par 30 min, selon l'intensité) |
| **A6** | `wellnest.activity.session-reviewed` | **MS2** (Aziz) ✅ | **MS5** (Hiba) | **Hub d'activités** : avis des seniors, « vos proches ont aimé », suggestion de sortie de groupe |

**A3 montre un atout de Kafka par rapport à RabbitMQ.** Un même message est lu par deux microservices, chacun avec son propre groupe de consommateurs (`physical-activity`, `caregiver-social`), sans rien configurer de plus côté producteur.

## 5. Répartition : chaque membre produit, consomme ou fournit

| Membre | Microservice | Synchrone | Asynchrone | Total |
|---|---|---|---|---|
| Jihen | MS3 | fournit S1, S2, S3 | produit A1 | 4 |
| Hiba | MS5 | — | consomme A1, A2, A3, A4, A6 | 5 |
| Aziz Ben Tekaya | MS2 | appelle S2 | produit A2, A5, A6 · consomme A3 | 5 |
| Fatma | MS1 | appelle S1 | consomme A5 | 2 |
| Molka | MS6 | appelle S3 | produit A4 | 2 |
| Mohamed Aziz Garwachi | MS4 | — | produit A3 | 1 |

**Il n'y a plus de centre unique :**
- MS3 est la référence pour le synchrone ;
- MS5 est le centre des aidants pour l'asynchrone ;
- MS2, MS3, MS4 et MS6 produisent tous des événements ;
- MS1 et MS6 ont chacun leur propre appel Feign.

Si Mohamed Aziz veut une part plus large, un ajout possible : MS4 écoute `session-completed` (A5) pour relier l'activité physique à la qualité du sommeil.

## 6. Règles communes (à valider)

- **Feign** :
  - nom Eureka (`lb://MS3`) ;
  - circuit breaker Resilience4j ;
  - **toujours un fallback**, un service ne tombe jamais à cause d'un autre.
- **Kafka** :
  - nom du topic `wellnest.<domaine>.<evenement-au-passe>` ;
  - clé = `userId` ;
  - JSON texte, avec `eventId`, `occurredAt` et `userId` ;
  - publication **après le commit** ;
  - doublons ignorés grâce à l'`eventId` ;
  - un `group-id` par microservice.
- **Consentement** : MS5 ne prévient un aidant que si `SharingPermission.granted = true` pour la catégorie concernée.

## 7. État actuel

- ✅ **Fait et poussé (MS2)** :
  - appel S2 ;
  - publication de A2, A5 et A6 ;
  - écoute de A3 ;
  - infra Kafka et Keycloak (`docker compose up -d`).
- ⏳ **À faire** : tout le reste, réparti selon le tableau 5.

## 8. À confirmer par chacun

1. **Jihen** : les 3 endpoints de lecture (S1, S2, S3) et l'événement A1.
2. **Hiba** : les 5 consommateurs, dont la règle « 3 nuits difficiles en 7 jours » et la visite d'installation (A4).
3. **Fatma** : l'appel S1 (exclusion des allergènes) et l'hydratation A5.
4. **Molka** : l'appel S3 (charge maximale et poids) et l'événement A4.
5. **Mohamed Aziz** : l'événement A3 et ses seuils (qualité ≤ 2, ou 3 réveils ou plus, ou moins de 5 h).
6. **Tous** : une date limite pour pousser sa partie et tester le scénario complet.
