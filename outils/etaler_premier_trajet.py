"""Raccourcit le premier trajet (pôle Nord → 1er arrêt) à MINUTES minutes et répartit
le temps gagné sur toute la suite de la tournée : le décollage et le retour au pôle Nord
ne bougent pas, tout ce qui est entre les deux est étiré proportionnellement.

Usage : python3 outils/etaler_premier_trajet.py fichier.json [autres.json ...]
Le script est idempotent : si le premier trajet dure déjà MINUTES minutes, rien ne change.
"""
import json
import sys

MINUTES = 9


def transformeur(route):
    dest = route["destinations"]
    t0 = dest[0]["departure"]          # décollage
    a1 = dest[1]["arrival"]            # arrivée au 1er arrêt (données Google)
    fin = dest[-1]["arrival"]          # retour au pôle Nord
    a1n = t0 + MINUTES * 60000
    if a1 == a1n:
        return None

    def f(t):
        if not isinstance(t, (int, float)) or t <= t0 or t > fin:
            return t
        if t < a1:                     # pendant l'ancien premier trajet : compressé
            v = t0 + (t - t0) * (a1n - t0) / (a1 - t0)
        else:                          # reste de la tournée : étiré
            v = a1n + (t - a1) * (fin - a1n) / (fin - a1)
        return int(round(v / 1000.0)) * 1000
    return f


for chemin in sys.argv[1:]:
    route = json.load(open(chemin, encoding="utf-8"))
    f = transformeur(route)
    if f is None:
        print(chemin, ": déjà fait")
        continue
    for d in route["destinations"]:
        d["arrival"], d["departure"] = f(d["arrival"]), f(d["departure"])
    for cle in ("stream", "notificationStream"):
        for s in route.get(cle) or []:
            if "timestamp" in s:
                s["timestamp"] = f(s["timestamp"])
    json.dump(route, open(chemin, "w", encoding="utf-8"), ensure_ascii=False, separators=(",", ":"))
    print(chemin, ": ok")
