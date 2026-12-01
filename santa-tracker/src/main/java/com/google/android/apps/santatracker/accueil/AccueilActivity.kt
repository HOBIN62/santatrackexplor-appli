package com.google.android.apps.santatracker.accueil

import android.Manifest
import android.annotation.SuppressLint
import android.app.Dialog
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.PopupMenu
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.widget.NestedScrollView
import com.airbnb.lottie.LottieAnimationView
import com.airbnb.lottie.LottieDrawable
import com.google.android.apps.santatracker.R
import com.google.android.apps.santatracker.admin.AdminActivity
import com.google.android.apps.santatracker.direct.MiseAJour
import com.google.android.apps.santatracker.direct.SuiviDirectService
import com.google.android.apps.santatracker.direct.Tournee
import com.google.android.apps.santatracker.direct.WidgetTournee
import com.google.android.apps.santatracker.games.SplashActivity
import com.google.android.apps.santatracker.launch.StartupActivity
import com.google.android.apps.santatracker.util.AdminClock

/**
 * SantaTrackExplor : l'accueil, c'est le village de l'appli.
 * Un chemin enneigé descend de l'atelier du père Noël ; chaque maison est un jeu, avec son
 * personnage Google devant la porte. Le bouton pour suivre le père Noël n'apparaît que
 * le 24 décembre, au départ.
 */
class AccueilActivity : AppCompatActivity() {

    private val horloge = Handler(Looper.getMainLooper())
    private val tic = object : Runnable {
        override fun run() {
            majEtat()
            horloge.postDelayed(this, 1000L)
        }
    }

    private lateinit var village: VillageView
    private lateinit var defilement: NestedScrollView
    private lateinit var neige: NeigeView
    private lateinit var entete: View
    private lateinit var phrase: TextView
    private lateinit var compte: LinearLayout
    private lateinit var direct: View
    private lateinit var directPastille: TextView
    private lateinit var directTitre: TextView
    private lateinit var directTexte: TextView
    private lateinit var directProgression: ProgressBar
    private val chiffres = ArrayList<TextView>()
    private var hautBarre = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AdminClock.init(this)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        setContentView(R.layout.activity_accueil)

