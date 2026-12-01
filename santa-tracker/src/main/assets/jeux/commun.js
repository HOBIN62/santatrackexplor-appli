/* SantaTrackExplor – outils communs des jeux maison */
(function () {
  "use strict";

  const pont = window.STE || null; // fourni par l'appli Android

  function record(id) {
    try { return parseInt(localStorage.getItem("record_" + id) || "0", 10) || 0; } catch (e) { return 0; }
  }
  function enregistrer(id, score) {
    const ancien = record(id);
    const nouveau = score > ancien;
    if (nouveau) { try { localStorage.setItem("record_" + id, String(score)); } catch (e) {} }
    try { pont && pont.score(id, score); } catch (e) {}
    return { record: Math.max(score, ancien), nouveau: nouveau && score > 0 };
  }
  function quitter() {
    try { if (pont) { pont.quitter(); return; } } catch (e) {}
    history.back();
  }
  function vibrer(ms) {
    try { if (pont) pont.vibrer(ms); else if (navigator.vibrate) navigator.vibrate(ms); } catch (e) {}
  }

  /* --- Sons simples (aucun fichier) --- */
  let audio = null;
  function son(type) {
    try {
      if (!audio) audio = new (window.AudioContext || window.webkitAudioContext)();
      const t = audio.currentTime;
      const o = audio.createOscillator(), g = audio.createGain();
      o.connect(g); g.connect(audio.destination);
      const r = {
        bon:    [["triangle", 660, 990, .12]],
        etoile: [["sine", 880, 1320, .15]],
        mauvais:[["sawtooth", 220, 110, .25]],
        fin:    [["triangle", 523, 262, .5]],
        clic:   [["sine", 500, 500, .05]]
      }[type] || [["sine", 440, 440, .1]];
      const [forme, f1, f2, d] = r[0];
      o.type = forme;
      o.frequency.setValueAtTime(f1, t);
      o.frequency.exponentialRampToValueAtTime(f2, t + d);
      g.gain.setValueAtTime(.18, t);
      g.gain.exponentialRampToValueAtTime(.001, t + d);
      o.start(t); o.stop(t + d + .02);
    } catch (e) {}
  }

  /* --- Toile adaptée à l'écran (netteté sur tous les téléphones) --- */
  function toile(canvas, auRedimensionnement) {
    const ctx = canvas.getContext("2d");
    const etat = { l: 0, h: 0, ratio: 1 };
    function ajuster() {
      etat.ratio = Math.min(window.devicePixelRatio || 1, 2.5);
      etat.l = window.innerWidth; etat.h = window.innerHeight;
      canvas.width = Math.round(etat.l * etat.ratio);
      canvas.height = Math.round(etat.h * etat.ratio);
      ctx.setTransform(etat.ratio, 0, 0, etat.ratio, 0, 0);
      auRedimensionnement && auRedimensionnement(etat.l, etat.h);
    }
    window.addEventListener("resize", ajuster);
    ajuster();
    return { ctx, etat };
  }

  /* --- Écrans de début / fin --- */
  function ecrans(opts) {
    // opts : id, titre, embleme, couleur, consignes [[emoji, texte]], demarrer()
    document.documentElement.style.setProperty("--accent", opts.couleur);
    const debut = document.createElement("div");
    debut.className = "ecran";
    debut.innerHTML =
      '<div class="carte"><div class="embleme">' + opts.embleme + '</div>' +
      "<h1>" + opts.titre + "</h1>" +
      '<ul class="consignes">' + opts.consignes.map(c => "<li><span>" + c[0] + "</span>" + c[1] + "</li>").join("") + "</ul>" +
      '<div class="petit">Record : <b class="v-record">' + record(opts.id) + "</b></div>" +
      '<div class="boutons"><button class="bouton secondaire b-quitter">Retour</button>' +
      '<button class="bouton b-jouer">Jouer</button></div></div>';
    const fin = document.createElement("div");
    fin.className = "ecran"; fin.hidden = true;
    fin.innerHTML =
      '<div class="carte"><div class="embleme">' + opts.embleme + '</div>' +
      '<h1 class="v-titre">Partie terminée</h1>' +
      '<div class="gros v-score">0</div><div class="petit v-detail"></div>' +
      '<div class="nouveau v-nouveau" hidden>🏆 Nouveau record !</div>' +
      '<div class="petit">Record : <b class="v-record">0</b></div>' +
      '<div class="boutons"><button class="bouton secondaire b-quitter">Retour</button>' +
      '<button class="bouton b-jouer">Rejouer</button></div></div>';
    document.body.append(debut, fin);
    function lancer() { son("clic"); debut.hidden = true; fin.hidden = true; opts.demarrer(); }
    debut.querySelector(".b-jouer").onclick = lancer;
    fin.querySelector(".b-jouer").onclick = lancer;
    debut.querySelector(".b-quitter").onclick = quitter;
    fin.querySelector(".b-quitter").onclick = quitter;
    return {
      fin(score, detail, titre) {
        const r = enregistrer(opts.id, score);
        son("fin"); vibrer(80);
        fin.querySelector(".v-titre").textContent = titre || "Partie terminée";
        fin.querySelector(".v-score").textContent = score;
        fin.querySelector(".v-detail").textContent = detail || "";
        fin.querySelector(".v-record").textContent = r.record;
        fin.querySelector(".v-nouveau").hidden = !r.nouveau;
        setTimeout(() => { fin.hidden = false; }, 450);
      }
    };
  }

  function flottant(x, y, texte, couleur) {
    const d = document.createElement("div");
    d.className = "flottant"; d.textContent = texte;
    d.style.left = (x - 30) + "px"; d.style.top = (y - 20) + "px";
    if (couleur) d.style.color = couleur;
    document.body.appendChild(d);
    setTimeout(() => d.remove(), 950);
  }

  function arrondi(ctx, x, y, l, h, r) {
    r = Math.min(r, l / 2, h / 2);
    ctx.beginPath();
    ctx.moveTo(x + r, y);
    ctx.arcTo(x + l, y, x + l, y + h, r);
    ctx.arcTo(x + l, y + h, x, y + h, r);
    ctx.arcTo(x, y + h, x, y, r);
    ctx.arcTo(x, y, x + l, y, r);
    ctx.closePath();
  }

  window.JeuSTE = { toile, ecrans, son, vibrer, quitter, flottant, record, arrondi };
})();
