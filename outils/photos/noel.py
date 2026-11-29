"""Cherche sur Wikimedia Commons des photos de Noël (ou d'hiver) pour chaque escale.

Sortie : photos.json (format data/photos.json du site), rapport.json, planches/*.jpg
"""
import json, math, re, sys, time, io, os, html, concurrent.futures as cf
import urllib.parse, urllib.request

API = "https://commons.wikimedia.org/w/api.php"
UA = "SantaTrackExplor/1.0 (photos de Noel; https://test.generationcineado.fr)"
LARGEUR = 1280

NOEL = r"christmas|xmas|x-mas|no[eë]l|weihnacht|advent|navidad|natal\b|natale|kerst|\bjul\b|julmarknad|joulu|bo[zż]e narodzenie|rождеств|рождеств|vánoc|karácsony|crăciun|christkind|nativity|creche|crèche|pesebre|presepe|santa claus|father christmas|père noël|christmas tree|sapin|tannenbaum|árbol de navidad|christmas market|marché de noël|weihnachtsmarkt|christmas lights|illuminations? de noël|festive lights|new year tree|ёлка|novogodn|nouvel an|new year|hogmanay|hanukkah|diwali|lantern festival"
HIVER = r"winter|hiver|invierno|inverno|snow|neige|nieve|neve|schnee|frost|\bice\b|glace|frozen|snowfall|blizzard|зима|снег"
NUIT = r"night|nuit|noche|notte|nacht|illuminat|lights|lumi[eè]res|evening|dusk|blue hour"
ETE = r"beach|plage|playa|praia|spiaggia|strand|bikini|swim|bath(?:ing|er)|sunbath|bronz|summer|été\b|verano|sommer|estate\b|pool|piscine|surf|nud|naked|topless|underwear|lingerie|sunbed|tanning|sauna|thong|swimsuit|maillot|kite ?surf"
INTERDIT = r"satellite|\bISS\b|nasa|astronaut|from space|landsat|sentinel-2|aerial|discarded|after christmas|disposal|abandoned|recycl|garbage|trash|waste|\.svg|\.gif|\.tif|logo|map\b|carte|plan\b|flag|drapeau|coat of arms|blason|stamp|timbre|poster|affiche|postcard|carte postale|drawing|dessin|painting|peinture|illustration|card\b|diagram|screenshot|book|livre|page \d|document|seal|sceau|portrait|selfie|mugshot|grave|cemetery|cimeti|funeral|accident|fire\b|incendie|protest|manifest|war\b|guerre|ruins|military|soldier|police|weapon|church interior|interior|food|plat\b|dish\b|menu"

import requests
SESSION = requests.Session()
SESSION.headers["User-Agent"] = UA

import threading
_verrou = threading.Lock(); _dernier = [0.0]

def attendre(pause=0.7):
    with _verrou:
        t = time.time(); d = _dernier[0] + pause - t
        if d > 0: time.sleep(d)
        _dernier[0] = time.time()

CAT_INTERDIT = r"satellite|images from space|ISS expedition|aerial photographs|christmas tree disposal|discarded christmas|drawings|paintings|maps of|illustrations|posters|postcards|stamps|logos|interiors|\bfood|portraits|nude|swimwear|black and white|monochrome|scans|historical images|\b1[89]\d\ds\b"

def appel(params, essais=8):
    params = dict(params, action="query", format="json", formatversion="2", maxlag="5")
    for k in range(essais):
        try:
            attendre()
            r = SESSION.get(API, params=params, timeout=30)
            if r.status_code == 429:
                pause = int(r.headers.get("Retry-After", "0") or 0) or 30 * (k + 1)
                print("  trop de requêtes, pause", pause, "s", file=sys.stderr, flush=True)
                time.sleep(min(pause, 180)); continue
            try:
                j = r.json()
            except ValueError:
                print("  réponse non JSON", r.status_code, r.text[:300].replace("\n", " "), file=sys.stderr, flush=True)
                time.sleep(3 + k * 3); continue
            if "error" in j:
                if j["error"].get("code") == "maxlag":
                    time.sleep(3 + k * 3); continue
                print("  erreur API", j["error"], file=sys.stderr, flush=True)
                return {}
            return j
        except Exception as e:
            print("  erreur réseau :", type(e).__name__, str(e)[:200], file=sys.stderr, flush=True)
            time.sleep(2 + k * 3)
    return {}