        defilement = findViewById(R.id.defilement)
        neige = findViewById(R.id.neige)
        village = VillageView(this) { jeu -> presenter(jeu) }
        village.remplir(listOf(
                "Jouer" to Catalogue.jouer,
                "Jeux Android" to Catalogue.android,
                "Apprendre et créer" to Catalogue.apprendre))
        findViewById<FrameLayout>(R.id.support).addView(village,
                FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        // En-tête (dans le ciel) et liens (sur le lac gelé), posés sur le village
        entete = LayoutInflater.from(this).inflate(R.layout.ste_entete, village, false)
        village.addView(entete, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(70) })
        val pied = LayoutInflater.from(this).inflate(R.layout.ste_pied, village, false)
        village.addView(pied, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM).apply { bottomMargin = dp(40) })

        phrase = entete.findViewById(R.id.entete_phrase)
        compte = entete.findViewById(R.id.compte)
        direct = entete.findViewById(R.id.direct)
        directPastille = entete.findViewById(R.id.direct_pastille)
        directTitre = entete.findViewById(R.id.direct_titre)
        directTexte = entete.findViewById(R.id.direct_texte)
        directProgression = entete.findViewById(R.id.direct_progression)
        construireCompte()
        entete.findViewById<View>(R.id.bouton_suivre).setOnClickListener { ouvrirTracker() }
        direct.setOnClickListener { ouvrirTracker() }
        appui(entete.findViewById(R.id.bouton_suivre))
        entete.findViewById<View>(R.id.titre_village).setOnLongClickListener { AdminActivity.open(this); true }

        pied.findViewById<View>(R.id.lien_suivi).setOnClickListener { SuiviDirectService.demarrer(this) }
        pied.findViewById<View>(R.id.lien_maj).setOnClickListener { MiseAJour.verifierMaintenant(this) }
        pied.findViewById<TextView>(R.id.version).text = "SantaTrackExplor · version " + versionNom()

        val menu = findViewById<View>(R.id.bouton_menu)
        menu.setOnClickListener { menu(it) }
        appui(menu)
        val margeMenu = (menu.layoutParams as FrameLayout.LayoutParams).topMargin
        ViewCompat.setOnApplyWindowInsetsListener(defilement) { _, insets ->
            val barres = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            hautBarre = barres.top
            (menu.layoutParams as FrameLayout.LayoutParams).topMargin = margeMenu + barres.top
            menu.requestLayout()
            (entete.layoutParams as FrameLayout.LayoutParams).topMargin = dp(70) + barres.top
            entete.requestLayout()
            defilement.setPadding(0, 0, 0, barres.bottom)
            insets
        }

        defilement.setOnScrollChangeListener(NestedScrollView.OnScrollChangeListener { _, _, y, _, _ ->
            horloge.removeCallbacks(animer)
            horloge.postDelayed(animer, 120)
        })

        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(this,
                        Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 4243)
        }
        traiterIntent(intent)
    }

    private val animer = Runnable { village.animerVisibles(defilement.scrollY, defilement.scrollY + defilement.height) }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        traiterIntent(intent)
    }

    private fun traiterIntent(i: Intent?) {
        if (i?.getBooleanExtra(EXTRA_TRACKER, false) == true) {
            i.removeExtra(EXTRA_TRACKER)
            defilement.post { ouvrirTracker() }
        }
    }

    override fun onResume() {
        super.onResume()
        neige.actif = true; neige.invalidate()
        horloge.removeCallbacks(tic)
        horloge.post(tic)
        horloge.postDelayed(animer, 600)
        SuiviDirectService.demarrerSiTournee(this)
        WidgetTournee.majTous(this)
        MiseAJour.verifierAuDemarrage(this)
    }

    override fun onPause() {
        neige.actif = false
        horloge.removeCallbacks(tic)
        horloge.removeCallbacks(animer)
        super.onPause()
    }

    /* ---------- Compte à rebours et départ ---------- */

    private fun construireCompte() {
        val d = resources.displayMetrics.density
        listOf("JOURS", "H", "MIN", "S").forEachIndexed { i, etiquette ->
            val case = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setBackgroundResource(R.drawable.ste_chip_compte)
                minimumWidth = (62 * d).toInt()
                setPadding((8 * d).toInt(), (6 * d).toInt(), (8 * d).toInt(), (5 * d).toInt())
                elevation = 4 * d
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
                    ViewGroup.LayoutParams.WRAP_CONTENT).apply { if (i > 0) marginStart = (8 * d).toInt() })
        }
    }

    private fun majEtat() {
        val maintenant = AdminClock.now()
        when (val etat = Tournee.etat(this, maintenant)) {
            is Tournee.Etat.Avant -> {
                village.traineauParti = false
                direct.visibility = View.GONE
                compte.visibility = View.VISIBLE
                phrase.text = "Le père Noël décolle dans"
                val s = ((etat.depart - maintenant) / 1000).coerceAtLeast(0)
                val v = longArrayOf(s / 86400, (s % 86400) / 3600, (s % 3600) / 60, s % 60)
                for (i in 0 until 4) chiffres[i].text = String.format("%02d", v[i])
            }
            is Tournee.Etat.EnCours -> {
                village.traineauParti = true
                compte.visibility = View.GONE
                direct.visibility = View.VISIBLE
                phrase.text = "Le traîneau a décollé !"
                directPastille.text = "●  EN DIRECT · étape ${etat.numero} sur ${etat.total}"
                val suivante = etat.prochaine
                if (etat.enVol && suivante != null) {
                    directTitre.text = "En route vers ${suivante.ville}"
                    directTexte.text = "Arrivée dans " + chrono((suivante.arrivee - maintenant).coerceAtLeast(0)) +
                            "\n🎁 " + Tournee.formatCadeaux(etat.cadeaux) + " cadeaux distribués"
                } else {
                    directTitre.text = "Le père Noël est à ${etat.actuelle.ville}"
                    directTexte.text = "🎁 " + Tournee.formatCadeaux(etat.cadeaux) + " cadeaux distribués"
                }
                directProgression.progress = etat.progression
            }
            Tournee.Etat.Apres -> {
                village.traineauParti = false
                compte.visibility = View.GONE
                direct.visibility = View.GONE
                phrase.text = "Joyeux Noël ! Le père Noël est rentré au pôle Nord."
            }
        }
    }

    private fun chrono(ms: Long): String {
        val s = ms / 1000
        val h = s / 3600
        val m = (s % 3600) / 60
        val sec = s % 60
        return if (h > 0) String.format("%d h %02d", h, m) else String.format("%d min %02d s", m, sec)
    }

    private fun ouvrirTracker() {
        if (Tournee.etat(this) !is Tournee.Etat.EnCours) return
        try {
            startActivity(Intent().setClassName(this, "com.google.android.apps.santatracker.tracker.ui.TrackerActivity"))
        } catch (e: Exception) {
            Toast.makeText(this, "Impossible d'ouvrir la carte", Toast.LENGTH_SHORT).show()
        }
    }

    /* ---------- Fiche d'un jeu (avant de jouer) ---------- */

    private fun presenter(jeu: Catalogue.Jeu) {
        val dlg = Dialog(this)
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE)
        val v = LayoutInflater.from(this).inflate(R.layout.ste_intro_jeu, null)
        dlg.setContentView(v)
        dlg.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            setWindowAnimations(android.R.style.Animation_Dialog)
        }
        val carte = v.findViewById<View>(R.id.intro_carte)
        carte.clipToOutline = true
        v.findViewById<View>(R.id.intro_fond).setBackgroundColor(jeu.couleur)
        v.findViewById<TextView>(R.id.intro_titre).text = jeu.titre
        v.findViewById<TextView>(R.id.intro_texte).text = jeu.desc
        v.findViewById<TextView>(R.id.intro_info).text = when {
            jeu is Catalogue.Natif -> "Jeu Android · se joue sans Internet"
            jeu is Catalogue.Web && jeu.paysage -> "Tourne ton téléphone pour jouer · sans Internet"
            else -> "Se joue sans Internet"
        }
        val anim = v.findViewById<LottieAnimationView>(R.id.intro_anim)
        if (jeu is Catalogue.Web && jeu.scene == "elfexpress") {
            anim.visibility = View.GONE
            val im = v.findViewById<ImageView>(R.id.intro_image)
            im.visibility = View.VISIBLE
            try { assets.open("noel/st/v2026/img/scenes/elfexpress_2x.png").use { im.setImageBitmap(BitmapFactory.decodeStream(it)) } } catch (e: Exception) {}
        } else {
            anim.setAnimation(Catalogue.cheminCarte(jeu))
            anim.repeatMode = LottieDrawable.REVERSE
            anim.repeatCount = LottieDrawable.INFINITE
            anim.playAnimation()
        }
        v.findViewById<View>(R.id.intro_retour).setOnClickListener { dlg.dismiss() }
        v.setOnClickListener { dlg.dismiss() }
        carte.setOnClickListener { }
        val jouer = v.findViewById<View>(R.id.intro_jouer)
        appui(jouer)
        jouer.setOnClickListener { dlg.dismiss(); lancer(jeu) }
        dlg.show()
    }

    private fun lancer(jeu: Catalogue.Jeu) {
        when (jeu) {
            is Catalogue.Web -> JeuNoelActivity.ouvrir(this, jeu.scene, jeu.paysage)
            is Catalogue.Natif -> try {
                startActivity(SplashActivity.getIntent(this, R.drawable.android_game_cards_rocket_sleigh,
                        jeu.titreRes, jeu.module, jeu.fondSplash, jeu.paysage, null, null, packageName, jeu.classe))
            } catch (e: Exception) {
                Toast.makeText(this, "Ce jeu n'est pas disponible", Toast.LENGTH_SHORT).show()
            }
        }
    }

    /* ---------- Divers ---------- */

    private fun menu(ancre: View) {
        val p = PopupMenu(this, ancre)
        p.menu.add(0, 1, 0, "Suivi sur l'écran de verrouillage")
        p.menu.add(0, 2, 1, "Rechercher une mise à jour")
        p.menu.add(0, 3, 2, "Espace admin")
        p.menu.add(0, 4, 3, "Ancien village (2018)")
        p.setOnMenuItemClickListener {
            when (it.itemId) {
                1 -> SuiviDirectService.demarrer(this)
                2 -> MiseAJour.verifierMaintenant(this)
                3 -> AdminActivity.open(this)
                4 -> startActivity(Intent(this, StartupActivity::class.java))
            }
            true
        }
        p.show()
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun versionNom(): String = try {
        packageManager.getPackageInfo(packageName, 0).versionName ?: ""
    } catch (e: Exception) { "" }

    /** Petit enfoncement au toucher. */
    @SuppressLint("ClickableViewAccessibility")
    private fun appui(v: View) {
        v.setOnTouchListener { vue, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> vue.animate().scaleX(.95f).scaleY(.95f).setDuration(90).start()
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                    vue.animate().scaleX(1f).scaleY(1f).setDuration(140).start()
            }
            false
        }
    }

    companion object {
        const val EXTRA_TRACKER = "ouvrir_tracker"
    }
}
