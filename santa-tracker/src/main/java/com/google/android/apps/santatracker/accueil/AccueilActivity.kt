package com.google.android.apps.santatracker.accueil

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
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
import androidx.annotation.ColorRes
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.google.android.apps.santatracker.R
import com.google.android.apps.santatracker.admin.AdminActivity
import com.google.android.apps.santatracker.direct.MiseAJour
import com.google.android.apps.santatracker.direct.SuiviDirectService
import com.google.android.apps.santatracker.direct.Tournee
import com.google.android.apps.santatracker.direct.WidgetTournee
import com.google.android.apps.santatracker.games.SplashActivity
import com.google.android.apps.santatracker.launch.StartupActivity
import com.google.android.apps.santatracker.util.AdminClock
import java.util.Calendar
import java.util.TimeZone

/**
 * SantaTrackExplor : nouvel accueil de l'appli.
 * Grande carte (compte à rebours / position en direct), mes jeux, les jeux classiques.
 * Le tracker, lui, reste celui de toujours.
 */
class AccueilActivity : AppCompatActivity() {

    private class MonJeu(val id: String, val titre: String, val texte: String, val emoji: String,
                         @DrawableRes val fond: Int, @ColorRes val couleur: Int)

    private class Classique(@StringRes val titre: Int, val texte: String, @DrawableRes val image: Int,
                            @DrawableRes val carte: Int, @StringRes val module: Int,
                            @ColorRes val couleur: Int, val paysage: Boolean, val classe: String)

    private val mesJeux = listOf(
            MonJeu("course-rennes", "Course de rennes",
                    "Pilote le traîneau dans le ciel et attrape les étoiles", "🦌",
                    R.drawable.ste_carte_violet, R.color.ste_violet),
            MonJeu("atelier-lutins", "Atelier des lutins",
                    "Emballe les cadeaux avant la fin du tapis roulant", "🎁",
                    R.drawable.ste_carte_turquoise, R.color.ste_turquoise),
            MonJeu("ou-est-pere-noel", "Où est le père Noël ?",
                    "Retrouve sur la carte les villes de la vraie tournée", "🌍",
                    R.drawable.ste_carte_bleu, R.color.ste_bleu)
    )

    private val classiques = listOf(
            Classique(R.string.rocket, "Évite les obstacles en fusée", R.drawable.classique_rocket,
                    R.drawable.android_game_cards_rocket_sleigh, R.string.feature_rocket_sleigh,
                    R.color.rocket_sleigh_splash_screen_background, true,
                    "com.google.android.apps.santatracker.rocketsleigh.RocketSleighActivity"),
            Classique(R.string.jetpack, "Attrape les cadeaux", R.drawable.classique_jetpack,
                    R.drawable.android_game_cards_elf_jetpack, R.string.feature_jetpack,
                    R.color.elf_jetpack_splash_screen_background, true,
                    "com.google.android.apps.jetpack.JetpackActivity"),
            Classique(R.string.swimming, "Nage entre les glaçons", R.drawable.classique_pingouin,
                    R.drawable.android_game_cards_penguin_swim, R.string.feature_penguin_swim,
                    R.color.penguin_swim_splash_screen_background, false,
                    "com.google.android.apps.santatracker.doodles.penguinswim.PenguinSwimActivity"),
            Classique(R.string.gumball, "Fais rouler les bonbons", R.drawable.classique_gumball,
                    R.drawable.android_game_cards_gumball_tilt, R.string.feature_gumball,
                    R.color.gumball_tilt_splash_screen_background, true,
                    "com.google.android.apps.gumball.GumballActivity")
    )

    private val horloge = Handler(Looper.getMainLooper())
    private val tic = object : Runnable {
        override fun run() {
            majHero()
            horloge.postDelayed(this, 1000L)
        }
    }