II = {"prop": "imageinfo", "iiprop": "url|size|mime|extmetadata", "iiurlwidth": str(LARGEUR),
      "iiextmetadatafilter": "Artist|LicenseShortName|ImageDescription|DateTimeOriginal|Categories|GPSLatitude|GPSLongitude|Restrictions"}

def pages(j):
    return (j.get("query") or {}).get("pages") or []

def km(a, b, c, d):
    r = math.pi / 180
    x = math.sin((c - a) * r / 2) ** 2 + math.cos(a * r) * math.cos(c * r) * math.sin((d - b) * r / 2) ** 2
    return 12742 * math.asin(min(1, math.sqrt(x)))

def texte(v):
    return html.unescape(re.sub(r"<[^>]+>", " ", str(v or ""))).strip()

def avec_infos(titres):
    """imageinfo par petits lots (l'API n'en renvoie qu'une partie à la fois)."""
    res = []
    for i in range(0, len(titres), 10):
        lot = titres[i:i + 10]
        params = dict(II, titles="|".join(lot))
        par_titre = {}
        for _ in range(6):
            j = appel(params)
            for p in pages(j):
                if p.get("imageinfo"): par_titre[p["title"]] = p
            cont = j.get("continue")
            if not cont: break
            params = dict(params, **cont)
        res += [par_titre[t] for t in lot if t in par_titre]
    return res

def depuis_categorie(cat):
    j = appel({"list": "categorymembers", "cmtitle": "Category:" + cat, "cmtype": "file", "cmlimit": "24"})
    return avec_infos([m["title"] for m in (j.get("query") or {}).get("categorymembers") or []])

def depuis_recherche(q, n=24):
    j = appel({"list": "search", "srsearch": q, "srnamespace": "6", "srlimit": str(n), "srprop": ""})
    return avec_infos([m["title"] for m in (j.get("query") or {}).get("search") or []])

CATS = [("Christmas in {n}", "cat-noel"), ("Christmas markets in {n}", "cat-noel"), ("Christmas market in {n}", "cat-noel"),
        ("Christmas decorations in {n}", "cat-noel"), ("Christmas trees in {n}", "cat-noel"), ("Christmas lights in {n}", "cat-noel"),
        ("Christmas illuminations in {n}", "cat-noel"), ("Winter in {n}", "cat-hiver"), ("{n} in winter", "cat-hiver"), ("Snow in {n}", "cat-hiver")]

def categories_existantes(noms):
    titres = {}
    for n in noms:
        for modele, src in CATS:
            titres["Category:" + modele.format(n=n)] = src
    j = appel({"prop": "categoryinfo", "titles": "|".join(titres)})
    ok = []
    for p in pages(j):
        ci = p.get("categoryinfo") or {}
        if not p.get("missing") and ci.get("files", 0) + ci.get("subcats", 0) > 0:
            ok.append((p["title"][9:], titres.get(p["title"], "cat-noel"), ci))
    return ok

def categories_cherchees(court):
    """Catégories « Christmas … » qui contiennent le nom de la ville (ex. Christmas in New York City)."""
    j = appel({"list": "search", "srsearch": f'intitle:"{court}" intitle:Christmas', "srnamespace": "14", "srlimit": "8", "srprop": ""})
    res = []
    for m in (j.get("query") or {}).get("search") or []:
        t = m["title"][9:]
        if re.search(r"christmas", t, re.I) and re.search(re.escape(court), t, re.I) and not re.search(r"\b1[89]\d\d\b|cards?|stamps?|paintings?", t, re.I):
            res.append(t)
    return res[:4]

def categorie_large(nom, src):
    """Noël dans un État ou un pays : fichiers, sinon quelques sous-catégories."""
    lots = []
    for modele in ("Christmas in {n}", "Christmas decorations in {n}", "Christmas trees in {n}", "Christmas markets in {n}"):
        cat = modele.format(n=nom)
        lots += [(p, src) for p in depuis_categorie(cat)]
        if len(lots) >= 8: return lots
    j = appel({"list": "categorymembers", "cmtitle": "Category:Christmas in " + nom, "cmtype": "subcat", "cmlimit": "6"})
    for sc in ((j.get("query") or {}).get("categorymembers") or [])[:3]:
        if not re.search(r"\b1[89]\d\d\b|cards?|stamps?|paintings?|church|nativity scenes", sc["title"], re.I):
            lots += [(p, src) for p in depuis_categorie(sc["title"][9:])]
    return lots

