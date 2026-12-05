#!/usr/bin/env python3
"""Photos du flux en direct du suivi : les illustrations « en direct de la tournée » de Google
(flux du site 2026 = social-card de l'archive 2018), à la place des images de jeux.
Usage : photos_flux.py <dossier social-card/img> <feed.json5 du site 2026>"""
import json, os, random, re, sys
from PIL import Image

src, feed = sys.argv[1], sys.argv[2]
texte = open(feed).read()
limites = set(re.findall(r'"([a-z0-9_]+)\.\w+"\s*:', texte))          # cartes réservées à une ville
actives = re.findall(r'^\s*"([a-z0-9_]+)\.png",', texte, re.M)          # lignes non commentées
noms = [n for n in dict.fromkeys(actives) if n not in limites and os.path.exists(f'{src}/{n}.png')]

dest = 'santa-tracker/src/main/assets/tracker-photos'
for f in os.listdir(dest):
    os.remove(os.path.join(dest, f))
for n in noms:
    im = Image.open(f'{src}/{n}.png').convert('RGB')
    im.thumbnail((800, 600))
    im.save(f'{dest}/{n}.webp', 'WEBP', quality=80, method=6)

route = 'tracker/src/main/res/raw/santa_route.json'
d = json.load(open(route))
random.seed(2026)
pile = []
for e in d['stream'] + d['notificationStream']:
    if 'imageUrl' in e:
        if not pile:
            pile = noms[:]
            random.shuffle(pile)
        e['imageUrl'] = f'file:///android_asset/tracker-photos/{pile.pop()}.webp'
json.dump(d, open(route, 'w'), ensure_ascii=False, separators=(',', ':'))
print(len(noms), 'photos ;', sum('imageUrl' in e for e in d['stream']), 'cartes photo dans le flux')
