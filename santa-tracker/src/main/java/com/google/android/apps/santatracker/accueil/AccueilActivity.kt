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
import com.google.android.apps.santatracker.launch.StartupActivity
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

    private lateinit var nuit: NuitView
    private lateinit var phrase: TextView
    private lateinit var compte: LinearLayout
    private lateinit var direct: View
    private val chiffres = ArrayList<TextView>()
    private var jourCle = ""
    private var musique: MediaPlayer? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AdminClock.init(this)
        Textes.init(this); Distant.init(this)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        setContentView(R.layout.activity_accueil)

        nuit = findViewById(R.id.nuit)
        phrase = findViewById(R.id.phrase)
        compte = findViewById(R.id.compte)
        direct = findViewById(R.id.direct)
        construireCompte()
        findViewById<TextView>(R.id.titre).text = Textes.t("Sur la piste du père Noël")
        findViewById<TextView>(R.id.direct_texte).text = Textes.t("✨ Une seule nuit par an ✨")
        findViewById<TextView>(R.id.credit).text = Textes.t("Personnages et jeux : Google Santa Tracker (Apache 2.0)")
        // le bouton magique déborde avec son halo et ses étoiles
        (direct as ViewGroup).clipChildren = false
        findViewById<ViewGroup>(R.id.entete).clipChildren = false
        findViewById<ViewGroup>(R.id.scene).clipChildren = false
        Thread {
            val v = try { Tournee.etapes(this).filter { it.lat != 0.0 || it.lng != 0.0 }.map { it.lat to it.lng } } catch (e: Exception) { emptyList() }
            nuit.post { nuit.villes = v }
        }.start()
        findViewById<View>(R.id.bouton_suivre).setOnClickListener { ouvrirTracker() }
        FicheJeu.appui(findViewById(R.id.bouton_suivre))
        findViewById<View>(R.id.titre).setOnLongClickListener { AdminActivity.open(this); true }

        // Barres du système : la nuit passe dessous
        val scene = findViewById<View>(R.id.scene)
        val entete = findViewById<View>(R.id.entete)
        val menu = findViewById<View>(R.id.bouton_menu)
        val son = findViewById<TextView>(R.id.bouton_musique)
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

    private fun traiterIntent(i: Intent?) {
        if (i?.getBooleanExtra(EXTRA_TRACKER, false) == true) {
            i.removeExtra(EXTRA_TRACKER)
            nuit.post { ouvrirTracker() }
        }
    }

    override fun onResume() {
        super.onResume()
        nuit.actif = true
        construireTuiles()
        horloge.removeCallbacks(tic)
        horloge.post(tic)
        SuiviDirectService.demarrerSiTournee(this)
        WidgetTournee.majTous(this)
        MiseAJour.verifierAuDemarrage(this)
        NotifTournee.programmer(this)
        // réglages envoyés par l'admin du site (message, calendrier, jeux ouverts)
        Distant.actualiser(this) { ok -> if (ok && !isFinishing) construireTuiles() }
        majMusique()
    }

    override fun onPause() {
        nuit.actif = false
        musique?.pause()
        horloge.removeCallbacks(tic)
        super.onPause()
    }

    override fun onDestroy() {
        musique?.release(); musique = null
        super.onDestroy()
    }

    /* ---------- Compte à rebours et départ ---------- */

    private fun construireCompte() {
        listOf("JOURS", "H", "MIN", "S").forEachIndexed { i, etiquette ->
            val case = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setBackgroundResource(R.drawable.ste_chip_compte)
                minimumWidth = dp(64)
                setPadding(dp(8), dp(6), dp(8), dp(5))
                elevation = dp(4).toFloat()
            }
            val n = TextView(this).apply {
                setTextColor(Color.WHITE); textSize = 28f
                typeface = ResourcesCompat.getFont(this@AccueilActivity, R.font.lobster)
                gravity = Gravity.CENTER; includeFontPadding = false
            }
            val e = TextView(this).apply {
                text = etiquette; setTextColor(0xE6FFFFFF.toInt()); textSize = 9.5f
                gravity = Gravity.CENTER; letterSpacing = .08f
                setTypeface(typeface, android.graphics.Typeface.BOLD)
            }
            case.addView(n); case.addView(e)
            chiffres.add(n)
            compte.addView(case, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT).apply { if (i > 0) marginStart = dp(8) })
        }
    }

    private fun majEtat() {
        val maintenant = AdminClock.now()
        when (val etat = Tournee.etat(this, maintenant)) {
            is Tournee.Etat.Avant -> {
                nuit.pereNoel = null
                direct.visibility = View.GONE
                compte.visibility = View.VISIBLE
                phrase.text = Textes.t("Le père Noël décolle dans")
                val s = ((etat.depart - maintenant) / 1000).coerceAtLeast(0)
                val v = longArrayOf(s / 86400, (s % 86400) / 3600, (s % 3600) / 60, s % 60)
                for (i in 0 until 4) chiffres[i].text = String.format("%02d", v[i])
            }
            is Tournee.Etat.EnCours -> {
                // le grand moment de l'année : rien sur le trajet ni les cadeaux, juste le bouton
                nuit.pereNoel = null
                compte.visibility = View.GONE
                phrase.text = Textes.t("Le père Noël est parti !")
                if (direct.visibility != View.VISIBLE) {
                    direct.visibility = View.VISIBLE
                    revelerBouton()
                }
            }
            Tournee.Etat.Apres -> {
                nuit.pereNoel = null
                compte.visibility = View.GONE
                direct.visibility = View.GONE
                phrase.text = Textes.t("Joyeux Noël ! Le père Noël est rentré au pôle Nord.")
            }
        }
        // le jeu du jour change à minuit
        if (Catalogue.cle(Catalogue.jeuDuJour(maintenant)) != jourCle) construireTuiles()
    }

    /** La première apparition de l'année est une explosion d'étoiles avec un « Ho ho ho ! » ; ensuite, en douceur. */
    private fun revelerBouton() {
        val b = findViewById<BoutonMagique>(R.id.bouton_suivre)
        val annee = java.util.Calendar.getInstance().apply { timeInMillis = AdminClock.now() }.get(java.util.Calendar.YEAR)
        val prefs = getSharedPreferences("santatrackexplor_accueil", MODE_PRIVATE)
        if (prefs.getInt("bouton_revele", 0) != annee) {
            prefs.edit().putInt("bouton_revele", annee).apply()
            b.post { b.reveler() }
            try {
                MediaPlayer().apply {
                    assets.openFd("noel/st/v2026/audio/736_476ca7cb8a4c733bad6291f1d6b70692_FX_santaVoice_1.ogg").use {
                        setDataSource(it.fileDescriptor, it.startOffset, it.length)
                    }
                    setOnCompletionListener { it.release() }
                    prepare(); start()
                }
            } catch (e: Exception) { }
        } else b.post { b.montrer() }
    }

    private fun ouvrirTracker() {
        if (Tournee.etat(this) !is Tournee.Etat.EnCours) {
            Toast.makeText(this, Textes.t("Le suivi commence le 24 décembre au départ du père Noël."), Toast.LENGTH_LONG).show()
            return
        }
        try {
            startActivity(Intent().setClassName(this, "com.google.android.apps.santatracker.tracker.ui.TrackerActivity"))
        } catch (e: Exception) {
            Toast.makeText(this, Textes.t("Impossible d'ouvrir la carte"), Toast.LENGTH_SHORT).show()
        }
    }

    /* ---------- Tuiles ---------- */

    private fun construireTuiles() {
        val conteneur = findViewById<LinearLayout>(R.id.tuiles)
        conteneur.removeAllViews()
        val maintenant = AdminClock.now()
        val jeu = Catalogue.jeuDuJour(maintenant)
        jourCle = Catalogue.cle(jeu)
        val ouverts = Catalogue.selection.count { Catalogue.estOuvert(it, maintenant) }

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

        // le jeu du jour, en grand
        val ligne0 = ligne(conteneur, 0)
        val t0 = tuile(ligne0, jeu.titre, Textes.t("Le jeu du jour"), jeu.couleur,
                if (Catalogue.nouveauAujourdhui(jeu, maintenant)) Textes.t("NOUVEAU AUJOURD'HUI") else Textes.t("LE JEU DU JOUR"), 122)
        val a0 = t0.findViewById<LottieAnimationView>(R.id.tuile_anim)
        a0.layoutParams.width = dp(210); a0.layoutParams.height = dp(150)
        (a0.layoutParams as FrameLayout.LayoutParams).bottomMargin = -dp(24)
        FicheJeu.afficher(this, jeu, a0, t0.findViewById(R.id.tuile_image), boucle = true)
        t0.setOnClickListener { FicheJeu.ouvrir(this, jeu) }

        val ligne1 = ligne(conteneur, 10)
        val tj = tuile(ligne1, Textes.t("Jeux"), Textes.t("{n} jeux · {o} ouverts", "n" to Catalogue.selection.size, "o" to ouverts), 0xFFE53950.toInt(), null, 118)
        carte(tj, "penguindash")
        tj.setOnClickListener { startActivity(Intent(this, JeuxActivity::class.java)) }
        val jourAvent = jourDuCalendrier(maintenant)
        val tc = tuile(ligne1, Textes.t("Calendrier"), if (jourAvent > 0) Textes.t("{n} cases sur 24", "n" to jourAvent) else Textes.t("Dès le 1er décembre"), 0xFF2E9E5A.toInt(), null, 118)
        carte(tc, "elfmaker")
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

    private fun jourDuCalendrier(maintenant: Long): Int {
        val c = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("Europe/Paris")).apply { timeInMillis = maintenant }
        return if (c.get(java.util.Calendar.MONTH) == java.util.Calendar.DECEMBER) minOf(24, c.get(java.util.Calendar.DAY_OF_MONTH)) else 0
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
        MenuNuit.ouvrir(this, versionNom(), listOf(
                MenuNuit.Choix("🔔", 0xFFE53950.toInt(), Textes.t("Suivi sur l'écran de verrouillage"),
                        Textes.t("Voir le père Noël sans ouvrir l'appli")) { SuiviDirectService.demarrer(this) },
                MenuNuit.Choix("✨", 0xFF2E9E5A.toInt(), Textes.t("Rechercher une mise à jour"),
                        Textes.t("Avoir la toute dernière version")) { MiseAJour.verifierMaintenant(this) },
                MenuNuit.Choix("🏡", 0xFF2F7BFF.toInt(), Textes.t("Ancien village (2018)"),
                        "Le Santa Tracker d'avant") { startActivity(Intent(this, StartupActivity::class.java)) },
                MenuNuit.Choix("🔐", 0xFF8C3DD6.toInt(), Textes.t("Espace admin"),
                        Textes.t("Réservé aux grands")) { AdminActivity.open(this) }
        ))
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun versionNom(): String = try {
        packageManager.getPackageInfo(packageName, 0).versionName ?: ""
    } catch (e: Exception) { "" }

    companion object {
        const val EXTRA_TRACKER = "ouvrir_tracker"
    }
}