PAYS = {"USA": "the United States", "United States": "the United States", "UK": "the United Kingdom",
        "United Kingdom": "the United Kingdom", "Netherlands": "the Netherlands", "Philippines": "the Philippines",
        "Burma (Myanmar)": "Myanmar", "Czech Republic": "the Czech Republic", "Dominican Republic": "the Dominican Republic",
        "Bahamas": "the Bahamas", "Democratic Republic of the Congo": "the Democratic Republic of the Congo",
        "Central African Republic": "the Central African Republic", "United Arab Emirates": "the United Arab Emirates"}

def candidats(v):
    c = v["city"]
    court = re.split(r"[(/]", c)[0].strip()
    noms = [c] if court == c else [c, court]
    lots = []
    deja = set()
    for cat, src, ci in categories_existantes(noms):
        deja.add(cat)
        lots += [(p, src) for p in depuis_categorie(cat)]
        if ci.get("files", 0) < 5 and ci.get("subcats", 0):
            j = appel({"list": "categorymembers", "cmtitle": "Category:" + cat, "cmtype": "subcat", "cmlimit": "3"})
            for sc in ((j.get("query") or {}).get("categorymembers") or [])[:2]:
                lots += [(p, src) for p in depuis_categorie(sc["title"][9:])]
    nb = lambda: sum(1 for p, s in lots if "noel" in s and evaluer(v, p, s))
    if nb() < 6:
        for cat in categories_cherchees(court):
            if cat not in deja:
                lots += [(p, "cat-noel") for p in depuis_categorie(cat)]
    if nb() < 6:
        q = f'"{court}" (christmas OR xmas OR noël OR weihnachten OR navidad OR natal OR natale OR kerst OR "new year")'
        lots += [(p, "rech-noel") for p in depuis_recherche(q)]
    if nb() < 6:
        lots += [(p, "rech-hiver") for p in depuis_recherche(f'"{court}" (winter OR snow OR hiver OR neige)', 30)]
    if nb() < 3:   # repli : Noël dans l'État (USA, Australie…) puis dans le pays
        parts = [x.strip() for x in v["region"].split(",") if x.strip()]
        if len(parts) >= 2:
            lots += categorie_large(parts[0], "pays")
        if parts and sum(1 for p, s in lots if s == "pays" and evaluer(v, p, s)) < 6:
            lots += categorie_large(PAYS.get(parts[-1], parts[-1]), "pays")
    return lots

DEBUG = []
def _rejet(n):
    if DEBUG: DEBUG[-1].append(n)
    return None

