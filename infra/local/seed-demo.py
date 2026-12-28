"""
Donnees de demonstration : un profil different pour chaque retraite(e) du realm de test.
Pas, seances, nuits, humeurs, repas, eau et dossier de sante, envoyes par la Gateway avec un vrai
jeton Keycloak (comme le frontend). MS7 relit ensuite ces donnees (collecte lancee a la fin).

  python infra/local/seed-demo.py                  # tous les retraites, 28 jours jusqu'a hier
  python infra/local/seed-demo.py --user habib.jaziri --days 21
  python infra/local/seed-demo.py --list           # les profils, sans rien envoyer

Pre-requis : Keycloak (8180), la Gateway (8888) et les microservices MS1 a MS4 lances (MS7 conseille).
Les mots de passe sont lus dans infra/keycloak/realm-wellnest.json (comptes de test). Un compte du fichier
absent de Keycloak (realm deja importe avant son ajout) est cree avec le compte admin de developpement.
Relancable : les jours deja remplis sont sautes. Aujourd'hui reste vide pour la demonstration en direct.
"""
import argparse
import base64
import json
import os
import random
import subprocess
import sys
import urllib.error
import urllib.parse
import urllib.request
from dataclasses import dataclass, field, replace
from datetime import date, datetime, time, timedelta
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
KEYCLOAK = "http://localhost:8180"
TOKEN_URL = f"{KEYCLOAK}/realms/wellnest/protocol/openid-connect/token"
GATEWAY = "http://localhost:8888"

BREAKFASTS = [("Café au lait", 90), ("Pain complet", 160), ("Miel", 65), ("Thé à la menthe", 60),
              ("Yaourt nature", 60), ("Dattes", 70), ("Bsissa", 250), ("Œuf dur", 80)]
LUNCHES = [("Couscous au poulet", 550), ("Poisson grillé, riz et carottes", 450), ("Lablabi", 450),
           ("Riz au poulet", 500), ("Loubia", 400), ("Makrouna au poulet", 550), ("Salade méchouia", 150)]
DINNERS = [("Chorba frik", 250), ("Soupe de légumes", 150), ("Omelette aux herbes", 200),
           ("Ojja aux légumes", 300), ("Salade tunisienne", 120), ("Pommes de terre vapeur", 150)]
FRUITS = [("Orange", 60), ("Pomme", 80), ("Banane", 100), ("Clémentines", 70)]


@dataclass(frozen=True)
class Health:
    antecedents: str
    allergies: tuple[str, ...] = ()
    treatments: tuple[tuple[str, str], ...] = ()          # (nom, posologie), en cours
    tension: float = 12.8                                 # cmHg, mesure chaque semaine
    weight: float = 70
    glycemia: float | None = None                         # g/L, seulement si suivie
    appointment: tuple[int, int, str, str] | None = None  # (dans N jours, heure, medecin, motif)


@dataclass(frozen=True)
class Profile:
    """Habitudes d'un(e) retraite(e). Les plages sont tirees au hasard, jour par jour."""
    summary: str
    steps: tuple[int, int]                 # pas en semaine (min, max)
    weekend_steps: tuple[int, int]
    trend: str = "stable"                  # stable | baisse (3 derniers jours) | progres | irregulier
    sedentary: tuple[int, int] = (380, 520)
    long_sits: int = 2                     # moments assis d'une heure ou plus, sur les 7 derniers jours
    sessions: tuple[str, ...] = ()         # types d'activite de MS2, a tour de role
    session_days: tuple[int, ...] = ()     # 0 = lundi
    session_minutes: tuple[int, ...] = (20, 30)
    effort: tuple[int, ...] = (3, 5)
    goal_steps: int = 5000
    bedtime: tuple[int, int] = (22, 30)
    wakeup: tuple[int, int] = (6, 45)
    sleep_quality: tuple[int, ...] = (3, 4, 4, 5)
    wakings: tuple[int, ...] = (0, 1, 1, 2)
    moods: tuple[str, ...] = ("VERY_GOOD", "GOOD", "GOOD", "GOOD", "NEUTRAL")
    stress: tuple[int, ...] = (1, 1, 1, 3)
    relax: tuple[tuple[str, int], ...] = (("BREATHING", 5), ("MUSIC", 20))
    glasses: tuple[int, int] = (5, 8)      # verres d'eau de 25 cl par jour
    portion: float = 1.0                   # facteur sur les calories des repas
    skip_dinner: float = 0.0               # probabilite de ne pas diner
    health: Health | None = None           # None : dossier deja cree ailleurs (compte « senior »)


