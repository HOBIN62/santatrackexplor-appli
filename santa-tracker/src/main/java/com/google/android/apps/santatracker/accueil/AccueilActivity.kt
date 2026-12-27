package com.google.android.apps.santatracker.accueil

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.media.MediaPlayer
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import com.airbnb.lottie.LottieAnimationView
import com.google.android.apps.santatracker.R
import com.google.android.apps.santatracker.admin.AdminActivity
import com.google.android.apps.santatracker.direct.MiseAJour
import com.google.android.apps.santatracker.direct.SuiviDirectService
import com.google.android.apps.santatracker.direct.Tournee
import com.google.android.apps.santatracker.direct.WidgetTournee
import com.google.android.apps.santatracker.util.AdminClock

/**
 * SantaTrackExplor : l'accueil, la nuit de Noël.
 * La Terre tourne, le traîneau de Google vole en orbite, le village brille ; dessous,
 * les tuiles : le jeu du jour, les jeux, le calendrier, le pôle Nord et les vidéos.
 * Le 24 décembre, au décollage, le compte à rebours devient « Suivre le père Noël ».
 */
class AccueilActivity : AppCompatActivity() {

    private val horloge = Handler(Looper.getMainLooper())
    private val tic = object : Runnable {
        override fun run() {
            majEtat()
            horloge.postDelayed(this, 1000L)
        }
    }

    private lateinit var nuit: LuneView
    private lateinit var phrase: TextView
    private lateinit var titre: TextView
    private lateinit var compte: FlipView
    private lateinit var direct: View
    private lateinit var duo: com.airbnb.lottie.LottieAnimationView
    private var decollageLance = false
    private var jourCle = ""
    private var musique: MediaPlayer? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Notifications, widget, retour d'un jeu : sur une télé, c'est toujours l'accueil télé
        if (Tele.estTele(this)) {
            startActivity(Intent(this, AccueilTvActivity::class.java).putExtras(intent?.extras ?: Bundle()))
            finish(); return
        }
        AdminClock.init(this)
        Textes.init(this); Distant.init(this)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        setContentView(R.layout.activity_accueil)

