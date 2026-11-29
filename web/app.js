/* SantaTrackExplor – version web de l'appli Santa Tracker 2019.
 * Itinéraire officiel de Google (366 escales), recalé chaque année :
 * départ le 24 décembre à 11 h (Paris), retour le 25 à 12 h. */
(function () {
  'use strict';

  var ORIGINE = 1514109600000;              // départ de l'itinéraire d'origine (24/12/2017 10:00 UTC)
  var DUREE = 25 * 3600 * 1000;             // 25 heures de tournée
  var APRES = 6 * 3600 * 1000;              // on garde le « retour » 6 h avant de passer à l'an prochain

  // ------------------------------------------------------------------ horloge (+ admin)
  var CLE = 'santatrackexplor_admin';
  function lireAdmin() {
    try { return JSON.parse(localStorage.getItem(CLE)) || null; } catch (e) { return null; }
  }
  function ecrireAdmin(v) {
    try { if (v) localStorage.setItem(CLE, JSON.stringify(v)); else localStorage.removeItem(CLE); } catch (e) { /* stockage indisponible */ }
  }
  var admin = lireAdmin();
  function maintenantReel() { return Date.now(); }
  function maintenant() {
    var r = maintenantReel();
    if (admin && admin.actif) return admin.cible + (r - admin.ancre) * admin.vitesse;
    return r;
  }
  function decollageAnnee(an) { return Date.UTC(an, 11, 24, 10, 0, 0); } // 11 h à Paris (UTC+1)
  function decollage() {
    var r = maintenantReel();
    var an = new Date(r).getUTCFullYear();
    if (r > decollageAnnee(an) + DUREE + APRES) an += 1;
    return decollageAnnee(an);
  }
  function retour() { return decollage() + DUREE; }

  // ------------------------------------------------------------------ itinéraire
  var escales = [], fil = [], decalage = 0, pret = null;
  function charger() {
    if (!pret) {
      pret = fetch('route.json?v=2').then(function (r) { return r.json(); }).then(function (d) {
        decalage = decollage() - d.takeoff;
        escales = d.destinations.map(function (x) {
          return { id: x[0], arr: x[1] ? x[1] + decalage : 0, dep: x[2] + decalage, ville: x[3], region: x[4],
                   lat: x[5], lng: x[6], cadeaux: x[7], temp: x[9], photo: x[10], credit: x[11] };
        });
        fil = d.stream.map(function (s) { return { t: s[0] + decalage, type: s[1], val: s[2] }; });
      });
    }
    return pret;
  }

  // Dernier indice i tel que f(escales[i]) <= t
  function chercher(t, f) {
    var lo = 0, hi = escales.length - 1, res = -1;
    while (lo <= hi) {
      var m = (lo + hi) >> 1;
      if (f(escales[m]) <= t) { res = m; lo = m + 1; } else { hi = m - 1; }
    }
    return res;
  }

  var RAD = Math.PI / 180;
  function interpoler(a, b, f) {
    var la1 = a.lat * RAD, lo1 = a.lng * RAD, la2 = b.lat * RAD, lo2 = b.lng * RAD;
    var d = 2 * Math.asin(Math.sqrt(Math.pow(Math.sin((la1 - la2) / 2), 2) +
      Math.cos(la1) * Math.cos(la2) * Math.pow(Math.sin((lo1 - lo2) / 2), 2)));
    if (d < 1e-9) return { lat: a.lat, lng: a.lng };
    var A = Math.sin((1 - f) * d) / Math.sin(d), B = Math.sin(f * d) / Math.sin(d);
    var x = A * Math.cos(la1) * Math.cos(lo1) + B * Math.cos(la2) * Math.cos(lo2);
    var y = A * Math.cos(la1) * Math.sin(lo1) + B * Math.cos(la2) * Math.sin(lo2);
    var z = A * Math.sin(la1) + B * Math.sin(la2);
    return { lat: Math.atan2(z, Math.sqrt(x * x + y * y)) / RAD, lng: Math.atan2(y, x) / RAD };
  }
  function cap(a, b) {
    var la1 = a.lat * RAD, la2 = b.lat * RAD, dl = (b.lng - a.lng) * RAD;
    var y = Math.sin(dl) * Math.cos(la2);
    var x = Math.cos(la1) * Math.sin(la2) - Math.sin(la1) * Math.cos(la2) * Math.cos(dl);
    return (Math.atan2(y, x) / RAD + 360) % 360;
  }

  /** Où est le père Noël à l'instant t ? */
  function etat(t) {
    var n = escales.length;
    if (!n) return null;
    if (t < escales[0].dep) return { phase: 'avant', pos: escales[0], cadeaux: 0, prochaine: escales[1], dans: escales[0].dep - t, vus: 0 };
    var der = escales[n - 1];
    if (t >= der.arr) return { phase: 'fini', pos: der, cadeaux: der.cadeaux, vus: n };
    var i = chercher(t, function (e) { return e.dep; });   // dernière escale quittée
    var j = i + 1;                                         // prochaine escale
    var suiv = escales[j];
    if (t < suiv.arr) {                                    // en vol
      var f = (t - escales[i].dep) / Math.max(1, suiv.arr - escales[i].dep);
      var p = interpoler(escales[i], suiv, f);
      return { phase: 'vol', pos: p, depuis: escales[i], prochaine: suiv, dans: suiv.arr - t,
               cap: cap(p, suiv), cadeaux: escales[i].cadeaux, vus: j };
    }
    // en escale chez suiv
    var g = (t - suiv.arr) / Math.max(1, suiv.dep - suiv.arr);
    var c = Math.round(escales[i].cadeaux + (suiv.cadeaux - escales[i].cadeaux) * Math.min(1, g));
    return { phase: 'escale', pos: suiv, ici: suiv, prochaine: escales[j + 1], dans: suiv.dep - t, cadeaux: c, vus: j + 1 };
  }

  // ------------------------------------------------------------------ outils d'affichage
  function $(id) { return document.getElementById(id); }
  function deux(n) { return (n < 10 ? '0' : '') + n; }
  function duree(ms) {
    var s = Math.max(0, Math.floor(ms / 1000)), h = Math.floor(s / 3600), m = Math.floor(s % 3600 / 60);
    return (h ? h + ':' + deux(m) : m) + ':' + deux(s % 60);
  }
  function heure(t) { return new Date(t).toLocaleTimeString('fr-FR', { hour: '2-digit', minute: '2-digit' }); }
  var nombre = new Intl.NumberFormat('fr-FR');
  function el(tag, cls, txt) { var e = document.createElement(tag); if (cls) e.className = cls; if (txt != null) e.textContent = txt; return e; }

  // ------------------------------------------------------------------ village
  var JEUX = [
    ['elf_jetpack', 'Fusée du lutin', 'jetpack'],
    ['gumball_tilt', 'Boules de chewing-gum en balade', 'gumball'],
    ['memory_match', 'Memory', 'matching'],
    ['snowball_storm', 'Tempête de boules de neige', 'snowball'],
    ['penguin_dash', 'La promenade du pingouin', 'penguindash'],
    ['present_bounce', 'Le cadeau rebondissant', 'presentbounce'],
    ['present_drop', 'Le lâcher de cadeaux', 'presentdrop'],
    ['reigndeer_runner', 'La course du renne', 'runner'],
    ['elf_snowboarding', "La descente en skis de l'elfe", 'elfski'],
    ['rudolph_racer', 'La course de Rudolphe', 'racer'],
    ['santa_search', 'Où est le père Noël', 'santasearch'],
    ['wrap_battle', "Concours d'emballage", 'wrapbattle'],
    ['code_boogie', 'La danse du code', 'codeboogie'],
    ['code_lab', "L'atelier de programmation", 'codelab'],
    ['elf_jamband', 'Le groupe des lutins', 'jamband'],
    ['santa_selfie', 'Le selfie du père Noël', 'santaselfie'],
    ['season_of_giving', 'La saison des fêtes', 'seasonofgiving'],
    ['airport', "L'aéroport du pôle Nord", 'airport'],
    ['elf_maker', 'Créateur de lutin', 'elfmaker'],
    ['claus_draws', 'Dessine avec le père Noël', 'santascanvas']
  ];
  var VIDEOS = [
    ['video_carpool', 'Le covoiturage', 'carpool'],
    ['video_office_prank', 'La farce au bureau', 'office'],
    ['video_santas_back', 'La reprise du travail', 'santasback']
  ];
  function remplirGrille(id, liste) {
    var g = $(id);
    liste.forEach(function (j) {
      var a = el('a', 'carte-jeu');
      a.href = '../' + j[2] + '.html';
      var img = el('img');
      img.src = 'img/cards/' + j[0] + '.webp';
      img.alt = '';
      img.loading = 'lazy';
      a.appendChild(img);
      a.appendChild(el('span', null, j[1]));
      g.appendChild(a);
    });
  }

  var phaseVillage = null;
  function majVillage() {
    var t = maintenant(), dec = decollage(), ret = retour();
    var phase = t < dec ? 'compte' : (t < ret ? 'vol' : 'retour');
    if (phase !== phaseVillage) {
      phaseVillage = phase;
      $('entete').className = phase === 'compte' ? 'jour' : 'nuit';
      $('bloc-compte').hidden = phase !== 'compte';
      $('bloc-suivre').hidden = phase !== 'vol';
      $('bloc-retour').hidden = phase !== 'retour';
    }
    if (phase === 'compte') {
      var s = Math.max(0, Math.floor((dec - t) / 1000));
      $('c-j').textContent = deux(Math.floor(s / 86400));
      $('c-h').textContent = deux(Math.floor(s % 86400 / 3600));
      $('c-m').textContent = deux(Math.floor(s % 3600 / 60));
      $('c-s').textContent = deux(s % 60);
    }
  }

  // Neige légère sur l'en-tête
  function neige() {
    var c = $('neige'), ctx = c.getContext('2d'), flocons = [], w = 0, h = 0, dpr = Math.min(2, window.devicePixelRatio || 1);
    if (window.matchMedia('(prefers-reduced-motion: reduce)').matches) return;
    function taille() {
      w = c.clientWidth; h = c.clientHeight;
      c.width = w * dpr; c.height = h * dpr; ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
    }
    taille(); window.addEventListener('resize', taille);
    for (var i = 0; i < 60; i++) flocons.push({ x: Math.random() * w, y: Math.random() * h, r: 1 + Math.random() * 2.2, v: .3 + Math.random() * .8, o: Math.random() * 6 });
    function boucle(ts) {
      if (!$('village').hidden && !document.hidden) {
        ctx.clearRect(0, 0, w, h);
        ctx.fillStyle = 'rgba(255,255,255,.85)';
        for (var k = 0; k < flocons.length; k++) {
          var f = flocons[k];
          f.y += f.v; f.x += Math.sin(ts / 1500 + f.o) * .3;
          if (f.y > h + 4) { f.y = -4; f.x = Math.random() * w; }
          ctx.beginPath(); ctx.arc(f.x, f.y, f.r, 0, 6.283); ctx.fill();
        }
      }
      requestAnimationFrame(boucle);
    }
    requestAnimationFrame(boucle);
  }

  function saluer() {
    var b = $('bras');
    b.classList.remove('salue'); void b.offsetWidth; b.classList.add('salue');
  }

  // ------------------------------------------------------------------ suivi (carte)
  var carte = null, marqueurPN = null, imgPN = null, suivre = true, prets = false;
  var cleFiches = '', dernierRendu = 0, imagePN = '';
  var DIRS = ['n', 'ne', 'e', 'se', 's', 'sw', 'w', 'nw'];
  var ETAT_FEUILLE = ['', 'ouverte', 'repliee'];
  var iFeuille = 0;

  function initCarte() {
    if (carte || !window.maplibregl) return;
    var e = etat(maintenant());
    var p = e ? e.pos : { lat: 84, lng: 168 };
    carte = new maplibregl.Map({
      container: 'carte', style: 'style.json?v=1', center: [p.lng, p.lat], zoom: 2.4,
      attributionControl: { compact: true }, dragRotate: false, pitchWithRotate: false, maxPitch: 0
    });
    carte.touchZoomRotate.disableRotation();
    carte.on('dragstart', function (ev) { if (ev.originalEvent) { suivre = false; $('suivre-pn').hidden = false; } });
    carte.on('load', function () {
      carte.addSource('vues', { type: 'geojson', data: { type: 'FeatureCollection', features: [] } });
      carte.addSource('trace', { type: 'geojson', data: { type: 'FeatureCollection', features: [] } });
      carte.addLayer({ id: 'trace', type: 'line', source: 'trace',
        paint: { 'line-color': '#22a6f1', 'line-width': 3, 'line-opacity': .85 }, layout: { 'line-cap': 'round' } });
      carte.addLayer({ id: 'vues', type: 'circle', source: 'vues', paint: {
        'circle-radius': ['interpolate', ['linear'], ['zoom'], 1, 3, 6, 6],
        'circle-color': '#e23b3b', 'circle-stroke-color': '#ffffff', 'circle-stroke-width': 1.5 } });
      carte.on('click', 'vues', function (ev) {
        var f = ev.features && ev.features[0];
        if (!f) return;
        new maplibregl.Popup({ closeButton: false, offset: 8 }).setLngLat(f.geometry.coordinates)
          .setText(f.properties.nom + ' · ' + f.properties.heure).addTo(carte);
      });
      prets = true;
      cleFiches = '';
      majMarge();
    });
    $('feuille').addEventListener('transitionend', majMarge);
    window.addEventListener('resize', majMarge);
    var div = el('div', 'marqueur-pn');
    imgPN = el('img'); imgPN.alt = 'Le père Noël';
    div.appendChild(imgPN);
    marqueurPN = new maplibregl.Marker({ element: div }).setLngLat([p.lng, p.lat]).addTo(carte);
  }

  // Garde le père Noël visible au-dessus du panneau des fiches
  function majMarge() {
    if (!carte) return;
    var h = $('feuille').getBoundingClientRect().height;
    carte.setPadding({ top: 60, bottom: Math.round(h), left: 0, right: 0 });
  }

  function geoVues(e) {
    var feats = [];
    for (var i = 1; i < e.vus && i < escales.length; i++) {
      var d = escales[i];
      feats.push({ type: 'Feature', geometry: { type: 'Point', coordinates: [d.lng, d.lat] },
                   properties: { nom: d.ville, heure: heure(d.arr) } });
    }
    return { type: 'FeatureCollection', features: feats };
  }

  function majTrace(e) {
    var src = carte.getSource('trace');
    if (!src) return;
    if (e.phase !== 'vol') { src.setData({ type: 'FeatureCollection', features: [] }); return; }
    var pts = [], prev = null;
    for (var k = 0; k <= 24; k++) {
      var q = interpoler(e.depuis, e.pos, k / 24), lng = q.lng;
      if (prev !== null) { while (lng - prev > 180) lng -= 360; while (lng - prev < -180) lng += 360; }
      prev = lng; pts.push([lng, q.lat]);
    }
    src.setData({ type: 'Feature', geometry: { type: 'LineString', coordinates: pts }, properties: {} });
  }

  function majSuivi() {
    var t = maintenant(), e = etat(t);
    if (!e) return;
    // Bandeau
    var b1t = $('b1-titre'), b1 = $('b1-val'), b2t = $('b2-titre'), b2 = $('b2-val');
    if (e.phase === 'vol') {
      b1t.textContent = 'Arrivée prévue dans'; b1.textContent = duree(e.dans);
      b2t.textContent = 'Destination suivante'; b2.textContent = e.prochaine.ville;
    } else if (e.phase === 'escale') {
      b1t.textContent = 'Position actuelle'; b1.textContent = e.ici.ville;
      b2t.textContent = 'Départ dans'; b2.textContent = duree(e.dans);
    } else if (e.phase === 'avant') {
      b1t.textContent = 'Décollage dans'; b1.textContent = duree(e.dans);
      b2t.textContent = 'Départ de'; b2.textContent = 'Pôle Nord';
    } else {
      b1t.textContent = 'Tournée terminée'; b1.textContent = 'Merci !';
      b2t.textContent = 'De retour au'; b2.textContent = 'Pôle Nord';
    }
    $('nb-cadeaux').textContent = nombre.format(e.cadeaux);

    // Père Noël
    if (marqueurPN) {
      var src;
      if (e.phase === 'vol') src = 'img/tracker/santa_' + DIRS[Math.round(e.cap / 45) % 8] + '.webp';
      else if (e.phase === 'escale') src = 'img/tracker/marker_santa_presents' + (1 + Math.floor(t / 150) % 8) + '.webp';
      else src = 'img/tracker/santa_s.webp';
      if (src !== imagePN) { imgPN.src = src; imagePN = src; }
      marqueurPN.setLngLat([e.pos.lng, e.pos.lat]);
      if (suivre) carte.setCenter([e.pos.lng, e.pos.lat]);
    }
    if (prets) {
      var cle = e.vus + '|' + e.phase;
      if (cle !== cleFiches || t - dernierRendu > 5000) {
        if (cle !== cleFiches) carte.getSource('vues').setData(geoVues(e));
        majTrace(e);
        cleFiches = cle;
        dernierRendu = t;
      } else if (e.phase === 'vol') {
        majTrace(e);
      }
    }
    majFiches(e, t);
  }

  var cleListe = '';
  function majFiches(e, t) {
    var nFil = 0;
    for (var k = 0; k < fil.length && fil[k].t <= t; k++) nFil = k + 1;
    var cle = e.vus + '/' + nFil;
    if (cle === cleListe) return;
    cleListe = cle;
    var items = [];
    for (var i = 1; i < e.vus && i < escales.length; i++) items.push({ t: escales[i].arr, escale: escales[i] });
    for (var j = 0; j < nFil; j++) items.push({ t: fil[j].t, fil: fil[j] });
    items.sort(function (a, b) { return b.t - a.t; });
    items = items.slice(0, 80);
    var box = $('fiches');
    box.textContent = '';
    if (!items.length) {
      box.appendChild(el('div', 'fiche vide', e.phase === 'avant' ? 'Le père Noël se prépare au pôle Nord…' : 'Nous essayons de joindre le père Noël…'));
      return;
    }
    items.forEach(function (it) { box.appendChild(it.escale ? ficheEscale(it.escale) : ficheFil(it.fil)); });
  }

  function ficheEscale(d) {
    var f = el('div', 'fiche');
    if (d.photo) {
      var fig = el('div', 'fiche-photo'), im = el('img');
      im.src = d.photo; im.alt = ''; im.loading = 'lazy'; im.referrerPolicy = 'no-referrer';
      im.onerror = function () { fig.remove(); };
      fig.appendChild(im);
      if (d.credit) {
        var cr = el('div', 'credit');
        cr.innerHTML = d.credit;                       // lien Wikimedia Commons (auteur + licence)
        cr.querySelectorAll('a').forEach(function (a) { a.target = '_blank'; a.rel = 'noopener'; });
        fig.appendChild(cr);
      }
      f.appendChild(fig);
    }
    f.appendChild(el('p', 'sur', d.region));
    f.appendChild(el('h3', null, d.ville));
    var inf = el('div', 'infos');
    var a = el('div', null, 'Arrivée'); a.appendChild(el('b', null, heure(d.arr))); inf.appendChild(a);
    if (d.temp != null) { var m = el('div', null, 'Météo'); m.appendChild(el('b', null, Math.round(d.temp) + ' °C')); inf.appendChild(m); }
    f.appendChild(inf);
    f.addEventListener('click', function () {
      suivre = false; $('suivre-pn').hidden = false;
      carte && carte.easeTo({ center: [d.lng, d.lat], zoom: Math.max(carte.getZoom(), 5), duration: 900 });
    });
    return f;
  }

  function ficheFil(s) {
    if (s.type === 'youtubeId') {
      var v = el('div', 'fiche video'), a = el('a');
      a.href = 'https://www.youtube.com/watch?v=' + encodeURIComponent(s.val); a.target = '_blank'; a.rel = 'noopener';
      var im = el('img'); im.src = 'https://img.youtube.com/vi/' + encodeURIComponent(s.val) + '/hqdefault.jpg'; im.alt = 'Vidéo'; im.loading = 'lazy';
      a.appendChild(im); v.appendChild(a); return v;
    }
    if (s.type === 'imageUrl') {
      var p = el('div', 'fiche photo'), ip = el('img');
      ip.src = s.val; ip.alt = ''; ip.loading = 'lazy'; ip.referrerPolicy = 'no-referrer';
      ip.onerror = function () { p.remove(); };
      p.appendChild(ip); return p;
    }
    var f = el('div', 'fiche message'), av = el('img', 'avatar');
    av.src = 'img/tracker/avatar_santa.webp'; av.alt = '';
    var tx = el('div');
    tx.appendChild(el('span', 'qui', s.type === 'didyouknow' ? 'Le saviez-vous ?' : 'Message du père Noël'));
    tx.appendChild(el('p', null, s.val));
    f.appendChild(av); f.appendChild(tx);
    return f;
  }

  // ------------------------------------------------------------------ navigation
  var boucleSuivi = null;
  function router() {
    var surSuivi = location.hash === '#suivi';
    if (surSuivi && maintenant() < decollage()) {
      // la carte n'ouvre qu'une fois la tournée commencée, comme dans l'appli
      history.replaceState(null, '', location.pathname + location.search);
      surSuivi = false;
    }
    $('village').hidden = surSuivi;
    $('suivi').hidden = !surSuivi;
    if (surSuivi) {
      charger().then(function () {
        initCarte();
        if (carte) { carte.resize(); majMarge(); }
        cleListe = '';
        majSuivi();
        if (!boucleSuivi) boucleSuivi = setInterval(function () { if (!$('suivi').hidden && !document.hidden) majSuivi(); }, 250);
      });
    }
  }

  // ------------------------------------------------------------------ admin caché
  function appuiLong(cible, action) {
    var minuteur = null;
    function annuler() { clearTimeout(minuteur); minuteur = null; }
    cible.addEventListener('pointerdown', function () { annuler(); minuteur = setTimeout(action, 700); });
    ['pointerup', 'pointerleave', 'pointercancel'].forEach(function (n) { cible.addEventListener(n, annuler); });
    cible.addEventListener('contextmenu', function (ev) { ev.preventDefault(); });
  }

  var vitesse = 1, minuteurAdmin = null;
  function ouvrirAdmin() {
    $('admin').hidden = false;
    $('admin-pin').hidden = false; $('admin-panneau').hidden = true;
    $('pin').value = ''; $('pin-erreur').hidden = true;
    setTimeout(function () { $('pin').focus(); }, 50);
  }
  function fermerAdmin() { $('admin').hidden = true; clearInterval(minuteurAdmin); }

  function hacher(txt) {
    var data = new TextEncoder().encode(txt);
    return crypto.subtle.digest('SHA-256', data).then(function (h) {
      return Array.prototype.map.call(new Uint8Array(h), function (b) { return (b < 16 ? '0' : '') + b.toString(16); }).join('');
    });
  }

  function format(t) {
    return new Date(t).toLocaleString('fr-FR', { timeZone: 'Europe/Paris', weekday: 'short', day: 'numeric', month: 'short',
      hour: '2-digit', minute: '2-digit', second: '2-digit' });
  }
  function majEtatAdmin() {
    var lignes = ['Heure réelle : ' + format(maintenantReel())];
    lignes.push(admin && admin.actif ? 'Heure simulée : ' + format(maintenant()) + ' (×' + admin.vitesse + ')' : 'Heure simulée : non (heure réelle)');
    lignes.push('Vitesse choisie : ×' + vitesse);
    lignes.push('Escales : ' + (escales.length || 366));
    lignes.push('Départ : ' + format(decollage()));
    lignes.push('Retour : ' + format(retour()));
    $('admin-etat').textContent = lignes.join('\n');
    Array.prototype.forEach.call($('vitesses').children, function (b) { b.classList.toggle('choisi', +b.dataset.v === vitesse); });
  }
  function sauter(cible) {
    admin = { actif: true, ancre: maintenantReel(), cible: cible, vitesse: vitesse };
    ecrireAdmin(admin);
    location.replace(location.pathname + (cible >= decollage() && cible < retour() ? '#suivi' : ''));
    location.reload();
  }
  function arriveeA(nom) {
    for (var i = 0; i < escales.length; i++) if (escales[i].ville === nom) return escales[i].arr;
    return 0;
  }
  function panneauAdmin() {
    $('admin-pin').hidden = true; $('admin-panneau').hidden = false;
    vitesse = admin && admin.actif ? admin.vitesse : 1;
    var vs = $('vitesses'); vs.textContent = '';
    [1, 10, 60, 300].forEach(function (v) {
      var b = el('button', 'secondaire', '×' + v); b.type = 'button'; b.dataset.v = v;
      b.onclick = function () { vitesse = v; majEtatAdmin(); };
      vs.appendChild(b);
    });
    var sa = $('sauts'); sa.textContent = '';
    charger().then(function () {
      [['Lancer la tournée maintenant', function () { return decollage() - 5000; }],
       ['1 heure avant le départ', function () { return decollage() - 3600000; }],
       ['Au-dessus de Paris', function () { return arriveeA('Paris') - 60000; }],
       ['Au-dessus de New York', function () { return arriveeA('New York') - 60000; }],
       ['Milieu de la tournée', function () { return decollage() + DUREE / 2; }],
       ['Retour au pôle Nord (fin)', function () { return retour() - 120000; }],
       ['Après la tournée', function () { return retour() + 3600000; }]
      ].forEach(function (s) {
        var b = el('button', null, s[0]); b.type = 'button';
        b.onclick = function () { sauter(s[1]()); };
        sa.appendChild(b);
      });
    });
    majEtatAdmin();
    clearInterval(minuteurAdmin);
    minuteurAdmin = setInterval(majEtatAdmin, 1000);
  }

  // ------------------------------------------------------------------ démarrage
  document.addEventListener('DOMContentLoaded', function () {
    remplirGrille('grille-jeux', JEUX);
    remplirGrille('grille-videos', VIDEOS);
    majVillage();
    setInterval(majVillage, 1000);
    neige();
    $('pere-noel').addEventListener('click', saluer);
    setTimeout(saluer, 1200);

    appuiLong($('logo'), ouvrirAdmin);
    appuiLong($('compte'), ouvrirAdmin);
    $('admin-pin').addEventListener('submit', function (ev) {
      ev.preventDefault();
      hacher($('pin').value.trim()).then(function (h) {
        if (h === window.STE_PIN_SHA256) panneauAdmin(); else $('pin-erreur').hidden = false;
      });
    });
    Array.prototype.forEach.call(document.querySelectorAll('[data-fermer]'), function (b) { b.addEventListener('click', fermerAdmin); });
    $('heure-reelle').addEventListener('click', function () { admin = null; ecrireAdmin(null); location.replace(location.pathname); });

    $('poignee').addEventListener('click', function () {
      iFeuille = (iFeuille + 1) % ETAT_FEUILLE.length;
      $('feuille').className = ETAT_FEUILLE[iFeuille];
    });
    $('feuille').className = ETAT_FEUILLE[iFeuille];
    $('suivre-pn').addEventListener('click', function () {
      suivre = true; $('suivre-pn').hidden = true;
      var e = etat(maintenant());
      if (e && carte) carte.easeTo({ center: [e.pos.lng, e.pos.lat], duration: 700 });
    });

    window.addEventListener('hashchange', router);
    router();
    charger();

    if ('serviceWorker' in navigator) {
      navigator.serviceWorker.register('sw.js').catch(function () { /* hors ligne non disponible */ });
    }
  });
})();