PROFILES: dict[str, Profile] = {
    # Fatima : le compte de la demonstration. Reguliere, mais une baisse ces 3 derniers jours (alerte de mobilite).
    "senior": Profile(
        "Reguliere, baisse des pas ces 3 derniers jours",
        steps=(4300, 6600), weekend_steps=(3800, 5200), trend="baisse",
        sessions=("Marche lente", "Etirements", "Gym douce sur chaise", "Exercices d'equilibre"),
        session_days=(0, 2, 4), session_minutes=(20, 30, 30, 40), effort=(3, 3, 5)),
    "mongi.trabelsi": Profile(
        "Ancien sportif tres actif, boit beaucoup, dort bien",
        steps=(9500, 12500), weekend_steps=(8000, 11000), sedentary=(240, 330), long_sits=0,
        sessions=("Marche nordique", "Natation lente", "Marche active", "Renforcement avec elastique"),
        session_days=(0, 1, 3, 4, 5), session_minutes=(40, 45, 60), effort=(5, 7, 7), goal_steps=10000,
        bedtime=(22, 0), wakeup=(6, 15), sleep_quality=(4, 5, 5), wakings=(0, 0, 1),
        moods=("VERY_GOOD", "VERY_GOOD", "GOOD"), stress=(1, 1, 2), relax=(("STRETCHING", 15),),
        glasses=(8, 11), portion=1.25,
        health=Health("Hypercholestérolémie traitée depuis 2018", treatments=(("Atorvastatine", "10 mg le soir"),),
                      tension=12.9, weight=78, appointment=(12, 9, "Cardiologue", "Bilan annuel"))),
    "saida.gharbi": Profile(
        "Sedentaire, boit peu, nuits agitees, moral en berne",
        steps=(1200, 2600), weekend_steps=(800, 1800), sedentary=(600, 720), long_sits=6,
        sessions=("Gym douce sur chaise",), session_days=(2,), session_minutes=(15, 20), effort=(3,),
        goal_steps=3000, bedtime=(23, 30), wakeup=(7, 30), sleep_quality=(2, 2, 3, 3), wakings=(2, 3, 3, 4),
        moods=("NEUTRAL", "NEUTRAL", "BAD", "GOOD"), stress=(3, 3, 4, 2), relax=(("MUSIC", 20),),
        glasses=(2, 4), portion=0.85, skip_dinner=0.3,
        health=Health("Arthrose des deux genoux\nVeuve depuis 2021, vit seule",
                      allergies=("Lactose",), treatments=(("Paracétamol", "1 g si douleur, 3 fois par jour au plus"),),
                      tension=13.6, weight=74, appointment=(5, 15, "Rhumatologue", "Douleurs aux genoux"))),
    "habib.jaziri": Profile(
        "En reprise apres une operation de la hanche : pas en nette hausse",
        steps=(5500, 7000), weekend_steps=(4500, 6000), trend="progres", sedentary=(420, 560), long_sits=3,
        sessions=("Exercices d'equilibre", "Marche lente", "Renforcement avec elastique"),
        session_days=(0, 2, 4), session_minutes=(20, 25, 30), effort=(3, 5), goal_steps=6000,
        moods=("GOOD", "GOOD", "VERY_GOOD", "NEUTRAL"), stress=(1, 2, 2), relax=(("BREATHING", 5),),
        glasses=(6, 8),
        health=Health("Prothèse de hanche droite en 2026", allergies=("Pénicilline",),
                      treatments=(("Kinésithérapie", "2 séances par semaine"),),
                      tension=12.4, weight=81, appointment=(3, 10, "Kinésithérapeute", "Rééducation de la hanche"))),
    "naima.chebbi": Profile(
        "Tres reguliere, excellente hydratation, sereine",
        steps=(6000, 7200), weekend_steps=(5800, 7000), sedentary=(360, 440), long_sits=1,
        sessions=("Yoga doux", "Tai-chi", "Marche active"), session_days=(1, 3, 5), session_minutes=(30, 45),
        effort=(3, 5), goal_steps=6000, bedtime=(22, 15), wakeup=(6, 30), sleep_quality=(4, 4, 5), wakings=(0, 1),
        moods=("VERY_GOOD", "GOOD", "VERY_GOOD"), stress=(1,), relax=(("MEDITATION", 15), ("BREATHING", 10)),
        glasses=(9, 11), portion=0.9,
        health=Health("Aucun antécédent notable", allergies=("Fruits de mer",), tension=11.9, weight=61,
                      appointment=(20, 11, "Médecin généraliste", "Vaccin contre la grippe"))),
    "ridha.mansour": Profile(
        "Diabetique, actif en semaine mais casanier le week-end, dort peu",
        steps=(6500, 8500), weekend_steps=(1500, 2800), trend="irregulier", sedentary=(420, 600), long_sits=4,
        sessions=("Marche active", "Jardinage"), session_days=(1, 3), session_minutes=(30, 45), effort=(5,),
        goal_steps=7000, bedtime=(0, 15), wakeup=(5, 45), sleep_quality=(2, 3, 3, 4), wakings=(1, 2),
        moods=("GOOD", "NEUTRAL", "GOOD"), stress=(2, 3, 3), relax=(), glasses=(4, 6), portion=1.15,
        health=Health("Diabète de type 2 depuis 2012\nTension élevée", allergies=("Aspirine",),
                      treatments=(("Metformine", "850 mg matin et soir"), ("Amlodipine", "5 mg le matin")),
                      tension=14.2, weight=88, glycemia=1.32,
                      appointment=(7, 8, "Endocrinologue", "Suivi du diabète"))),
    "zohra.belhaj": Profile(
        "Tres agee et fragile : peu de pas, boit peu, longues nuits",
        steps=(500, 1300), weekend_steps=(400, 1000), sedentary=(700, 800), long_sits=7,
        sessions=("Exercices d'equilibre",), session_days=(1, 4), session_minutes=(10, 15), effort=(3,),
        goal_steps=1500, bedtime=(21, 0), wakeup=(7, 15), sleep_quality=(3, 3, 4), wakings=(1, 2, 2, 3),
        moods=("GOOD", "NEUTRAL", "NEUTRAL"), stress=(1, 2), relax=(("MUSIC", 30),), glasses=(3, 5),
        portion=0.7, skip_dinner=0.15,
        health=Health("Ostéoporose\nChute en mars 2026", treatments=(("Calcium et vitamine D", "1 sachet par jour"),),
                      tension=13.1, weight=52, appointment=(9, 14, "Médecin généraliste", "Bilan de chute"))),
    "tahar.ayari": Profile(
        "Jeune retraite actif, boit trop peu d'eau, stresse, couche tard",
        steps=(7500, 9500), weekend_steps=(9000, 12000), sedentary=(380, 480), long_sits=2,
        sessions=("Marche active", "Course a pied", "Natation lente"), session_days=(2, 5, 6),
        session_minutes=(30, 40, 50), effort=(5, 7), goal_steps=8000, bedtime=(23, 45), wakeup=(6, 30),
        sleep_quality=(3, 3, 4), wakings=(0, 1, 2), moods=("GOOD", "NEUTRAL", "GOOD", "VERY_GOOD"),
        stress=(3, 3, 4, 2), relax=(("BREATHING", 5),), glasses=(2, 4), portion=1.1,
        health=Health("Calculs rénaux en 2024", tension=13.4, weight=76,
                      appointment=(15, 16, "Urologue", "Contrôle après calculs rénaux"))),
}

