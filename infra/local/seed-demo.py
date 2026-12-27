"""
Donnees de demonstration pour un senior : 3 semaines de pas, d'activites, de nuits, d'humeurs,
de repas et d'eau, envoyees par la Gateway avec un vrai jeton Keycloak (comme le frontend).

  python infra/local/seed-demo.py                 # compte « senior », 21 jours jusqu'a hier
  python infra/local/seed-demo.py --days 28 --user senior

Pre-requis : Keycloak (8180), la Gateway (8888) et les microservices MS1, MS2 et MS4 lances.
Le mot de passe du compte est lu dans infra/keycloak/realm-wellnest.json (compte de test).
Relancable : les jours deja remplis sont sautes. Aujourd'hui reste vide pour la demonstration en direct.
"""
import argparse
import base64
import json
import random
import sys
import urllib.error
import urllib.parse
import urllib.request
from datetime import date, datetime, time, timedelta
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
KEYCLOAK = "http://localhost:8180/realms/wellnest/protocol/openid-connect/token"
GATEWAY = "http://localhost:8888"

BREAKFASTS = [("Café au lait", 90), ("Pain complet", 160), ("Miel", 65), ("Thé à la menthe", 60),
              ("Yaourt nature", 60), ("Dattes", 70), ("Bsissa", 250), ("Œuf dur", 80)]
LUNCHES = [("Couscous au poulet", 550), ("Poisson grillé, riz et carottes", 450), ("Lablabi", 450),
           ("Riz au poulet", 500), ("Loubia", 400), ("Makrouna au poulet", 550), ("Salade méchouia", 150)]
DINNERS = [("Chorba frik", 250), ("Soupe de légumes", 150), ("Omelette aux herbes", 200),
           ("Ojja aux légumes", 300), ("Salade tunisienne", 120), ("Pommes de terre vapeur", 150)]
FRUITS = [("Orange", 60), ("Pomme", 80), ("Banane", 100), ("Clémentines", 70)]


class Api:
    def __init__(self, token: str, user_id: str):
        self.token, self.user_id = token, user_id
        self.created = 0
        self.errors = 0

    def call(self, method: str, path: str, body=None, params=None, user_header=False):
        url = GATEWAY + path + ("?" + urllib.parse.urlencode(params) if params else "")
        headers = {"Authorization": f"Bearer {self.token}", "Content-Type": "application/json"}
        if user_header:
            headers["X-User-Id"] = self.user_id
        data = json.dumps(body).encode() if body is not None else None
        req = urllib.request.Request(url, data=data, method=method, headers=headers)
        try:
            with urllib.request.urlopen(req, timeout=20) as r:
                raw = r.read()
                if method == "POST":
                    self.created += 1
                return json.loads(raw) if raw else None
        except urllib.error.HTTPError as e:
            if method == "GET":
                raise
            self.errors += 1
            print(f"  ! {method} {path} -> {e.code} {e.read()[:160].decode(errors='ignore')}")
            return None

    def get(self, path, params=None, user_header=False):
        return self.call("GET", path, params=params, user_header=user_header)

    def post(self, path, body, user_header=False):
        return self.call("POST", path, body=body, user_header=user_header)


def token_for(username: str) -> str:
    realm = json.loads((ROOT / "infra/keycloak/realm-wellnest.json").read_text(encoding="utf-8"))
    gateway = next(c for c in realm["clients"] if c["clientId"] == "gateway")
    user = next(u for u in realm["users"] if u["username"] == username)
    password = next(c["value"] for c in user["credentials"] if c["type"] == "password")
    form = {"grant_type": "password", "client_id": "gateway", "client_secret": gateway["secret"],
            "username": username, "password": password, "scope": "openid"}
    with urllib.request.urlopen(urllib.request.Request(KEYCLOAK, data=urllib.parse.urlencode(form).encode())) as r:
        return json.load(r)["access_token"]


def subject(token: str) -> str:
    payload = token.split(".")[1]
    return json.loads(base64.urlsafe_b64decode(payload + "=" * (-len(payload) % 4)))["sub"]