        nuit = findViewById(R.id.nuit)
        phrase = findViewById(R.id.phrase)
        compte = findViewById(R.id.compte)
        direct = findViewById(R.id.direct)
        titre = findViewById(R.id.titre)
        duo = findViewById(R.id.duo)
        findViewById<View>(R.id.boite).setOnClickListener { startActivity(Intent(this, CartesActivity::class.java)) }
        FicheJeu.appui(findViewById(R.id.boite))
        direct.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> placerBouton() }
        compte.etiquettes = listOf(Textes.t("JOURS"), Textes.t("HEURES"), Textes.t("MIN"), Textes.t("SEC"))
        findViewById<TextView>(R.id.bouton_suivre).text = Textes.t("SUIVRE LE\nPÈRE NOËL")
        // le père Noël et la mère Noël dansent dans la neige ; on les touche : « Ho ho ho ! »
        PereNoelAnime.preparer(duo, 0.92f)
        duo.setOnClickListener {
            hoHoHo()
            duo.animate().cancel()
            duo.translationY = 0f
            duo.animate().translationY(-dp(26).toFloat()).setDuration(220).setInterpolator(android.view.animation.DecelerateInterpolator())
                    .withEndAction { duo.animate().translationY(0f).setDuration(320).setInterpolator(android.view.animation.BounceInterpolator()).start() }.start()
        }
        findViewById<TextView>(R.id.credit).text = Textes.t("Personnages et jeux : Google Santa Tracker (Apache 2.0)")
        findViewById<View>(R.id.bouton_suivre).setOnClickListener { ouvrirTracker() }
        FicheJeu.appui(findViewById(R.id.bouton_suivre))
        titre.setOnLongClickListener { AdminActivity.open(this); true }

        // Barres du système : la nuit passe dessous
        val scene = findViewById<View>(R.id.scene)
        val entete = findViewById<View>(R.id.entete)
        val menu = findViewById<View>(R.id.bouton_menu)
        findViewById<View>(R.id.boite).contentDescription = Textes.t("Cartes postales")
        findViewById<View>(R.id.duo).contentDescription = Textes.t("Le père Noël et la mère Noël")
        val son = findViewById<TextView>(R.id.bouton_musique)
        son.contentDescription = Textes.t("Musique")
        val hautScene = scene.layoutParams.height
        val hautEntete = entete.paddingTop
        val marge = (menu.layoutParams as FrameLayout.LayoutParams).topMargin
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.defilement)) { _, insets ->
            val b = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            scene.layoutParams.height = hautScene + b.top; scene.requestLayout()
            entete.setPadding(entete.paddingLeft, hautEntete + b.top, entete.paddingRight, entete.paddingBottom)
            (menu.layoutParams as FrameLayout.LayoutParams).topMargin = marge + b.top; menu.requestLayout()
            (son.layoutParams as FrameLayout.LayoutParams).topMargin = marge + b.top; son.requestLayout()
            findViewById<View>(R.id.pied).setPadding(dp(16), dp(26), dp(16), dp(22) + b.bottom)
            insets
        }

        menu.setOnClickListener { menu(it) }
        son.setOnClickListener {
            val p = getSharedPreferences("santatrackexplor_accueil", MODE_PRIVATE)
            p.edit().putBoolean("musique", !p.getBoolean("musique", true)).apply()
            majMusique()
        }
        FicheJeu.appui(menu); FicheJeu.appui(son)

        findViewById<TextView>(R.id.version).text = "SantaTrackExplor " + versionNom()

        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(this,
                        Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 4243)
        }
        traiterIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        traiterIntent(intent)
    }

    /** Une notification ou le widget ouvre la carte : pas de décollage par-dessus. */
    private var versCarte = false

    private fun traiterIntent(i: Intent?) {
        if (i?.getBooleanExtra(EXTRA_TRACKER, false) == true) {
            i.removeExtra(EXTRA_TRACKER)
            // la carte d'abord ; le spectacle du décollage attendra le retour sur l'accueil
            versCarte = true
            nuit.post { if (!ouvrirTracker()) versCarte = false }
        }
    }

    override fun onResume() {
        super.onResume()
        nuit.actif = true
        decollageLance = false
        findViewById<View>(R.id.bouton_suivre).apply { if (!DecollageActivity.enCours) { alpha = 1f; scaleX = 1f; scaleY = 1f } }
        construireTuiles()
        horloge.removeCallbacks(tic)
        horloge.post(tic)
        SuiviDirectService.demarrerSiTournee(this)
        WidgetTournee.majTous(this)
        MiseAJour.verifierAuDemarrage(this)
        NotifTournee.programmer(this)
        RappelAvent.programmer(this)
        // réglages envoyés par l'admin du site (message, calendrier, jeux ouverts)
        Distant.actualiser(this) { ok -> if (ok && !isFinishing) construireTuiles() }
        majMusique()
    }

    override fun onPause() {
        if (!DecollageActivity.enCours && !decollageLance) nuit.actif = false
        versCarte = false
        musique?.pause()
        horloge.removeCallbacks(tic)
        super.onPause()
    }

    override fun onDestroy() {
        musique?.release(); musique = null
        super.onDestroy()
    }

    /* ---------- Compte à rebours et départ ---------- */

    private fun majEtat() {
        if (DecollageActivity.enCours) return
        val maintenant = AdminClock.now()
        when (val etat = Tournee.etat(this, maintenant)) {
            is Tournee.Etat.Avant -> {
                findViewById<View>(R.id.boite).visibility = View.GONE
                nuit.moment = LuneView.Moment.AVANT
                nuit.phase = LuneView.phasePour(maintenant)
                titre.text = "SantaTrackExplor"
                phrase.visibility = View.GONE
                direct.visibility = View.GONE
                compte.visibility = View.VISIBLE
                duo.visibility = View.VISIBLE
                val restant = etat.depart - maintenant
                val s = (restant / 1000).coerceAtLeast(0)
                compte.afficher(s / 86400, (s % 86400) / 3600, (s % 3600) / 60, s % 60)
                // 10 secondes avant le départ : la grande séquence en plein écran
                if (restant in 1..10_600 && !decollageVu()) lancerDecollage(restant)
            }
            is Tournee.Etat.EnCours -> {
                Cartes.verifierNouvelles(this)
                majBoite()
                // la nuit de Noël : rien sur le trajet ni les cadeaux, la pleine lune, le traîneau et le bouton
                nuit.moment = LuneView.Moment.NUIT_DE_NOEL
                titre.text = Textes.t("Le père Noël est parti !")
                phrase.visibility = View.GONE
                compte.visibility = View.GONE
                duo.visibility = View.GONE
                if (!decollageVu() && !versCarte) { lancerDecollage(0L); return }
                if (direct.visibility != View.VISIBLE) {
                    direct.visibility = View.VISIBLE
                    placerBouton()
                    val b = findViewById<View>(R.id.bouton_suivre)
                    b.scaleX = 0.6f; b.scaleY = 0.6f; b.alpha = 0f
                    b.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(450)
                            .setInterpolator(android.view.animation.OvershootInterpolator(2f)).start()
                }
            }
            Tournee.Etat.Apres -> {
                majBoite()
                nuit.moment = LuneView.Moment.APRES
                titre.text = Textes.t("Joyeux Noël !")
                phrase.visibility = View.VISIBLE
                phrase.text = Textes.t("Le père Noël est rentré au pôle Nord.")
                compte.visibility = View.GONE
                direct.visibility = View.GONE
                duo.visibility = View.VISIBLE
            }
        }
        // le jeu du jour change à minuit
        if (cleDuJour(maintenant) != jourCle) construireTuiles()
    }

    /** Le bouton se pose au centre de la pleine lune (recalculé à chaque mise en page). */
    private fun placerBouton() {
        if (direct.height == 0 || nuit.height == 0) { direct.post { if (direct.height > 0) placerBouton() }; return }
        direct.translationY = nuit.height * LuneView.CENTRE_NUIT - direct.height / 2f
    }

    /** La boîte aux lettres des cartes postales, en bas à gauche de la scène, avec le nombre reçu. */
    private fun majBoite() {
        val boite = findViewById<View>(R.id.boite)
        val n = Cartes.recues(this).size
        boite.visibility = View.VISIBLE
        findViewById<TextView>(R.id.boite_nombre).apply { text = n.toString(); visibility = if (n > 0) View.VISIBLE else View.GONE }
    }

    private fun anneeTournee() = java.util.Calendar.getInstance().apply { timeInMillis = AdminClock.takeoffTime() }.get(java.util.Calendar.YEAR)
    private fun decollageVu() = getSharedPreferences("santatrackexplor_accueil", MODE_PRIVATE).getInt("decollage_vu", 0) == anneeTournee()

    /** La séquence plein écran du décollage ; [avant] = millisecondes restant avant le départ (0 = déjà parti). */
    private fun lancerDecollage(avant: Long) {
        if (decollageLance) return
        decollageLance = true
        getSharedPreferences("santatrackexplor_accueil", MODE_PRIVATE).edit().putInt("decollage_vu", anneeTournee()).apply()
        musique?.pause()
        // derrière la séquence, l'accueil passe déjà en « nuit de Noël », bouton caché jusqu'au final
        nuit.moment = LuneView.Moment.NUIT_DE_NOEL
        titre.text = Textes.t("Le père Noël est parti !")
        phrase.visibility = View.GONE; compte.visibility = View.GONE; duo.visibility = View.GONE
        direct.visibility = View.VISIBLE
        placerBouton()
        findViewById<View>(R.id.defilement).scrollTo(0, 0)
        val b = findViewById<View>(R.id.bouton_suivre)
        b.alpha = 0f
        b.postDelayed({
            val xy = IntArray(2); b.getLocationOnScreen(xy)
            DecollageActivity.bouton = intArrayOf(xy[0] + b.width / 2, xy[1] + b.height / 2, (b.width * 0.94f).toInt(), (b.height * 0.62f).toInt())
        }, 120)
        DecollageActivity.surBouton = {
            b.scaleX = 0.5f; b.scaleY = 0.5f; b.alpha = 1f
            b.animate().scaleX(1f).scaleY(1f).setDuration(520).setInterpolator(android.view.animation.OvershootInterpolator(2.4f)).start()
        }
        startActivity(Intent(this, DecollageActivity::class.java).putExtra(DecollageActivity.EXTRA_AVANT, avant))
        overridePendingTransition(android.R.anim.fade_in, 0)
    }

    private fun hoHoHo() {
        try {
            MediaPlayer().apply {
                assets.openFd("noel/st/v2026/audio/736_476ca7cb8a4c733bad6291f1d6b70692_FX_santaVoice_1.ogg").use {
                    setDataSource(it.fileDescriptor, it.startOffset, it.length)
                }
                setOnCompletionListener { it.release() }
                prepare(); start()
            }
        } catch (e: Exception) { }
    }

    /** Vrai si la carte s'ouvre. */
    private fun ouvrirTracker(): Boolean {
        if (Tournee.etat(this) !is Tournee.Etat.EnCours) {
            Toast.makeText(this, Textes.t("Le suivi commence le 24 décembre au départ du père Noël."), Toast.LENGTH_LONG).show()
            return false
        }
        return try {
            startActivity(Intent().setClassName(this, "com.google.android.apps.santatracker.tracker.ui.TrackerActivity"))
            true
        } catch (e: Exception) {
            Toast.makeText(this, Textes.t("Impossible d'ouvrir la carte"), Toast.LENGTH_SHORT).show()
            false
        }
    }

    /* ---------- Tuiles ---------- */

    private fun cleDuJour(maintenant: Long) = Catalogue.cle(Catalogue.jeuDuJour(maintenant)) + "/" + (Avent.porteDuJour(this, maintenant) ?: 0)

    private fun construireTuiles() {
        val conteneur = findViewById<LinearLayout>(R.id.tuiles)
        conteneur.removeAllViews()
        val maintenant = AdminClock.now()
        val jeu = Catalogue.jeuDuJour(maintenant)
        jourCle = cleDuJour(maintenant)
        val ouverts = Catalogue.selection.count { Catalogue.estOuvert(it, maintenant) && !Avent.encoreCache(this, it, maintenant) }

        // message du pôle Nord (écrit dans l'admin du site)
        Distant.message()?.let { m ->
            val carteMsg = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = android.graphics.drawable.GradientDrawable().apply { cornerRadius = dp(22).toFloat(); setColor(0xFFFFF8E8.toInt()) }
                setPadding(dp(18), dp(14), dp(18), dp(16)); elevation = dp(4).toFloat()
            }
            carteMsg.addView(TextView(this).apply {
                text = "📜 " + Textes.t("Message du pôle Nord"); textSize = 19f
                typeface = ResourcesCompat.getFont(this@AccueilActivity, R.font.lobster); setTextColor(0xFFC62828.toInt())
            })
            carteMsg.addView(TextView(this).apply { text = m; textSize = 15.5f; setTextColor(0xFF3E2723.toInt()); setPadding(0, dp(6), 0, 0); setLineSpacing(0f, 1.2f) })
            conteneur.addView(carteMsg, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(12) })
        }

        // en grand : la porte du jour tant qu'elle est fermée (sans rien dévoiler), puis le jeu du jour
        val ligne0 = ligne(conteneur, 0)
        val porte = Avent.porteDuJour(this, maintenant)
        if (porte != null) {
            val t = tuile(ligne0, Textes.t("Ta case du {j} t'attend !", "j" to porte), Textes.t("Ouvre ta porte !"), 0xFFC9303F.toInt(),
                    Textes.t("{j} décembre", "j" to porte).uppercase(), 122)
            carte(t, "santasearch")
            t.setOnClickListener { CalendrierActivity.ouvrir(this) }
        } else {
            val t0 = tuile(ligne0, jeu.titre, Textes.t("Le jeu du jour"), jeu.couleur,
                    if (Catalogue.nouveauAujourdhui(jeu, maintenant)) Textes.t("NOUVEAU AUJOURD'HUI") else Textes.t("LE JEU DU JOUR"), 122)
            val a0 = t0.findViewById<LottieAnimationView>(R.id.tuile_anim)
            a0.layoutParams.width = dp(210); a0.layoutParams.height = dp(150)
            (a0.layoutParams as FrameLayout.LayoutParams).bottomMargin = -dp(24)
            FicheJeu.afficher(this, jeu, a0, t0.findViewById(R.id.tuile_image), boucle = true)
            t0.setOnClickListener { FicheJeu.ouvrir(this, jeu) }
        }

        val ligne1 = ligne(conteneur, 10)
        val tj = tuile(ligne1, Textes.t("Jeux"), Textes.t("{n} jeux · {o} ouverts", "n" to Catalogue.selection.size, "o" to ouverts), 0xFFE53950.toInt(), null, 118)
        carte(tj, "penguindash")
        tj.setOnClickListener { startActivity(Intent(this, JeuxActivity::class.java)) }
        val tc = tuile(ligne1, Textes.t("Calendrier"), if (Avent.jour(maintenant) > 0) Textes.t("Portes ouvertes : {n} sur 24", "n" to Avent.ouvertes(this, maintenant).size) else Textes.t("Dès le 1er décembre"), 0xFF2E9E5A.toInt(), null, 118)
        carte(tc, "elfmaker")
        tc.findViewById<TextView>(R.id.tuile_texte).maxWidth = dp(92)   // sur deux lignes, sans passer sur le dessin
        tc.setOnClickListener { startActivity(Intent(this, CalendrierActivity::class.java)) }

        val ligne2 = ligne(conteneur, 10)
        val tp = tuile(ligne2, Textes.t("Pôle Nord"), Textes.t("Lettre, liste, histoires…"), 0xFF8C3DD6.toInt(), null, 118)
        carte(tp, "santaselfie")
        tp.setOnClickListener { startActivity(Intent(this, PoleNordActivity::class.java)) }
        val tv = tuile(ligne2, Textes.t("Vidéos"), Textes.t("{n} petits films", "n" to VideosActivity.videos.size), 0xFF2F7BFF.toInt(), null, 118)
        carte(tv, "@dasherdancer")
        tv.setOnClickListener { startActivity(Intent(this, VideosActivity::class.java)) }
    }

    private fun ligne(parent: LinearLayout, haut: Int): LinearLayout {
        val l = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; clipChildren = false }
        parent.addView(l, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                .apply { topMargin = dp(haut) })
        return l
    }

    private fun tuile(parent: LinearLayout, titre: String, texte: String, couleur: Int, pastille: String?, haut: Int): View {
        val v = LayoutInflater.from(this).inflate(R.layout.ste_tuile, parent, false)
        v.findViewById<TextView>(R.id.tuile_texte).setShadowLayer(6f, 0f, 1f, 0x80000000.toInt())
        v.findViewById<TextView>(R.id.tuile_titre).setShadowLayer(8f, 0f, 2f, 0x66000000)
        (v as com.google.android.material.card.MaterialCardView).setCardBackgroundColor(couleur)
        v.findViewById<TextView>(R.id.tuile_titre).text = titre
        v.findViewById<TextView>(R.id.tuile_texte).text = texte
        val p = v.findViewById<TextView>(R.id.tuile_pastille)
        if (pastille != null) { p.visibility = View.VISIBLE; p.text = pastille }
        v.layoutParams = LinearLayout.LayoutParams(0, dp(haut), 1f).apply {
            if (parent.childCount > 0) marginStart = dp(10)
        }
        v.contentDescription = titre
        FicheJeu.appui(v)
        parent.addView(v)
        return v
    }

    private fun carte(t: View, nom: String) {
        val a = t.findViewById<LottieAnimationView>(R.id.tuile_anim)
        a.layoutParams.width = dp(124); a.layoutParams.height = dp(100)
        a.setAnimation("noel/st/v2026/img/card/$nom.json")
        a.repeatMode = com.airbnb.lottie.LottieDrawable.REVERSE
        a.repeatCount = com.airbnb.lottie.LottieDrawable.INFINITE
        a.playAnimation()
    }

    /* ---------- Musique douce du village ---------- */

    private fun majMusique() {
        val on = getSharedPreferences("santatrackexplor_accueil", MODE_PRIVATE).getBoolean("musique", true)
        findViewById<TextView>(R.id.bouton_musique).apply {
            alpha = if (on) 1f else 0.5f
            contentDescription = if (on) Textes.t("Couper la musique") else Textes.t("Mettre la musique")
        }
        if (!on) { musique?.pause(); return }
        try {
            if (musique == null) {
                musique = MediaPlayer().apply {
                    assets.openFd("noel/st/v2026/audio/13662_e6c0afaf321aaabf55f4f835eddd1cb3_music_village_lounge_r5.ogg").use {
                        setDataSource(it.fileDescriptor, it.startOffset, it.length)
                    }
                    isLooping = true
                    setVolume(0.45f, 0.45f)
                    prepare()
                }
            }
            musique?.start()
        } catch (e: Exception) {
            musique = null
        }
    }

    /* ---------- Divers ---------- */

    private fun menu(@Suppress("UNUSED_PARAMETER") ancre: View) {
        MenuTiroir.ouvrir(this, versionNom(), { ouvrirTracker() },
                listOf(
                        MenuTiroir.Lien("🎮", Textes.t("Jeux")) { startActivity(Intent(this, JeuxActivity::class.java)) },
                        MenuTiroir.Lien("📅", Textes.t("Calendrier")) { startActivity(Intent(this, CalendrierActivity::class.java)) },
                        MenuTiroir.Lien("✉️", Textes.t("Pôle Nord")) { startActivity(Intent(this, PoleNordActivity::class.java)) },
                        MenuTiroir.Lien("🎬", Textes.t("Vidéos")) { startActivity(Intent(this, VideosActivity::class.java)) },
                        MenuTiroir.Lien("📮", Textes.t("Cartes postales")) { startActivity(Intent(this, CartesActivity::class.java)) }),
                listOf(
                        MenuTiroir.Lien("🔔", Textes.t("Suivi sur l'écran de verrouillage")) { SuiviDirectService.demarrer(this) },
                        MenuTiroir.Lien("✨", Textes.t("Rechercher une mise à jour")) { MiseAJour.verifierMaintenant(this) },
                        MenuTiroir.Lien("🔐", Textes.t("Espace admin")) { AdminActivity.open(this) }))
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun versionNom(): String = try {
        packageManager.getPackageInfo(packageName, 0).versionName ?: ""
    } catch (e: Exception) { "" }

    companion object {
        const val EXTRA_TRACKER = "ouvrir_tracker"
    }
}