# Famille de chaque profil de base : le K-Means de MS7 doit retrouver ces groupes sans les connaitre
FAMILIES = {
    "mongi.trabelsi": "Tres actif(ve)", "saida.gharbi": "Sedentaire", "habib.jaziri": "En reeducation",
    "naima.chebbi": "Regulier(e) et serein(e)", "ridha.mansour": "Diabetique, irregulier(e)",
    "zohra.belhaj": "Fragile", "tahar.ayari": "Actif(ve) mais stresse(e)",
}

# 22 autres retraite(e)s, variantes des profils ci-dessus, pour que l'apprentissage de MS7 ait de la matiere :
# (compte, profil de base, antecedents, poids, tension, glycemie)
COHORT = [
    ("youssef.hammami", "mongi.trabelsi", "Aucun antécédent notable", 74, 12.5, None),
    ("leila.bouazizi", "mongi.trabelsi", "Asthme léger depuis l'enfance", 63, 12.1, None),
    ("karim.dridi", "mongi.trabelsi", "Hypercholestérolémie traitée", 82, 13.0, None),
    ("fatma.karoui", "saida.gharbi", "Arthrose du genou gauche", 79, 13.8, None),
    ("hedi.mejri", "saida.gharbi", "Lombalgie chronique\nVit seul depuis 2023", 86, 14.0, None),
    ("aicha.sassi", "saida.gharbi", "Arthrose des mains", 71, 13.5, None),
    ("sonia.mabrouk", "saida.gharbi", "Insuffisance veineuse", 77, 13.2, None),
    ("moncef.khelifi", "habib.jaziri", "Prothèse du genou droit en 2026", 84, 12.7, None),
    ("rania.ferjani", "habib.jaziri", "Fracture du poignet en 2026", 66, 12.2, None),
    ("slim.gharsalli", "habib.jaziri", "Pontage coronarien en 2025", 80, 13.1, None),
    ("amel.chaabane", "naima.chebbi", "Aucun antécédent notable", 59, 11.8, None),
    ("nabil.riahi", "naima.chebbi", "Hypothyroïdie traitée", 70, 12.3, None),
    ("hela.mzoughi", "naima.chebbi", "Migraines occasionnelles", 64, 11.7, None),
    ("kamel.jebali", "ridha.mansour", "Diabète de type 2 depuis 2015", 91, 14.4, 1.38),
    ("mounira.belhadj", "ridha.mansour", "Diabète de type 2 depuis 2019\nTension élevée", 83, 14.6, 1.29),
    ("lotfi.bouzid", "ridha.mansour", "Diabète de type 2 depuis 2010", 95, 14.1, 1.45),
    ("jamila.rezgui", "zohra.belhaj", "Ostéoporose\nTroubles de la marche", 50, 13.3, None),
    ("ali.toumi", "zohra.belhaj", "Insuffisance cardiaque légère", 58, 13.0, None),
    ("khadija.amri", "zohra.belhaj", "Chute en janvier 2026\nVue basse", 48, 12.9, None),
    ("sami.nasri", "tahar.ayari", "Reflux gastrique", 79, 13.6, None),
    ("ines.baccar", "tahar.ayari", "Insomnies passagères", 62, 12.8, None),
    ("walid.saidi", "tahar.ayari", "Calculs rénaux en 2025", 81, 13.7, None),
]


def _scale(bounds: tuple[int, int], factor: float) -> tuple[int, int]:
    return int(bounds[0] * factor), int(bounds[1] * factor)


