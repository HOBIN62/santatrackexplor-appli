"""Flux du suivi Android en français + photos de Noël des escales."""
import json, random, sys
ROUTE = "/home/claude/ste/app/tracker/src/main/res/raw/santa_route.json"
d = json.load(open(ROUTE))
villes = json.load(open("/home/claude/ste/app/outils/photos/villes.json"))
photos = json.load(open(sys.argv[1]))
anecdotes = json.load(open("/home/claude/plesk/data/anecdotes.json"))

# 1. photos
cle = {v["id"]: v["key"] for v in villes}
n = 0
for x in d["destinations"]:
    ph = photos.get(cle.get(x["id"], ""))
    det = x.setdefault("details", {})
    det.pop("panoramio", None)
    if ph:
        det["photos"] = [{"url": p["url"], "attributionHtml": p["attributionHtml"]} for p in ph[:3]]
        n += 1
print("photos :", n, "/", len(d["destinations"]))

# 2. messages
GENERAUX = [
    "Ho ho ho ! Tout se passe à merveille ce soir.",
    "Les rennes sont en pleine forme, Rodolphe ouvre la voie !",
    "Petite pause chocolat chaud… et c'est reparti !",
    "Le traîneau est encore bien rempli, il reste beaucoup de cadeaux à livrer.",
    "N'oubliez pas : il faut dormir pour que je puisse passer !",
    "Merci pour les biscuits et le verre de lait, c'était délicieux.",
    "Les lutins vérifient la liste une dernière fois.",
    "Quel beau ciel étoilé ce soir !",
    "Tornade vient de faire une pirouette, il est très content.",
    "Je viens d'éviter un vol d'oies sauvages, ouf !",
    "Mère Noël m'a envoyé un message : tout va bien au pôle Nord.",
    "Il fait un peu froid là-haut, heureusement j'ai mon gros manteau.",
    "Encore une cheminée un peu étroite… mais je suis passé !",
    "Les carottes pour les rennes sont très appréciées, merci !",
    "Je vois de jolies décorations partout, bravo à tous !",
    "Comète et Cupidon font la course, je les surveille.",
    "Les clochettes du traîneau sonnent dans la nuit.",
    "Un lutin me rappelle de bien vérifier les adresses.",
    "Ce soir, chaque enfant compte. Je n'oublie personne !",
    "J'ai repéré un sapin magnifiquement illuminé en passant.",
    "Les rennes ont mérité une poignée de lichen bien frais.",
    "Petit coup de vent, accrochez-vous les cadeaux !",
    "Je fais un petit coucou aux étoiles filantes.",
    "Ma hotte est magique : elle ne se vide jamais trop vite.",
    "Danseur et Fringant réclament une chanson de Noël.",
]
AVEC_VILLE = [
    "Bonjour {v} ! Les cadeaux arrivent.",
    "Je survole {v}, quelle jolie ville !",
    "{v}, préparez vos chaussettes, j'arrive !",
    "Les enfants de {v} sont bien sages cette année.",
    "Joyeux Noël à tous les habitants de {v} !",
    "Petite halte à {v} pour déposer des cadeaux.",
    "Les rennes adorent l'air de {v}.",
]
rnd = random.Random(2026)
dests = sorted(d["destinations"], key=lambda x: x["departure"] or 0)
def ville_a(t):
    best = None
    for x in dests:
        if x["arrival"] and x["arrival"] <= t: best = x
    return best
g = AVEC_VILLE[:]; rnd.shuffle(g)
gen = GENERAUX[:]; rnd.shuffle(gen)
an = anecdotes[:]; rnd.shuffle(an)
ig = ia = iv = 0
for x in d["stream"]:
    if "status" in x:
        v = ville_a(x["timestamp"])
        if v and v["id"] not in ("takeoff", "landing") and (ig + iv) % 3 == 0:
            x["status"] = AVEC_VILLE[iv % len(AVEC_VILLE)].format(v=v["city"]); iv += 1
        else:
            x["status"] = gen[ig % len(gen)]; ig += 1
    elif "didyouknow" in x:
        x["didyouknow"] = an[ia % len(an)]; ia += 1
d["notificationStream"] = [
    {"timestamp": d["notificationStream"][0]["timestamp"], "status": "Le père Noël vous fait un coucou !"},
    {"timestamp": d["notificationStream"][1]["timestamp"], "didyouknow": an[0]},
    {"timestamp": d["notificationStream"][2]["timestamp"], "status": "Le traîneau file à toute vitesse vers la prochaine étape !"},
]
json.dump(d, open(ROUTE, "w"), ensure_ascii=False, separators=(",", ":"))
st = [x.get("status") or x.get("didyouknow") for x in d["stream"] if "status" in x or "didyouknow" in x]
print(len(st), len(set(st)), st[:6])
