package com.google.android.apps.santatracker.accueil

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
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
 * SantaTrackExplor : accueil de l'appli, version 2026.
 * Le village et les personnages de Google, en appli Android moderne :
 * compte à rebours, carte du tracker, jeux du village (copiés dans l'appli) et jeux Android.
 */
class AccueilActivity : AppCompatActivity() {

    private val horloge = Handler(Looper.getMainLooper())
    private val tic = object : Runnable {
        override fun run() {
            majEtat()
            horloge.postDelayed(this, 1000L)
        }
    }

    private lateinit var heroPastille: TextView
    private lateinit var heroTitre: TextView
    private lateinit var heroTexte: TextView
    private lateinit var heroBouton: TextView
    private lateinit var heroProgression: ProgressBar
    private lateinit var phrase: TextView
    private lateinit var compte: LinearLayout
    private lateinit var carteTracker: View
    private val chiffres = ArrayList<TextView>()
    private val animations = ArrayList<LottieAnimationView>()
    private var dernierEtat = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AdminClock.init(this)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        setContentView(R.layout.activity_accueil)

        heroPastille = findViewById(R.id.hero_pastille)
        heroTitre = findViewById(R.id.hero_titre)
        heroTexte = findViewById(R.id.hero_texte)
        heroBouton = findViewById(R.id.hero_bouton)
        heroProgression = findViewById(R.id.hero_progression)
        phrase = findViewById(R.id.entete_phrase)
        compte = findViewById(R.id.compte)
        carteTracker = findViewById(R.id.carte_tracker)

        // Le ciel passe sous la barre d'état ; le texte se décale d'autant
        val enteteTexte = findViewById<View>(R.id.entete_texte)
        val haut = enteteTexte.paddingTop
        val contenu = findViewById<View>(R.id.contenu)
        val bas = contenu.paddingBottom
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.defilement)) { _, insets ->
            val barres = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            enteteTexte.setPadding(enteteTexte.paddingLeft, haut + barres.top, enteteTexte.paddingRight, enteteTexte.paddingBottom)
            contenu.setPadding(contenu.paddingLeft, 0, contenu.paddingRight, bas + barres.bottom)
            insets
        }

        construireCompte()
        heroBouton.setOnClickListener { ouvrirTracker() }
        findViewById<View>(R.id.carte_tracker).setOnClickListener { ouvrirTracker() }
        appui(heroBouton)

        val sections = findViewById<LinearLayout>(R.id.sections)
        section(sections, "Jeux du village", "Les jeux des lutins de Google, à jouer sans Internet", Catalogue.jouer)
        section(sections, "Jeux Android", "Les classiques de l'appli Santa Tracker", Catalogue.android)
        section(sections, "Apprendre et créer", "Coder, dessiner, voyager avec les lutins", Catalogue.apprendre)

        findViewById<View>(R.id.bouton_menu).setOnClickListener { menu(it) }
        findViewById<View>(R.id.titre_appli).setOnLongClickListener { AdminActivity.open(this); true }
        findViewById<View>(R.id.lien_suivi).setOnClickListener { SuiviDirectService.demarrer(this) }
        findViewById<View>(R.id.lien_maj).setOnClickListener { MiseAJour.verifierMaintenant(this) }
        findViewById<TextView>(R.id.version).text = "SantaTrackExplor · version " + versionNom()

        // Les cartes s'animent quand on les voit
        val defilement = findViewById<NestedScrollView>(R.id.defilement)
        defilement.setOnScrollChangeListener(NestedScrollView.OnScrollChangeListener { _, _, _, _, _ ->
            horloge.removeCallbacks(animerVisibles)
            horloge.postDelayed(animerVisibles, 150)
        })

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
            heroBouton.post { ouvrirTracker() }
        }
    }

    override fun onResume() {
        super.onResume()
        dernierEtat = ""
        horloge.removeCallbacks(tic)
        horloge.post(tic)
        horloge.postDelayed(animerVisibles, 500)
        SuiviDirectService.demarrerSiTournee(this)
        WidgetTournee.majTous(this)
        MiseAJour.verifierAuDemarrage(this)
    }

    override fun onPause() {
        horloge.removeCallbacks(tic)
        horloge.removeCallbacks(animerVisibles)
        super.onPause()
    }

    /* ---------- Compte à rebours (cases rouges façon Google) ---------- */

    private fun construireCompte() {
        val d = resources.displayMetrics.density
        listOf("JOURS", "H", "MIN", "S").forEachIndexed { i, etiquette ->
            val case = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setBackgroundResource(R.drawable.ste_chip_compte)
                minimumWidth = (58 * d).toInt()
                setPadding((8 * d).toInt(), (6 * d).toInt(), (8 * d).toInt(), (5 * d).toInt())
                elevation = 3 * d
            }
            val n = TextView(this).apply {
                setTextColor(0xFFFFFFFF.toInt()); textSize = 24f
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
            compte.addView(case, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                    .apply { if (i > 0) marginStart = (8 * d).toInt() })
        }
    }

    private fun majCompte(ms: Long) {
        val s = (ms / 1000).coerceAtLeast(0)
        val v = longArrayOf(s / 86400, (s % 86400) / 3600, (s % 3600) / 60, s % 60)
        for (i in 0 until 4) chiffres[i].text = String.format("%02d", v[i])
    }

    /* ---------- État de la tournée ---------- */

    private fun majEtat() {
        val maintenant = AdminClock.now()
        val etatActuel = Tournee.etat(this, maintenant)
        // La carte et le bouton du tracker n'apparaissent que pendant la tournée (le 24 au départ)
        carteTracker.visibility = if (etatActuel is Tournee.Etat.EnCours) View.VISIBLE else View.GONE
        when (val etat = etatActuel) {
            is Tournee.Etat.Avant -> {
                compte.visibility = View.VISIBLE
                phrase.text = "Le père Noël décolle dans"
                majCompte(etat.depart - maintenant)
                if (dernierEtat != "avant") {
                    dernierEtat = "avant"
                    heroPastille.text = "Le 24 décembre à 11 h"
                    heroTitre.text = "Suivez le père Noël en direct"
                    heroTexte.text = "Le soir de Noël, suivez son traîneau ville après ville sur la carte, " +
                            "avec le nombre de cadeaux distribués."
                    heroProgression.visibility = View.GONE
                    heroBouton.text = "Voir le pôle Nord"
                }
            }
            is Tournee.Etat.EnCours -> {
                compte.visibility = View.GONE
                phrase.text = "Le père Noël est en route !"
                dernierEtat = "direct"
                heroPastille.text = "●  EN DIRECT · étape ${etat.numero} sur ${etat.total}"
                val suivante = etat.prochaine
                if (etat.enVol && suivante != null) {
                    heroTitre.text = "En route vers ${suivante.ville}"
                    heroTexte.text = "Arrivée dans " + chrono((suivante.arrivee - maintenant).coerceAtLeast(0)) +
                            "\n🎁 " + Tournee.formatCadeaux(etat.cadeaux) + " cadeaux distribués"
                } else {
                    heroTitre.text = "Le père Noël est à ${etat.actuelle.ville}"
                    heroTexte.text = (if (suivante != null) "Prochaine étape : ${suivante.ville}" else "Dernière étape !") +
                            "\n🎁 " + Tournee.formatCadeaux(etat.cadeaux) + " cadeaux distribués"
                }
                heroProgression.visibility = View.VISIBLE
                heroProgression.progress = etat.progression
                heroBouton.text = "Suivre le père Noël"
            }
            Tournee.Etat.Apres -> {
                compte.visibility = View.GONE
                phrase.text = "Joyeux Noël !"
                if (dernierEtat != "apres") {
                    dernierEtat = "apres"
                    heroPastille.text = "Tournée terminée"
                    heroTitre.text = "Le père Noël est rentré"
                    heroTexte.text = "Tous les cadeaux sont livrés. Rendez-vous le 24 décembre prochain !"
                    heroProgression.visibility = View.GONE
                    heroBouton.text = "Revoir la carte"
                }
            }
        }
    }

    private fun chrono(ms: Long): String {
        val s = ms / 1000
        val h = s / 3600
        val m = (s % 3600) / 60
        val sec = s % 60
        return if (h > 0) String.format("%d h %02d min", h, m) else String.format("%d min %02d s", m, sec)
    }

    private fun ouvrirTracker() {
        try {
            startActivity(Intent().setClassName(this,
                    "com.google.android.apps.santatracker.tracker.ui.TrackerActivity"))
        } catch (e: Exception) {
            Toast.makeText(this, "Impossible d'ouvrir la carte", Toast.LENGTH_SHORT).show()
        }
    }

    /* ---------- Sections de jeux ---------- */

    private fun section(parent: LinearLayout, titre: String, sousTitre: String, jeux: List<Catalogue.Jeu>) {
        parent.addView(TextView(this, null, 0, R.style.STE_Section).apply { text = titre },
                LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                        .apply { topMargin = dp(30) })
        parent.addView(TextView(this, null, 0, R.style.STE_SousSection).apply { text = sousTitre })
        val inflater = LayoutInflater.from(this)
        var ligne: LinearLayout? = null
        jeux.forEachIndexed { i, jeu ->
            if (i % 2 == 0) {
                ligne = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; clipChildren = false; clipToPadding = false }
                parent.addView(ligne, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(12) })
            }
            val v = inflater.inflate(R.layout.ste_item_carte, ligne, false)
            (v.layoutParams as LinearLayout.LayoutParams).apply {
                if (i % 2 == 0) marginEnd = dp(6) else marginStart = dp(6)
            }
            v.findViewById<View>(R.id.carte_fond).setBackgroundColor(jeu.couleur)
            v.findViewById<TextView>(R.id.carte_titre).text = jeu.titre
            v.findViewById<View>(R.id.carte_badge).visibility = if (jeu.nouveau) View.VISIBLE else View.GONE
            val anim = v.findViewById<LottieAnimationView>(R.id.carte_anim)
            if (jeu is Catalogue.Web && jeu.scene == "elfexpress") {
                anim.visibility = View.GONE
                val im = v.findViewById<ImageView>(R.id.carte_image)
                im.visibility = View.VISIBLE
                try {
                    assets.open("noel/st/v2026/img/scenes/elfexpress_2x.png").use { im.setImageBitmap(BitmapFactory.decodeStream(it)) }
                } catch (e: Exception) {
                }
            } else {
                anim.setAnimation(Catalogue.cheminCarte(jeu))
                anim.repeatMode = LottieDrawable.REVERSE
                anim.repeatCount = 1
                animations.add(anim)
            }
            v.contentDescription = jeu.titre
            v.setOnClickListener {
                if (anim.visibility == View.VISIBLE) anim.playAnimation()
                lancer(jeu)
            }
            appui(v)
            ligne?.addView(v)
        }
        // la dernière ligne garde deux colonnes
        if (jeux.size % 2 == 1) ligne?.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f).apply { marginStart = dp(6) })
    }

    private val animerVisibles = Runnable {
        val ecran = Rect()
        for (a in animations) {
            if (a.getGlobalVisibleRect(ecran) && ecran.height() > a.height / 2 && !a.isAnimating) a.playAnimation()
        }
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
                MotionEvent.ACTION_DOWN -> vue.animate().scaleX(.96f).scaleY(.96f).setDuration(90).start()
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