def at(day: date, hour: int, minute: int = 0) -> str:
    return datetime.combine(day, time(hour, minute)).isoformat()


def section(title: str, fn, *args):
    print(f"- {title}")
    try:
        fn(*args)
    except urllib.error.URLError as e:
        print(f"  ! service indisponible ({e}) : section sautee")


def seed_activity(api: Api, days: list[date], rnd: random.Random):
    base = "/api/v1/activity"
    known = {s["date"] for s in api.get(f"{base}/daily", {"userId": api.user_id, "from": days[0], "to": days[-1]})}
    for i, d in enumerate(days):
        if d.isoformat() in known:
            continue
        weekend = d.weekday() >= 5
        steps = rnd.randint(3800, 5200) if weekend else rnd.randint(4300, 6600)
        if i >= len(days) - 3:
            steps = rnd.randint(2600, 3400)                       # baisse recente : l'alerte de mobilite a de quoi reagir
        api.post(f"{base}/daily", {"userId": api.user_id, "date": d.isoformat(), "steps": steps,
                                    "distanceMeters": round(steps * 0.62), "activeMinutes": steps // 110,
                                    "sedentaryMinutes": rnd.randint(380, 520), "source": "MANUAL"})

    goals = api.get(f"{base}/goals", {"userId": api.user_id, "activeOnly": "true"})
    for goal_type, target in (("DAILY_STEPS", 5000), ("SESSIONS_PER_WEEK", 3)):
        if not any(g["goalType"] == goal_type for g in goals):
            api.post(f"{base}/goals", {"userId": api.user_id, "goalType": goal_type, "targetValue": target,
                                        "startDate": days[0].isoformat(), "endDate": None, "active": True})

    # Moments assis d'une heure ou plus : apres-midi des derniers jours (rubrique « Mes moments assis trop longs »).
    if not api.get(f"{base}/sedentary-periods", {"userId": api.user_id, "from": days[0], "to": days[-1]}):
        for d in days[-7:]:
            if d.weekday() >= 5 or d in days[-3:]:
                minutes = rnd.choice([75, 90, 120, 150])
                start = datetime.combine(d, time(14, 0))
                api.post(f"{base}/sedentary-periods", {"userId": api.user_id, "startTime": start.isoformat(),
                                                        "endTime": (start + timedelta(minutes=minutes)).isoformat(),
                                                        "durationMinutes": minutes})

    sessions = api.get(f"{base}/sessions", {"userId": api.user_id, "from": days[0], "to": days[-1]})
    if sessions:
        return
    types = {t["name"]: t["id"] for t in api.get(f"{base}/activity-types", {"suitableForSeniors": "true"})}
    wanted = [n for n in ("Marche lente", "Etirements", "Gym douce sur chaise", "Exercices d'equilibre") if n in types]
    wanted = wanted or list(types)[:3]
    for d in days:
        if d.weekday() in (0, 2, 4) and wanted:                   # lundi, mercredi, vendredi
            name = wanted[(d.toordinal() // 2) % len(wanted)]
            api.post(f"{base}/sessions", {"userId": api.user_id, "activityTypeId": types[name],
                                           "startTime": at(d, 10, 0), "durationMinutes": rnd.choice([20, 30, 30, 40]),
                                           "perceivedEffort": rnd.choice([3, 3, 5]), "source": "MANUAL"})


def seed_sleep(api: Api, days: list[date], rnd: random.Random):
    base = "/api/v1/sleep-wellness"
    page = {"from": days[0], "to": days[-1], "size": 100}
    nights = {n["sleepDate"] for n in api.get(f"{base}/sleep-records", page, True)["content"]}
    moods = {m["recordedAt"][:10] for m in api.get(f"{base}/mood-entries", page, True)["content"]}
    stress = {s["recordedAt"][:10] for s in api.get(f"{base}/stress-entries", page, True)["content"]}
    for i, d in enumerate(days):
        if d.isoformat() not in nights:
            bed = datetime.combine(d - timedelta(days=1), time(22, 30)) + timedelta(minutes=rnd.randint(-20, 40))
            wake = datetime.combine(d, time(6, 45)) + timedelta(minutes=rnd.randint(-20, 35))
            api.post(f"{base}/sleep-records", {"bedtime": bed.isoformat(), "wakeupTime": wake.isoformat(),
                                               "sleepQuality": rnd.choice([3, 4, 4, 5]),
                                               "nightWakings": rnd.choice([0, 1, 1, 2]), "notes": None}, True)
        recent = i >= len(days) - 14
        if recent and d.isoformat() not in moods:
            level = rnd.choice(["VERY_GOOD", "GOOD", "GOOD", "GOOD", "NEUTRAL"])
            api.post(f"{base}/mood-entries", {"moodLevel": level, "recordedAt": at(d, 9, 15)}, True)
        if recent and d.isoformat() not in stress:
            api.post(f"{base}/stress-entries", {"stressLevel": rnd.choice([1, 1, 1, 3]), "recordedAt": at(d, 9, 16)}, True)

    relax = api.get(f"{base}/wellness-activities", page, True)["content"]
    if not relax:
        for k, (kind, minutes) in enumerate([("BREATHING", 5), ("MUSIC", 20), ("STRETCHING", 10), ("BREATHING", 5)]):
            api.post(f"{base}/wellness-activities", {"activityType": kind, "durationMinutes": minutes,
                                                     "activityDate": at(days[-1 - k * 2], 21, 0)}, True)


def seed_nutrition(api: Api, days: list[date], rnd: random.Random):
    base = "/api/nutrition"
    meals = {m["date"] for m in api.get(f"{base}/meals", {"userId": api.user_id})}
    water = {w["date"] for w in api.get(f"{base}/water", {"userId": api.user_id})}
    for d in days[-10:]:                                          # 10 derniers jours : assez pour « Vos plats habituels »
        if d.isoformat() not in meals:
            menu = [("PETIT_DEJEUNER", rnd.sample(BREAKFASTS, 2)),
                    ("DEJEUNER", [rnd.choice(LUNCHES), rnd.choice(FRUITS)]),
                    ("DINER", [rnd.choice(DINNERS)])]
            for meal_type, foods in menu:
                names = [f[0] for f in foods]
                nom = names[0] if len(names) == 1 else f"{names[0]} et {names[1][0].lower() + names[1][1:]}"
                api.post(f"{base}/meals", {"utilisateurId": api.user_id, "nom": nom, "type": meal_type,
                                           "date": d.isoformat(),
                                           "aliments": [{"nom": n, "quantite": 100, "calories": k} for n, k in foods]})
        if d.isoformat() not in water:
            for _ in range(rnd.randint(5, 8)):
                api.post(f"{base}/water", {"utilisateurId": api.user_id, "quantiteEau": 250, "date": d.isoformat()})


def main():
    parser = argparse.ArgumentParser(description="Donnees de demonstration WellNest pour un senior")
    parser.add_argument("--user", default="senior", help="compte de test du realm (defaut : senior)")
    parser.add_argument("--days", type=int, default=21, help="nombre de jours jusqu'a hier (defaut : 21)")
    args = parser.parse_args()

    try:
        token = token_for(args.user)
    except (urllib.error.URLError, StopIteration, KeyError) as e:
        sys.exit(f"Jeton impossible pour '{args.user}' : Keycloak est-il lance sur 8180 ? ({e})")
    api = Api(token, subject(token))
    yesterday = date.today() - timedelta(days=1)
    days = [yesterday - timedelta(days=n) for n in range(args.days - 1, -1, -1)]
    rnd = random.Random(args.user)                                # memes valeurs a chaque lancement
    print(f"Senior '{args.user}' ({api.user_id}) : du {days[0]} au {days[-1]}")

    section("Activite (MS2) : pas, objectifs, seances", seed_activity, api, days, rnd)
    section("Sommeil et humeur (MS4) : nuits, humeurs, stress, detente", seed_sleep, api, days, rnd)
    section("Repas et eau (MS1) : 10 derniers jours", seed_nutrition, api, days, rnd)
    print(f"Termine : {api.created} saisies creees, {api.errors} refusees.")


if __name__ == "__main__":
    main()
