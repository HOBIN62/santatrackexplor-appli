"""Cartes postales du père Noël (Google Santa Tracker 2026, CC-BY / Apache 2.0) -> assets/cartes/.
Usage : python3 outils/cartes.py /chemin/vers/santa-tracker-web (clone)"""
import json, math, os, re, subprocess, sys, unicodedata
from PIL import Image
SRC = sys.argv[1]
ICI = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(ICI, '..', 'santa-tracker', 'src', 'main', 'assets', 'cartes')
ROUTE = os.path.join(ICI, '..', 'tracker', 'src', 'main', 'res', 'raw', 'santa_route.json')
os.makedirs(OUT, exist_ok=True)
git = lambda p: subprocess.run(['git', '-C', SRC, 'show', 'HEAD:' + p], capture_output=True, text=True).stdout
data = git('static/scenes/modvil/elements/postcards-data.js')
ids = re.findall(r"^\s+'?[a-z_\-]+'?: \{\n\s+id: '([^']+)'", data, re.M)
route = json.load(open(ROUTE))['destinations']
idx = {d['id']: i for i, d in enumerate(route)}
# villes qui ne sont pas dans notre itinéraire : nom et position, rattachées à l'étape la plus proche
HORS = {
 'tarawa': ('Tarawa', 1.45, 173.0), 'funafuti': ('Funafuti', -8.52, 179.2), 'atafu': ('Atafu', -8.54, -172.5),
 'apia': ('Apia', -13.83, -171.76), 'kuala_lumpur': ('Kuala Lumpur', 3.14, 101.69), 'astana': ('Astana', 51.17, 71.45),
 'tbilisi': ('Tbilissi', 41.72, 44.79), 'thessaloniki': ('Thessalonique', 40.64, 22.94), 'szekesfehervar': ('Székesfehérvár', 47.19, 18.41),
 'katowice': ('Katowice', 50.26, 19.02), 'mont_saint_michel': ('Mont-Saint-Michel', 48.64, -1.51), 'washington': ('Washington', 38.91, -77.04),
 'asbury_park': ('Asbury Park', 40.22, -74.01), 'newport': ('Newport', 41.49, -71.31), 'quebec_city': ('Québec', 46.81, -71.21),
 'iqaluit': ('Iqaluit', 63.75, -68.52), 'kingston': ('Kingston', 44.23, -76.49)}
def dist(a, b, c, d):
    p = math.pi / 180
    return math.acos(max(-1, min(1, math.sin(a*p)*math.sin(c*p) + math.cos(a*p)*math.cos(c*p)*math.cos((b-d)*p))))
notes = {l: json.loads(git(f'_messages_postcards/{l}.json') or '{}') for l in ['fr', 'en', 'es', 'de', 'it']}
# les cartes sans mot chez Google ont le nôtre
NOS_NOTES = json.load(open(os.path.join(os.path.dirname(os.path.abspath(__file__)), 'cartes_notes.json'), encoding='utf-8'))
cartes = []
for i in ids:
    if i in idx:
        e = idx[i]; d = route[e]; ville = d['city']; lat, lng = d['location']['lat'], d['location']['lng']
    else:
        ville, lat, lng = HORS[i]
        e = min(range(len(route)), key=lambda k: dist(lat, lng, route[k]['location']['lat'], route[k]['location']['lng']))
    cartes.append({'id': i, 'ville': ville, 'etape': e, 'lat': lat, 'lng': lng,
                   'notes': {l: notes[l].get('postcard_note_' + i, {}).get('message', '') or NOS_NOTES.get(i, {}).get(l, '') for l in notes}})
    im = Image.open(os.path.join(SRC, 'static/img/postcards', i + '.jpg')).convert('RGB')
    im.resize((1200, int(1200 * im.height / im.width)), Image.LANCZOS).save(os.path.join(OUT, i + '.webp'), 'WEBP', quality=82, method=6)
cartes.sort(key=lambda c: (c['etape'], c['id']))
json.dump(cartes, open(os.path.join(OUT, 'cartes.json'), 'w', encoding='utf-8'), ensure_ascii=False, separators=(',', ':'))
for f in ['postcard_postmark.png', 'mailbox.png']:
    Image.open(os.path.join(SRC, 'static/img/postcards', f)).save(os.path.join(OUT, f))
print(len(cartes), 'cartes', sum(1 for c in cartes if c['id'] in idx), 'sur l itinéraire')