def evaluer(v, p, src):
    ii = (p.get("imageinfo") or [None])[0]
    if not ii or ii.get("mime") != "image/jpeg": return _rejet(1)
    url = ii.get("thumburl") or ""
    if not re.match(r"https://(upload|thumb)\.wikimedia\.org/", url): return _rejet(2)
    w, h = ii.get("width") or 0, ii.get("height") or 0
    if w < 900 or h < 500: return _rejet(3)
    ratio = w / h
    if ratio < 1.15 or ratio > 2.4: return _rejet(4)          # paysage seulement
    m = ii.get("extmetadata") or {}
    lic = texte((m.get("LicenseShortName") or {}).get("value"))
    if not lic or re.search(r"non[- ]?free|fair use", lic, re.I): return _rejet(5)
    if texte((m.get("Restrictions") or {}).get("value")): return _rejet(6)
    titre = p.get("title", "")
    cats = texte((m.get("Categories") or {}).get("value"))
    desc = texte((m.get("ImageDescription") or {}).get("value"))[:600]
    tout = f"{titre} | {cats} | {desc}"
    nom = re.escape(re.split(r"[(/]", v["city"])[0].strip())
    sans_nom = re.sub(nom, " ", tout, flags=re.I)        # « Bikini » est une île, pas un maillot
    if re.search(ETE, sans_nom, re.I): return _rejet(7)
    if re.search(INTERDIT, titre, re.I): return _rejet(8)
    if re.search(CAT_INTERDIT, cats, re.I): return _rejet(9)
    # au bon endroit ?
    dist = None
    try:
        la = float(texte((m.get("GPSLatitude") or {}).get("value"))); lo = float(texte((m.get("GPSLongitude") or {}).get("value")))
        dist = km(v["lat"], v["lng"], la, lo)
    except ValueError:
        pass
    if dist is not None and dist > 60 and src != "pays": return _rejet(10)
    if src == "pays": dist = None
    if src.startswith("rech") and dist is None: return _rejet(11)   # recherche libre : il faut une photo géolocalisée
    score = 0
    noel = bool(re.search(NOEL, tout, re.I))
    hiver = bool(re.search(HIVER, tout, re.I))
    nuit = bool(re.search(NUIT, tout, re.I))
    if src == "cat-noel": score += 120
    if noel: score += 100
    if src == "cat-hiver": score += 40
    if hiver: score += 45
    if nuit: score += 15
    if src == "pays":
        if not noel: return _rejet(12)
        score -= 150                       # toujours après les photos de la ville
    if not (noel or hiver or src == "cat-noel" or src == "cat-hiver"): return _rejet(13)
    if dist is not None: score += 10
    an = re.search(r"(19|20)\d\d", texte((m.get("DateTimeOriginal") or {}).get("value")))
    if an and int(an.group(0)) >= 2008: score += 10
    if an and int(an.group(0)) < 1990: score -= 40
    score += min(w, 4000) / 400
    genre = "pays" if src == "pays" else ("noel" if (noel or src == "cat-noel") else "hiver")
    artiste = re.sub(r"\s+", " ", texte((m.get("Artist") or {}).get("value")))[:60] or "Wikimedia Commons"
    page = ii.get("descriptionurl") or ("https://commons.wikimedia.org/wiki/" + urllib.parse.quote(titre))
    label = f"Photo : {artiste} ({lic})"
    return {"score": score, "genre": genre, "titre": titre, "url": url,
            "attributionHtml": f'<a href="{html.escape(page, quote=True)}">{html.escape(label, quote=True)}</a>'}

_deco = []
def DECO():
    """Photos de décorations de Noël (sans lieu précis), pour les escales sans rien d'autre."""
    with _verrou_deco:
        if not _deco:
            fictive = {"city": "zzzz", "region": "", "lat": 0, "lng": 0}
            for cat in ("Christmas ornaments", "Christmas baubles", "Christmas lights", "Christmas stars"):
                for p in depuis_categorie(cat):
                    e = evaluer(fictive, p, "pays")
                    if e: _deco.append(e)
            _deco.sort(key=lambda e: -e["score"])
            del _deco[24:]
        return list(_deco)
_verrou_deco = threading.Lock()

def pour_ville(v):
    vus, bons = set(), []
    for p, src in candidats(v):
        t = p.get("title")
        if t in vus: continue
        vus.add(t)
        if DEBUG and DEBUG[0] == "on":
            ii0 = (p.get("imageinfo") or [{}])[0]
            DEBUG.append([t[:50], src, ii0.get("mime"), (ii0.get("thumburl") or "")[:45]])
        e = evaluer(v, p, src)
        if e: bons.append(e)
    bons.sort(key=lambda e: -e["score"])
    # au plus 3 photos ; pas de photo « nuit » seule si on a mieux
    ville = [e for e in bons if e["genre"] != "pays"][:3]
    if ville: return v, ville
    pays = [e for e in bons if e["genre"] == "pays"][:10]
    if pays: return v, pays
    return v, [dict(e, genre="deco") for e in DECO()]   # la fusion choisira pour varier

def chercher(entree, sortie, part):
    k, n = map(int, part.split("/"))
    villes = json.load(open(entree))[k - 1::n]
    os.makedirs(sortie, exist_ok=True)
    res = {}
    with cf.ThreadPoolExecutor(1) as ex:
        for i, (v, choix) in enumerate(ex.map(pour_ville, villes)):
            res[v["id"]] = choix
            print(i, v["city"], [c["genre"] for c in choix], flush=True)
    json.dump(res, open(f"{sortie}/partie-{k}.json", "w"), ensure_ascii=False)