    private lateinit var hero: View
    private lateinit var heroPastille: TextView
    private lateinit var heroTitre: TextView
    private lateinit var heroTexte: TextView
    private lateinit var heroDeco: TextView
    private lateinit var heroBouton: TextView
    private lateinit var heroProgression: ProgressBar
    private val vuesRecords = HashMap<String, TextView>()
    private var dernierEtat = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AdminClock.init(this)
        setContentView(R.layout.activity_accueil)

        hero = findViewById(R.id.hero)
        heroPastille = findViewById(R.id.hero_pastille)
        heroTitre = findViewById(R.id.hero_titre)
        heroTexte = findViewById(R.id.hero_texte)
        heroDeco = findViewById(R.id.hero_deco)
        heroBouton = findViewById(R.id.hero_bouton)
        heroProgression = findViewById(R.id.hero_progression)

        heroBouton.setOnClickListener { ouvrirTracker() }
        hero.setOnClickListener { if (Tournee.etat(this) is Tournee.Etat.EnCours) ouvrirTracker() }
        appui(heroBouton)

        construireMesJeux()
        construireClassiques()

        findViewById<View>(R.id.bouton_menu).setOnClickListener { menu(it) }
        findViewById<View>(R.id.titre_bloc).setOnLongClickListener { AdminActivity.open(this); true }
        findViewById<View>(R.id.lien_suivi).setOnClickListener { SuiviDirectService.demarrer(this) }
        findViewById<View>(R.id.lien_maj).setOnClickListener { MiseAJour.verifierMaintenant(this) }
        findViewById<TextView>(R.id.version).text = "SantaTrackExplor · version " + versionNom()

        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(this,
                        Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 4243)
        }

        if (savedInstanceState == null) entree()
        traiterIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        traiterIntent(intent)
    }

    private fun traiterIntent(i: Intent?) {
        if (i?.getBooleanExtra(EXTRA_TRACKER, false) == true) {
            i.removeExtra(EXTRA_TRACKER)
            hero.post { ouvrirTracker() }
        }
    }

    override fun onResume() {
        super.onResume()
        dernierEtat = ""
        horloge.removeCallbacks(tic)
        horloge.post(tic)
        for ((id, vue) in vuesRecords) vue.text = texteRecord(Records.lire(this, id))
        SuiviDirectService.demarrerSiTournee(this)
        WidgetTournee.majTous(this)
        MiseAJour.verifierAuDemarrage(this)
    }

    override fun onPause() {
        horloge.removeCallbacks(tic)
        super.onPause()
    }

    /* ---------- Grande carte ---------- */

    private fun majHero() {
        val maintenant = AdminClock.now()
        when (val etat = Tournee.etat(this, maintenant)) {
            is Tournee.Etat.Avant -> {
                changerFond("avant", R.drawable.ste_hero_avant, "🎅")
                val reste = (etat.depart - maintenant).coerceAtLeast(0)
                val jours = joursAvant(maintenant, etat.depart)
                heroPastille.text = "Départ le 24 décembre à 11 h"
                if (jours >= 1) {
                    heroTitre.textSize = 52f
                    heroTitre.text = if (jours == 1) "Demain !" else "J-$jours"
                    heroTexte.text = "Encore " + duree(reste) + " avant le décollage du pôle Nord"
                } else {
                    heroTitre.textSize = 46f
                    heroTitre.text = chrono(reste)
                    heroTexte.text = "C'est aujourd'hui ! Le père Noël décolle bientôt."
                }
                heroProgression.visibility = View.GONE
                heroBouton.visibility = View.GONE
            }
            is Tournee.Etat.EnCours -> {
                changerFond("direct", R.drawable.ste_hero_direct, "🛷")
                heroPastille.text = "●  EN DIRECT · étape ${etat.numero} sur ${etat.total}"
                heroTitre.textSize = 32f
                val suivante = etat.prochaine
                if (etat.enVol && suivante != null) {
                    heroTitre.text = "En route vers ${suivante.ville}"
                    heroTexte.text = "Arrivée dans " + chrono((suivante.arrivee - maintenant).coerceAtLeast(0)) +
                            "\n🎁 " + Tournee.formatCadeaux(etat.cadeaux) + " cadeaux distribués"
                } else {
                    heroTitre.text = "À ${etat.actuelle.ville}"
                    heroTexte.text = (if (suivante != null) "Ensuite : ${suivante.ville}" else "Dernière étape !") +
                            "\n🎁 " + Tournee.formatCadeaux(etat.cadeaux) + " cadeaux distribués"
                }
                heroProgression.visibility = View.VISIBLE
                heroProgression.progress = etat.progression
                heroBouton.visibility = View.VISIBLE
            }
            Tournee.Etat.Apres -> {
                changerFond("apres", R.drawable.ste_hero_apres, "🎄")
                heroPastille.text = "Tournée terminée"
                heroTitre.textSize = 40f
                heroTitre.text = "Joyeux Noël !"
                heroTexte.text = "Le père Noël est rentré au pôle Nord. Rendez-vous le 24 décembre prochain."
                heroProgression.visibility = View.GONE
                heroBouton.visibility = View.GONE
            }
        }
    }

    private fun changerFond(cle: String, @DrawableRes fond: Int, deco: String) {
        if (dernierEtat == cle) return
        dernierEtat = cle
        hero.setBackgroundResource(fond)
        heroDeco.text = deco
    }

    private fun joursAvant(maintenant: Long, depart: Long): Int {
        val tz = TimeZone.getTimeZone("Europe/Paris")
        val a = Calendar.getInstance(tz).apply { timeInMillis = maintenant }
        val b = Calendar.getInstance(tz).apply { timeInMillis = depart }
        var n = 0
        while ((a.get(Calendar.YEAR) < b.get(Calendar.YEAR) ||
                        a.get(Calendar.DAY_OF_YEAR) < b.get(Calendar.DAY_OF_YEAR)) && n < 400) {
            a.add(Calendar.DAY_OF_YEAR, 1); n++
        }
        return n
    }

    private fun duree(ms: Long): String {
        val s = ms / 1000
        val j = s / 86400
        val h = (s % 86400) / 3600
        val m = (s % 3600) / 60
        val sec = s % 60
        return if (j > 0) String.format("%d j %02d h %02d min %02d s", j, h, m, sec)
        else String.format("%02d h %02d min %02d s", h, m, sec)
    }

    private fun chrono(ms: Long): String {
        val s = ms / 1000
        val h = s / 3600
        val m = (s % 3600) / 60
        val sec = s % 60
        return if (h > 0) String.format("%d:%02d:%02d", h, m, sec) else String.format("%d min %02d s", m, sec)
    }

    private fun ouvrirTracker() {
        when (val etat = Tournee.etat(this)) {
            is Tournee.Etat.EnCours -> {
                try {
                    startActivity(Intent().setClassName(this,
                            "com.google.android.apps.santatracker.tracker.ui.TrackerActivity"))
                } catch (e: Exception) {
                    Toast.makeText(this, "Impossible d'ouvrir la carte", Toast.LENGTH_SHORT).show()
                }
            }
            is Tournee.Etat.Avant -> Toast.makeText(this,
                    "La carte s'ouvre au décollage du père Noël, le 24 décembre à 11 h.",
                    Toast.LENGTH_LONG).show()
            Tournee.Etat.Apres -> Toast.makeText(this,
                    "La tournée est terminée. Rendez-vous le 24 décembre prochain !",
                    Toast.LENGTH_LONG).show()
        }
    }

    /* ---------- Jeux ---------- */

    private fun texteRecord(r: Int): String =
            if (r > 0) "🏆  Record : " + Tournee.formatCadeaux(r.toLong()) else "✨  Nouveau"

    private fun construireMesJeux() {
        val conteneur = findViewById<LinearLayout>(R.id.mes_jeux)
        val inflater = LayoutInflater.from(this)
        for (j in mesJeux) {
            val v = inflater.inflate(R.layout.ste_item_mon_jeu, conteneur, false)
            v.setBackgroundResource(j.fond)
            v.findViewById<TextView>(R.id.jeu_emoji).text = j.emoji
            v.findViewById<TextView>(R.id.jeu_titre).text = j.titre
            v.findViewById<TextView>(R.id.jeu_texte).text = j.texte
            v.findViewById<TextView>(R.id.jeu_jouer).setTextColor(ContextCompat.getColor(this, j.couleur))
            val record = v.findViewById<TextView>(R.id.jeu_record)
            record.text = texteRecord(Records.lire(this, j.id))
            vuesRecords[j.id] = record
            v.contentDescription = "Jouer à ${j.titre}"
            v.setOnClickListener { JeuWebActivity.ouvrir(this, j.id) }
            appui(v)
            conteneur.addView(v)
        }
    }

    private fun construireClassiques() {
        val conteneur = findViewById<LinearLayout>(R.id.classiques)
        val inflater = LayoutInflater.from(this)
        val ecart = (12 * resources.displayMetrics.density).toInt()
        var ligne: LinearLayout? = null
        classiques.forEachIndexed { i, c ->
            if (i % 2 == 0) {
                ligne = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = ecart }
                    clipToPadding = false
                    clipChildren = false
                }
                conteneur.addView(ligne)
            }
            val v = inflater.inflate(R.layout.ste_item_classique, ligne, false)
            (v.layoutParams as LinearLayout.LayoutParams).apply {
                if (i % 2 == 0) marginEnd = ecart / 2 else marginStart = ecart / 2
            }
            v.findViewById<ImageView>(R.id.classique_image).setImageResource(c.image)
            v.findViewById<TextView>(R.id.classique_titre).setText(c.titre)
            v.findViewById<TextView>(R.id.classique_texte).text = c.texte
            v.setOnClickListener { lancerClassique(c) }
            appui(v)
            ligne?.addView(v)
        }
    }

    private fun lancerClassique(c: Classique) {
        try {
            startActivity(SplashActivity.getIntent(this, c.carte, c.titre, c.module, c.couleur,
                    c.paysage, null, null, packageName, c.classe))
        } catch (e: Exception) {
            Toast.makeText(this, "Ce jeu n'est pas disponible", Toast.LENGTH_SHORT).show()
        }
    }

    /* ---------- Divers ---------- */

    private fun menu(ancre: View) {
        val p = PopupMenu(this, ancre)
        p.menu.add(0, 1, 0, "Suivi sur l'écran de verrouillage")
        p.menu.add(0, 2, 1, "Rechercher une mise à jour")
        p.menu.add(0, 3, 2, "Espace admin")
        p.menu.add(0, 4, 3, "Ancien village de Google")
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

    private fun versionNom(): String = try {
        packageManager.getPackageInfo(packageName, 0).versionName ?: ""
    } catch (e: Exception) { "" }

    /** Petit enfoncement au toucher. */
    @SuppressLint("ClickableViewAccessibility")
    private fun appui(v: View) {
        v.setOnTouchListener { vue, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> vue.animate().scaleX(.97f).scaleY(.97f).setDuration(90).start()
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                    vue.animate().scaleX(1f).scaleY(1f).setDuration(140).start()
            }
            false
        }
    }

    /** Une seule entrée animée : les blocs montent l'un après l'autre. */
    private fun entree() {
        val contenu = findViewById<LinearLayout>(R.id.contenu)
        val d = resources.displayMetrics.density
        for (i in 0 until contenu.childCount) {
            val v = contenu.getChildAt(i)
            v.alpha = 0f
            v.translationY = 22 * d
            v.animate().alpha(1f).translationY(0f)
                    .setStartDelay((i * 45L).coerceAtMost(400L)).setDuration(380).start()
        }
    }

    companion object {
        const val EXTRA_TRACKER = "ouvrir_tracker"
    }
}
