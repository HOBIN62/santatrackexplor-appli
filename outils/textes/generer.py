"""Génère assets/textes/<langue>.json à partir de outils/textes/<langue>.py"""
import importlib.util, json, os, sys
import calendrier_b
ICI = os.path.dirname(os.path.abspath(__file__))
SORTIE = os.path.join(ICI, '..', '..', 'santa-tracker', 'src', 'main', 'assets', 'textes')
os.makedirs(SORTIE, exist_ok=True)
fr = None
for lang in ['fr', 'en', 'es', 'de', 'it']:
    f = os.path.join(ICI, lang + '.py')
    if not os.path.exists(f):
        continue
    spec = importlib.util.spec_from_file_location('t_' + lang, f); m = importlib.util.module_from_spec(spec); spec.loader.exec_module(m)
    d = {k.lower(): getattr(m, k) for k in ('HISTOIRES', 'CALENDRIER', 'LETTRE', 'UI', 'JEUX')}
    d['calendrier_b'] = calendrier_b.construire(lang, d['ui'])
    if lang == 'fr':
        fr = d
    else:
        assert len(d['histoires']) == len(fr['histoires']), lang
        assert len(d['calendrier']) == 24, lang
        for i, (a, b) in enumerate(zip(fr['calendrier'], d['calendrier'])):
            assert a['type'] == b['type'] and a.get('video') == b.get('video') and a.get('histoire') == b.get('histoire'), (lang, i)
    json.dump(d, open(os.path.join(SORTIE, lang + '.json'), 'w', encoding='utf-8'), ensure_ascii=False, separators=(',', ':'))
    print(lang, 'ui', len(d['ui']), 'jeux', len(d['jeux']))