def fusion(entree, dossier, sortie):
    villes = json.load(open(entree))
    res = {}
    for f in os.listdir(dossier):
        if f.startswith("partie-"): res.update(json.load(open(os.path.join(dossier, f))))
    os.makedirs(sortie, exist_ok=True)
    # photos de repli (Noël dans le pays) : chaque ville en prend une différente si possible
    utilisees = {}
    for v in villes:
        choix = res.get(v["id"], [])
        if choix and choix[0]["genre"] in ("pays", "deco"):
            choix.sort(key=lambda e: (utilisees.get(e["titre"], 0), -e["score"]))
            res[v["id"]] = choix[:1]
            utilisees[choix[0]["titre"]] = utilisees.get(choix[0]["titre"], 0) + 1
    photos, rapport = {}, []
    for v in villes:
        choix = res.get(v["id"], [])
        if choix:
            photos[v["key"]] = [{"url": c["url"], "attributionHtml": c["attributionHtml"], "page": c["titre"]} for c in choix]
        rapport.append({"id": v["id"], "ville": v["city_fr"], "genres": [c["genre"] for c in choix],
                        "titres": [c["titre"] for c in choix], "urls": [c["url"] for c in choix]})
    json.dump(photos, open(f"{sortie}/photos.json", "w"), ensure_ascii=False, separators=(",", ":"))
    json.dump(rapport, open(f"{sortie}/rapport.json", "w"), ensure_ascii=False, indent=1)
    planches(rapport, sortie)
    g = [r["genres"][0] if r["genres"] else "aucune" for r in rapport]
    print({k: g.count(k) for k in set(g)})

def planches(rapport, sortie):
    from PIL import Image, ImageDraw, ImageFont
    try: f = ImageFont.truetype("DejaVuSans.ttf", 13)
    except Exception: f = ImageFont.load_default()
    W, H, COL, PAR = 240, 150, 6, 48
    couleurs = {"noel": (200, 30, 40), "hiver": (40, 110, 200), "pays": (30, 140, 60), "deco": (200, 140, 0), "aucune": (90, 90, 90)}
    def vignette(url):
        u = url
        for k in range(4):
            try:
                time.sleep(0.4)
                return Image.open(io.BytesIO(SESSION.get(u, timeout=30).content)).convert("RGB")
            except Exception:
                time.sleep(10 * (k + 1))
        return None
    for n in range(0, len(rapport), PAR):
        lot = rapport[n:n + PAR]
        lignes = math.ceil(len(lot) / COL)
        img = Image.new("RGB", (COL * W, lignes * (H + 22)), "white")
        d = ImageDraw.Draw(img)
        ims = [vignette(r["urls"][0]) if r["urls"] else None for r in lot]
        for i, (r, im) in enumerate(zip(lot, ims)):
            x, y = (i % COL) * W, (i // COL) * (H + 22)
            if im:
                im = im.resize((W, int(im.height * W / im.width)))
                img.paste(im.crop((0, 0, W, min(H, im.height))), (x, y + 22))
            g = r["genres"][0] if r["genres"] else "aucune"
            d.rectangle([x, y, x + W - 1, y + 21], fill=couleurs[g])
            d.text((x + 4, y + 3), f"{n + i + 1}. {r['ville']}"[:30], fill="white", font=f)
        img.save(f"{sortie}/planche-{n // PAR + 1:02d}.jpg", quality=80)

if __name__ == "__main__":
    if sys.argv[1] == "--test":
        for v in json.load(open("outils/photos/villes.json")):
            if v["city"] in ("Milwaukee", "Timbuktu"):
                DEBUG[:] = ["on"]
                v2, c = pour_ville(v); print(v["city"], [(x["genre"], x["titre"]) for x in c])
                for d in DEBUG[1:]:
                    if len(d) > 4: print("   ", d)
        sys.exit(0)
    if sys.argv[1] == "--partie": chercher(sys.argv[3], sys.argv[4], sys.argv[2])
    elif sys.argv[1] == "--fusion": fusion(sys.argv[2], sys.argv[3], sys.argv[4])