def _variant(username: str, base_name: str, antecedents: str, weight: float, tension: float,
             glycemia: float | None) -> Profile:
    """Meme famille que le profil de base, avec des habitudes legerement differentes (tirees une fois pour toutes)."""
    base = PROFILES[base_name]
    rnd = random.Random("variante-" + username)
    f = rnd.uniform(0.85, 1.15)
    water = rnd.choice((-1, 0, 1))
    bed = (base.bedtime[0] * 60 + base.bedtime[1] + rnd.choice((-30, -15, 0, 15, 30))) % 1440
    h = base.health
    health = replace(h, antecedents=antecedents, weight=weight, tension=tension, glycemia=glycemia,
                     allergies=h.allergies if rnd.random() < 0.4 else (),
                     appointment=(rnd.randint(2, 25), rnd.choice((9, 10, 11, 14, 15)), *h.appointment[2:]))
    return replace(base, summary=f"{FAMILIES[base_name]} (variante de {base_name})",
                   steps=_scale(base.steps, f), weekend_steps=_scale(base.weekend_steps, f),
                   sedentary=_scale(base.sedentary, 2 - f),
                   glasses=(max(1, base.glasses[0] + water), max(2, base.glasses[1] + water)),
                   bedtime=(bed // 60, bed % 60), health=health)


PROFILES.update({name: _variant(name, *rest) for name, *rest in COHORT})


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

    def get_or_none(self, path, params=None):
        try:
            return self.get(path, params)
        except urllib.error.HTTPError as e:
            if e.code == 404:
                return None
            raise

    def post(self, path, body, user_header=False, params=None):
        return self.call("POST", path, body=body, params=params, user_header=user_header)

    def put(self, path, body):
        return self.call("PUT", path, body=body)


# ---------- Comptes ----------
def realm() -> dict:
    return json.loads((ROOT / "infra/keycloak/realm-wellnest.json").read_text(encoding="utf-8"))


def password_of(user: dict) -> str:
    return next(c["value"] for c in user["credentials"] if c["type"] == "password")


def token_for(username: str) -> str:
    r = realm()
    gateway = next(c for c in r["clients"] if c["clientId"] == "gateway")
    user = next(u for u in r["users"] if u["username"] == username)
    form = {"grant_type": "password", "client_id": "gateway", "client_secret": gateway["secret"],
            "username": username, "password": password_of(user), "scope": "openid"}
    with urllib.request.urlopen(urllib.request.Request(TOKEN_URL, data=urllib.parse.urlencode(form).encode())) as r:
        return json.load(r)["access_token"]


def ensure_accounts(usernames: list[str]) -> None:
    """Cree dans Keycloak les comptes du fichier qui n'y sont pas encore (realm importe avant leur ajout)."""
    # Compte administrateur de DEVELOPPEMENT de Keycloak (memes valeurs que docker-compose.yml et start-keycloak.cmd)
    form = {"grant_type": "password", "client_id": "admin-cli",
            "username": os.getenv("KC_ADMIN_USER", "admin"), "password": os.getenv("KC_ADMIN_PASSWORD", "admin")}
    with urllib.request.urlopen(urllib.request.Request(f"{KEYCLOAK}/realms/master/protocol/openid-connect/token",
                                                       data=urllib.parse.urlencode(form).encode())) as r:
        token = json.load(r)["access_token"]
    headers = {"Authorization": f"Bearer {token}", "Content-Type": "application/json"}
    users = {u["username"]: u for u in realm()["users"]}
    for name in usernames:
        url = f"{KEYCLOAK}/admin/realms/wellnest/users?" + urllib.parse.urlencode({"username": name, "exact": "true"})
        with urllib.request.urlopen(urllib.request.Request(url, headers=headers)) as r:
            if json.load(r):
                continue
        u = users[name]
        body = {k: u[k] for k in ("username", "email", "firstName", "lastName", "enabled", "emailVerified", "attributes")}
        body["credentials"] = [{"type": "password", "value": password_of(u), "temporary": False}]
        urllib.request.urlopen(urllib.request.Request(f"{KEYCLOAK}/admin/realms/wellnest/users",
                                                      data=json.dumps(body).encode(), headers=headers, method="POST"))
        print(f"Compte cree dans Keycloak : {name}")
    ensure_user_profile(headers)
    ensure_followed(headers, users)
    ensure_followed_mapper(headers)
    ensure_client_roles(headers, users)
    ensure_default_scopes(headers)


def ensure_default_scopes(headers: dict) -> None:
    """Scopes par defaut des clients du fichier (ex. kc-admin-api du front : sans lui, Keycloak 26 refuse
    l'API d'administration a la page Administration), s'ils manquent (realm importe avant)."""
    admin_url = f"{KEYCLOAK}/admin/realms/wellnest"
    with urllib.request.urlopen(urllib.request.Request(f"{admin_url}/client-scopes", headers=headers)) as r:
        scopes = {x["name"]: x["id"] for x in json.load(r)}
    for c in realm()["clients"]:
        wanted = c.get("defaultClientScopes") or []
        if not wanted:
            continue
        with urllib.request.urlopen(urllib.request.Request(f"{admin_url}/clients?clientId={c['clientId']}",
                                                           headers=headers)) as r:
            found = json.load(r)
        if not found:
            continue
        url = f"{admin_url}/clients/{found[0]['id']}/default-client-scopes"
        with urllib.request.urlopen(urllib.request.Request(url, headers=headers)) as r:
            have = {x["name"] for x in json.load(r)}
        for name in wanted:
            if name not in have and name in scopes:
                urllib.request.urlopen(urllib.request.Request(f"{url}/{scopes[name]}", headers=headers, method="PUT"))
                print(f"Scope {name} ajoute au client {c['clientId']}")


def ensure_client_roles(headers: dict, users: dict) -> None:
    """Roles de client du fichier (ex. realm-management/manage-users d'admin.wellnest, pour valider les
    inscriptions depuis la page Administration), s'ils manquent (realm importe avant)."""
    admin_url = f"{KEYCLOAK}/admin/realms/wellnest"
    for name, u in users.items():
        for client_id, roles in (u.get("clientRoles") or {}).items():
            url = f"{admin_url}/users?" + urllib.parse.urlencode({"username": name, "exact": "true"})
            with urllib.request.urlopen(urllib.request.Request(url, headers=headers)) as r:
                found = json.load(r)
            with urllib.request.urlopen(urllib.request.Request(f"{admin_url}/clients?clientId={client_id}",
                                                               headers=headers)) as r:
                clients = json.load(r)
            if not found or not clients:
                continue
            mapping = f"{admin_url}/users/{found[0]['id']}/role-mappings/clients/{clients[0]['id']}"
            with urllib.request.urlopen(urllib.request.Request(mapping, headers=headers)) as r:
                have = {x["name"] for x in json.load(r)}
            if set(roles) <= have:
                continue
            with urllib.request.urlopen(urllib.request.Request(f"{mapping}/available", headers=headers)) as r:
                missing = [x for x in json.load(r) if x["name"] in set(roles) - have]
            urllib.request.urlopen(urllib.request.Request(mapping, data=json.dumps(missing).encode(), headers=headers,
                                                          method="POST"))
            print(f"Roles {client_id} ajoutes a {name} : {', '.join(x['name'] for x in missing)}")


def ensure_user_profile(headers: dict) -> None:
    """Profil utilisateur du fichier (attributs WellNest, unmanagedAttributePolicy=ADMIN_EDIT) : sans lui,
    Keycloak ignore l'attribut followedUserId des aidants. Applique s'il manque (realm importe avant)."""
    url = f"{KEYCLOAK}/admin/realms/wellnest/users/profile"
    with urllib.request.urlopen(urllib.request.Request(url, headers=headers)) as r:
        if json.load(r).get("unmanagedAttributePolicy"):
            return
    wanted = realm()["components"]["org.keycloak.userprofile.UserProfileProvider"][0]["config"]["kc.user.profile.config"][0]
    urllib.request.urlopen(urllib.request.Request(url, data=wanted.encode(), headers=headers, method="PUT"))
    print("Profil utilisateur WellNest applique dans Keycloak")


def ensure_followed(headers: dict, users: dict) -> None:
    """Attribut followedUserId (senior suivi) des aidants et specialistes du fichier, s'il manque."""
    for name, u in users.items():
        followed = u.get("attributes", {}).get("followedUserId")
        if not followed:
            continue
        url = f"{KEYCLOAK}/admin/realms/wellnest/users?" + urllib.parse.urlencode({"username": name, "exact": "true"})
        with urllib.request.urlopen(urllib.request.Request(url, headers=headers)) as r:
            found = json.load(r)
        if not found or (found[0].get("attributes") or {}).get("followedUserId") == followed:
            continue
        current = found[0]
        current["attributes"] = {**(current.get("attributes") or {}), "followedUserId": followed}
        urllib.request.urlopen(urllib.request.Request(f"{KEYCLOAK}/admin/realms/wellnest/users/{current['id']}",
                                                      data=json.dumps(current).encode(), headers=headers, method="PUT"))
        print(f"Senior suivi enregistre pour {name}")


def ensure_followed_mapper(headers: dict) -> None:
    """Claim followed_user_id dans les jetons du front et du client gateway (Postman, Swagger) : un aidant ou un
    specialiste n'accede qu'au senior qu'il suit. Ajoute s'il manque (realm importe avant)."""
    base = f"{KEYCLOAK}/admin/realms/wellnest/clients"
    for client_id in ("wellnest-frontend", "gateway"):
        with urllib.request.urlopen(urllib.request.Request(f"{base}?clientId={client_id}", headers=headers)) as r:
            client = json.load(r)[0]
        models = f"{base}/{client['id']}/protocol-mappers/models"
        with urllib.request.urlopen(urllib.request.Request(models, headers=headers)) as r:
            if any(m["name"] == "followed-user-id" for m in json.load(r)):
                continue
        mapper = next(m for c in realm()["clients"] if c["clientId"] == client_id for m in c["protocolMappers"]
                      if m["name"] == "followed-user-id")
        urllib.request.urlopen(urllib.request.Request(models, data=json.dumps(mapper).encode(), headers=headers,
                                                      method="POST"))
        print(f"Claim followed_user_id ajoute aux jetons du client {client_id}")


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


def pick(rnd: random.Random, bounds: tuple[int, int]) -> int:
    return rnd.randint(*bounds)


# ---------- MS2 : activite ----------
def daily_steps(p: Profile, days: list[date], rnd: random.Random) -> list[int]:
    result = []
    for i, d in enumerate(days):
        weekend = d.weekday() >= 5
        steps = pick(rnd, p.weekend_steps if weekend else p.steps)
        if p.trend == "baisse" and i >= len(days) - 3:
            steps = round(steps * rnd.uniform(0.5, 0.65))         # l'alerte de mobilite a de quoi reagir
        elif p.trend == "progres":
            steps = round(steps * (0.45 + 0.55 * i / max(1, len(days) - 1)))
        elif p.trend == "irregulier" and not weekend and rnd.random() < 0.2:
            steps = round(steps * rnd.uniform(0.3, 0.5))          # jours « sans »
        result.append(steps)
    return result


def seed_activity(api: Api, p: Profile, days: list[date], rnd: random.Random):
    base = "/api/v1/activity"
    known = {s["date"] for s in api.get(f"{base}/daily", {"userId": api.user_id, "from": days[0], "to": days[-1]})}
    for d, steps in zip(days, daily_steps(p, days, rnd)):
        if d.isoformat() in known:
            continue
        api.post(f"{base}/daily", {"userId": api.user_id, "date": d.isoformat(), "steps": steps,
                                    "distanceMeters": round(steps * 0.62), "activeMinutes": steps // 110,
                                    "sedentaryMinutes": pick(rnd, p.sedentary), "source": "MANUAL"})

    goals = api.get(f"{base}/goals", {"userId": api.user_id, "activeOnly": "true"})
    for goal_type, target in (("DAILY_STEPS", p.goal_steps), ("SESSIONS_PER_WEEK", max(1, len(p.session_days)))):
        if not any(g["goalType"] == goal_type for g in goals):
            api.post(f"{base}/goals", {"userId": api.user_id, "goalType": goal_type, "targetValue": target,
                                        "startDate": days[0].isoformat(), "endDate": None, "active": True})

    # Moments assis d'une heure ou plus, l'apres-midi (rubrique « Mes moments assis trop longs »).
    if p.long_sits and not api.get(f"{base}/sedentary-periods", {"userId": api.user_id, "from": days[0], "to": days[-1]}):
        for d in sorted(rnd.sample(days[-7:], min(p.long_sits, 7))):
            minutes = rnd.choice([75, 90, 120, 150, 180])
            start = datetime.combine(d, time(14, 0))
            api.post(f"{base}/sedentary-periods", {"userId": api.user_id, "startTime": start.isoformat(),
                                                    "endTime": (start + timedelta(minutes=minutes)).isoformat(),
                                                    "durationMinutes": minutes})

    if not p.sessions or api.get(f"{base}/sessions", {"userId": api.user_id, "from": days[0], "to": days[-1]}):
        return
    types = {t["name"]: t["id"] for t in api.get(f"{base}/activity-types")}
    wanted = [n for n in p.sessions if n in types]
    count = 0
    for d in days:
        if d.weekday() in p.session_days and wanted:
            api.post(f"{base}/sessions", {"userId": api.user_id, "activityTypeId": types[wanted[count % len(wanted)]],
                                           "startTime": at(d, rnd.choice([9, 10, 17]), 0),
                                           "durationMinutes": rnd.choice(p.session_minutes),
                                           "perceivedEffort": rnd.choice(p.effort), "source": "MANUAL"})
            count += 1


# ---------- Hub d'activites (MS5) : proches et avis de seances ----------
# Fatima a deja son cercle (Karim, Leila, Amel), cree par DemoDataInitializer de MS5. Les autres retraite(e)s
# recoivent ici un ou deux proches, eux-memes retraite(e)s avec un compte ; Ridha et Tahar n'en ont pas.
# Les avis passent par le vrai chemin : seance et avis dans MS2, evenement Kafka activity.session-reviewed,
# puis hub de MS5 (« Vos proches ont aime » ; une activite aimee par deux proches devient une idee de sortie).
CIRCLES = {   # retraite(e) -> (proche, lien affiche, type de contact)
    "mongi.trabelsi": (("naima.chebbi", "Votre voisine, yoga du mardi", "NEIGHBOR"),
                       ("habib.jaziri", "Ami, club de marche", "FRIEND")),
    "saida.gharbi": (("zohra.belhaj", "Votre cousine", "FAMILY"),),
    "habib.jaziri": (("mongi.trabelsi", "Ami d'enfance", "FRIEND"),),
    "naima.chebbi": (("saida.gharbi", "Votre sœur", "FAMILY"),
                     ("tahar.ayari", "Ami, chorale du quartier", "FRIEND")),
    "zohra.belhaj": (("tahar.ayari", "Votre frère", "FAMILY"),),
}
CIRCLE_REVIEWS = {
    "aidant": (("Marche lente", 5, "Une belle promenade, à refaire ensemble le dimanche."),
               ("Gym douce sur chaise", 4, "Facile à suivre, même avec un genou fragile.")),
    "specialiste": (("Marche lente", 5, "Excellent pour le cœur et l'équilibre, sans risque."),
                    ("Exercices d'equilibre", 5, "Je le recommande pour prévenir les chutes.")),
    "naima.chebbi": (("Yoga doux", 5, "On respire, on s'étire : je dors mieux depuis."),
                     ("Marche lente", 5, "Notre tour du quartier du matin, toujours agréable.")),
    "mongi.trabelsi": (("Marche nordique", 5, "Les bâtons aident beaucoup, même dans les montées."),
                       ("Marche lente", 4, "Parfait pour les jours de repos.")),
    "zohra.belhaj": (("Exercices d'equilibre", 5, "Je me sens plus sûre de moi dans l'escalier."),
                     ("Gym douce sur chaise", 5, "Assise, sans peur de tomber : idéal pour moi.")),
    "habib.jaziri": (("Marche lente", 5, "Doucement mais chaque jour : ma rééducation avance."),
                     ("Exercices d'equilibre", 4, "Utile après mon opération de la hanche.")),
    "saida.gharbi": (("Gym douce sur chaise", 4, "Je m'y suis mise sans me fatiguer."),
                     ("Etirements", 5, "Dix minutes le matin et le dos va mieux.")),
    "tahar.ayari": (("Tai-chi", 5, "Le meilleur moment de la semaine pour me détendre."),
                    ("Marche active", 4, "Bon pour le cœur, à faire avant la chaleur.")),
}


def link_contact(owner_id: str, email: str, user_id: str) -> None:
    """Relie un contact (MS5) au compte Keycloak du proche : aucun ecran ne le fait encore pour un retraite."""
    sql = (f"update contact set linked_user_id = '{user_id}' where owner_id = '{owner_id}' "
           f"and lower(email) = '{email.lower()}' and active and linked_user_id is null")
    try:
        subprocess.run(["docker", "exec", "wellnest-postgres", "psql", "-U", "postgres", "-d", "ms5_db", "-qc", sql],
                       check=True, capture_output=True, timeout=30)
    except (OSError, subprocess.SubprocessError) as e:
        print(f"  ! contact {email} non relie ({e})")


def seed_circles() -> tuple[int, int]:
    users = {u["username"]: u for u in realm()["users"]}
    subjects = {name: subject(token_for(name)) for name in {r for c in CIRCLES.values() for r, _, _ in c}}
    created, errors = 0, 0
    for owner, relatives in CIRCLES.items():
        api = Api(token_for(owner), "")
        api.user_id = subject(api.token)
        known = {(c.get("email") or "").lower() for c in api.get("/api/contacts")}
        for relative, relation, kind in relatives:
            u = users[relative]
            email = u["email"].lower()
            if email not in known:
                api.post("/api/contacts", {"firstName": u["firstName"], "lastName": u["lastName"],
                                           "relationLabel": relation, "contactType": kind, "caregiver": False,
                                           "phone": f"+2162{sum(map(ord, relative)) * 7919 % 10_000_000:07d}", "email": email})
                print(f"  {owner} : proche {u['firstName']} ({relation})")
            link_contact(api.user_id, email, subjects[relative])
        created, errors = created + api.created, errors + api.errors
    return created, errors


def seed_circle_reviews(days: list[date]) -> tuple[int, int]:
    base, created, errors = "/api/v1/activity", 0, 0
    for username, reviews in CIRCLE_REVIEWS.items():
        try:
            token = token_for(username)
        except (urllib.error.URLError, StopIteration, KeyError) as e:
            print(f"! Jeton impossible pour '{username}' ({e}) : avis sautes")
            errors += 1
            continue
        api = Api(token, subject(token))
        sessions = api.get(f"{base}/sessions", {"userId": api.user_id, "from": days[0], "to": days[-1]}) or []
        reviewed = {s["activityTypeName"] for s in sessions if s.get("feedbackRating")}
        types = {t["name"]: t["id"] for t in api.get(f"{base}/activity-types")}
        for n, (activity, rating, comment) in enumerate(reviews):
            if activity in reviewed or activity not in types:
                continue
            session = api.post(f"{base}/sessions", {
                "userId": api.user_id, "activityTypeId": types[activity],
                "startTime": at(days[-1 - 2 * n], 10), "durationMinutes": 30, "perceivedEffort": 3, "source": "MANUAL"})
            if session and api.put(f"{base}/sessions/{session['id']}/feedback",
                                   {"rating": rating, "comment": comment, "recommended": True}):
                print(f"  {username} : « {activity} » note {rating}/5")
        created, errors = created + api.created, errors + api.errors
    return created, errors


def seed_hub(days: list[date]) -> tuple[int, int]:
    print("\nProches et avis de seances (MS5 ; avis : MS2 -> Kafka -> hub de MS5)")
    c1, e1 = seed_circles()
    c2, e2 = seed_circle_reviews(days)
    return c1 + c2, e1 + e2


# ---------- MS4 : sommeil et bien-etre ----------
def seed_sleep(api: Api, p: Profile, days: list[date], rnd: random.Random):
    base = "/api/v1/sleep-wellness"
    page = {"from": days[0], "to": days[-1], "size": 100}
    nights = {n["sleepDate"] for n in api.get(f"{base}/sleep-records", page, True)["content"]}
    moods = {m["recordedAt"][:10] for m in api.get(f"{base}/mood-entries", page, True)["content"]}
    stress = {s["recordedAt"][:10] for s in api.get(f"{base}/stress-entries", page, True)["content"]}
    for i, d in enumerate(days):
        if d.isoformat() not in nights:
            bed_day = d if p.bedtime[0] < 12 else d - timedelta(days=1)   # coucher apres minuit : le jour meme
            bed = datetime.combine(bed_day, time(*p.bedtime)) + timedelta(minutes=rnd.randint(-25, 40))
            wake = datetime.combine(d, time(*p.wakeup)) + timedelta(minutes=rnd.randint(-20, 35))
            api.post(f"{base}/sleep-records", {"bedtime": bed.isoformat(), "wakeupTime": wake.isoformat(),
                                               "sleepQuality": rnd.choice(p.sleep_quality),
                                               "nightWakings": rnd.choice(p.wakings), "notes": None}, True)
        recent = i >= len(days) - 14
        if recent and d.isoformat() not in moods:
            api.post(f"{base}/mood-entries", {"moodLevel": rnd.choice(p.moods), "recordedAt": at(d, 9, 15)}, True)
        if recent and d.isoformat() not in stress:
            api.post(f"{base}/stress-entries", {"stressLevel": rnd.choice(p.stress), "recordedAt": at(d, 9, 16)}, True)

    if p.relax and not api.get(f"{base}/wellness-activities", page, True)["content"]:
        for k in range(4):
            kind, minutes = p.relax[k % len(p.relax)]
            api.post(f"{base}/wellness-activities", {"activityType": kind, "durationMinutes": minutes,
                                                     "activityDate": at(days[-1 - k * 2], 21, 0)}, True)


# ---------- MS1 : repas et eau ----------
def seed_nutrition(api: Api, p: Profile, days: list[date], rnd: random.Random):
    base = "/api/nutrition"
    meals = {m["date"] for m in api.get(f"{base}/meals", {"userId": api.user_id})}
    water = {w["date"] for w in api.get(f"{base}/water", {"userId": api.user_id})}
    for d in days[-14:]:                                          # 14 derniers jours : assez pour « Vos plats habituels »
        if d.isoformat() in meals:
            continue
        menu = [("PETIT_DEJEUNER", rnd.sample(BREAKFASTS, 2)), ("DEJEUNER", [rnd.choice(LUNCHES), rnd.choice(FRUITS)])]
        if rnd.random() >= p.skip_dinner:
            menu.append(("DINER", [rnd.choice(DINNERS)]))
        for meal_type, foods in menu:
            names = [f[0] for f in foods]
            nom = names[0] if len(names) == 1 else f"{names[0]} et {names[1][0].lower() + names[1][1:]}"
            api.post(f"{base}/meals", {"utilisateurId": api.user_id, "nom": nom, "type": meal_type, "date": d.isoformat(),
                                       "aliments": [{"nom": n, "quantite": round(100 * p.portion),
                                                     "calories": round(k * p.portion)} for n, k in foods]})
    for d in days:                                                # l'eau sur toute la periode : MS7 en tire une habitude
        if d.isoformat() not in water:
            for _ in range(pick(rnd, p.glasses)):
                api.post(f"{base}/water", {"utilisateurId": api.user_id, "quantiteEau": 250, "date": d.isoformat()})


# ---------- MS3 : dossier de sante ----------
def seed_health(api: Api, p: Profile, days: list[date], rnd: random.Random):
    if p.health is None:
        return
    h, base = p.health, "/api/health"
    profile = api.get_or_none(f"{base}/profiles/user/{api.user_id}")
    if profile is None:
        profile = api.post(f"{base}/profiles", {"userId": api.user_id, "antecedents": h.antecedents})
        if profile is None:
            return
    elif profile.get("measurements"):
        return                                                    # dossier deja rempli : on n'y touche pas
    params = {"profileId": profile["id"]}
    for name in h.allergies:
        api.post(f"{base}/allergies", {"name": name}, params=params)
    for name, dosage in h.treatments:
        api.post(f"{base}/treatments", {"name": name, "dosage": dosage,
                                        "startDate": (days[0] - timedelta(days=200)).isoformat(), "endDate": None},
                 params=params)
    for d in days[::7]:
        api.post(f"{base}/measurements", {"type": "BLOOD_PRESSURE", "value": round(h.tension + rnd.uniform(-0.4, 0.4), 1),
                                          "unit": "cmHg", "timestamp": at(d, 8, 30), "source": "MANUAL"}, params=params)
        api.post(f"{base}/measurements", {"type": "WEIGHT", "value": round(h.weight + rnd.uniform(-0.5, 0.5), 1),
                                          "unit": "kg", "timestamp": at(d, 8, 0), "source": "MANUAL"}, params=params)
        if h.glycemia:
            api.post(f"{base}/measurements", {"type": "GLYCEMIA", "value": round(h.glycemia + rnd.uniform(-0.1, 0.1), 2),
                                              "unit": "g/L", "timestamp": at(d, 7, 45), "source": "MANUAL"}, params=params)
    if h.appointment:
        in_days, hour, doctor, reason = h.appointment
        api.post(f"{base}/appointments", {"dateTime": at(days[-1] + timedelta(days=1 + in_days), hour),
                                          "doctorName": doctor, "reason": reason}, params=params)


# ---------- MS7 ----------
def start_ai_sync():
    """Fait relire les donnees par MS7 (collecte et analyse), avec le compte admin du realm."""
    try:
        req = urllib.request.Request(f"{GATEWAY}/api/v1/ai/sync", method="POST",
                                     headers={"Authorization": f"Bearer {token_for('admin.wellnest')}"})
        with urllib.request.urlopen(req, timeout=20) as r:
            print(f"Collecte MS7 lancee (job {json.load(r).get('id')}) : les analyses seront pretes dans quelques secondes.")
    except urllib.error.URLError as e:
        print(f"MS7 injoignable ({e}) : la collecte se fera a la prochaine synchronisation (chaque nuit).")


def seed_user(username: str, p: Profile, days: list[date]) -> tuple[int, int]:
    try:
        token = token_for(username)
    except (urllib.error.URLError, StopIteration, KeyError) as e:
        print(f"! Jeton impossible pour '{username}' ({e}) : compte saute")
        return 0, 1
    api = Api(token, subject(token))
    rnd = random.Random(username)                                 # memes valeurs a chaque lancement
    print(f"\n{username} ({api.user_id}) : {p.summary}")
    section("Activite (MS2) : pas, objectifs, seances", seed_activity, api, p, days, rnd)
    section("Sommeil et humeur (MS4) : nuits, humeurs, stress, detente", seed_sleep, api, p, days, rnd)
    section("Repas (14 jours) et eau (MS1)", seed_nutrition, api, p, days, rnd)
    section("Dossier de sante (MS3) : antecedents, traitements, mesures, rendez-vous", seed_health, api, p, days, rnd)
    print(f"  {api.created} saisies creees, {api.errors} refusees.")
    return api.created, api.errors


def main():
    parser = argparse.ArgumentParser(description="Donnees de demonstration WellNest : un profil par retraite(e)")
    parser.add_argument("--user", default="all", help=f"un compte ({', '.join(PROFILES)}) ou all (defaut)")
    parser.add_argument("--days", type=int, default=28, help="nombre de jours jusqu'a hier (defaut : 28)")
    parser.add_argument("--list", action="store_true", help="afficher les profils sans rien envoyer")
    parser.add_argument("--circle", action="store_true",
                        help="seulement les proches et leurs avis de seances (hub d'activites de MS5)")
    args = parser.parse_args()

    yesterday = date.today() - timedelta(days=1)
    days = [yesterday - timedelta(days=n) for n in range(args.days - 1, -1, -1)]
    if args.circle:
        ensure_accounts(sorted(set(CIRCLES) | {r for c in CIRCLES.values() for r, _, _ in c}))
        created, errors = seed_hub(days)
        print(f"Termine : {created} saisies creees, {errors} refusees.")
        return
    if args.list:
        for name, p in PROFILES.items():
            print(f"{name:<16} {p.summary}")
        return
    names = list(PROFILES) if args.user == "all" else [args.user]
    if any(n not in PROFILES for n in names):
        sys.exit(f"Compte inconnu : {args.user}. Comptes : {', '.join(PROFILES)}")
    try:
        ensure_accounts(names)
    except (urllib.error.URLError, StopIteration, KeyError) as e:
        sys.exit(f"Keycloak injoignable sur 8180 ({e})")

    print(f"Du {days[0]} au {days[-1]}, {len(names)} compte(s)")
    totals = [seed_user(n, PROFILES[n], days) for n in names]
    if args.user == "all":
        totals.append(seed_hub(days))
    print(f"\nTermine : {sum(t[0] for t in totals)} saisies creees, {sum(t[1] for t in totals)} refusees.")
    start_ai_sync()


if __name__ == "__main__":
    main()
