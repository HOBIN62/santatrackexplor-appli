package com.google.android.apps.santatracker.accueil

import android.Manifest
import android.annotation.SuppressLint
import android.app.Dialog
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.view.Window
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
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
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.LinearSmoothScroller
import androidx.recyclerview.widget.RecyclerView
import com.airbnb.lottie.LottieAnimationView
import com.airbnb.lottie.LottieDrawable
import com.bumptech.glide.Glide
import com.bumptech.glide.load.DecodeFormat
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
 * SantaTrackExplor : accueil 2026, façon Santa Tracker.
 * En haut le village et le compte à rebours ; puis les étages illustrés du village des lutins,
 * avec les cartes des jeux posées en zigzag. Le badge « Suivre le père Noël » n'apparaît
 * que le 24 décembre, au départ.
 */
class AccueilActivity : AppCompatActivity() {

    private class Etage(val module: String, val guirlande: Int, val jeux: List<Catalogue.Jeu>)

    private val modules = listOf(
            "toymaking" to 0xFFA0E1F7.toInt(), "disco" to 0xFFC1E8ED.toInt(), "kitchen" to 0xFFFBEFF3.toInt(),
            "greenhouse" to 0xFFA8E9A2.toInt(), "wrapping" to 0xFF9FCEFF.toInt(), "sciencelab" to 0xFFCDE7F6.toInt(),
            "gym" to 0xFFA8E9A2.toInt(), "nursery" to 0xFF9FCEFF.toInt(), "movies" to 0xFFCDC2FA.toInt(),
            "transithub" to 0xFF80DEEA.toInt(), "android" to 0xFFFADCBC.toInt()
    )

    private val etages: List<Etage> by lazy {
        Catalogue.selection.chunked(6).mapIndexed { i, jeux ->
            val (m, c) = modules[i % modules.size]
            Etage(m, c, jeux)
        }
    }

    private val horloge = Handler(Looper.getMainLooper())
    private val tic = object : Runnable {
        override fun run() {
            hero?.let { majHero(it) }
            horloge.postDelayed(this, 1000L)
        }
    }

    private var hero: HeroVue? = null
    private var hautBarre = 0
    private lateinit var liste: RecyclerView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AdminClock.init(this)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        setContentView(R.layout.activity_accueil)

        liste = findViewById(R.id.liste)
        liste.layoutManager = LinearLayoutManager(this)
        liste.adapter = Adaptateur()
        liste.setItemViewCacheSize(4)

        val musiqueBouton = findViewById<TextView>(R.id.bouton_musique)
        musiqueBouton.setOnClickListener {
            val p = getSharedPreferences("santatrackexplor_accueil", MODE_PRIVATE)
            val on = !p.getBoolean("musique", true)
            p.edit().putBoolean("musique", on).apply()
            majMusique()
        }
        appui(musiqueBouton)
        val menu = findViewById<View>(R.id.bouton_menu)
        menu.setOnClickListener { menu(it) }
        menu.setOnLongClickListener { AdminActivity.open(this); true }
        appui(menu)

        val margeMenu = (menu.layoutParams as FrameLayout.LayoutParams).topMargin
        ViewCompat.setOnApplyWindowInsetsListener(liste) { _, insets ->
            val barres = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            hautBarre = barres.top
            (menu.layoutParams as FrameLayout.LayoutParams).topMargin = margeMenu + barres.top
            menu.requestLayout()
            (musiqueBouton.layoutParams as FrameLayout.LayoutParams).topMargin = margeMenu + barres.top
            musiqueBouton.requestLayout()
            liste.setPadding(0, 0, 0, barres.bottom)
            hero?.let { it.ciel.setPadding(it.ciel.paddingLeft, dp(70) + hautBarre, it.ciel.paddingRight, it.ciel.paddingBottom) }
            insets
        }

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
            liste.post { ouvrirTracker() }
        }
    }

    override fun onResume() {
        super.onResume()
        horloge.removeCallbacks(tic)
        horloge.post(tic)
        SuiviDirectService.demarrerSiTournee(this)
        WidgetTournee.majTous(this)
        MiseAJour.verifierAuDemarrage(this)
        NotifTournee.programmer(this)
        majMusique()
        liste.adapter?.notifyDataSetChanged()
    }

    /* ---------- Musique douce du village ---------- */

    private var musique: android.media.MediaPlayer? = null

    private fun majMusique() {
        val on = getSharedPreferences("santatrackexplor_accueil", MODE_PRIVATE).getBoolean("musique", true)
        findViewById<TextView>(R.id.bouton_musique).apply {
            alpha = if (on) 1f else 0.55f
            contentDescription = if (on) "Couper la musique" else "Mettre la musique"
        }
        if (!on) { musique?.pause(); return }
        try {
            if (musique == null) {
                musique = android.media.MediaPlayer().apply {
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

    override fun onDestroy() {
        musique?.release(); musique = null
        super.onDestroy()
    }

    override fun onPause() {
        musique?.pause()
        horloge.removeCallbacks(tic)
        super.onPause()
    }

    /* ---------- En-tête : titre, compte à rebours, badge du 24 ---------- */

    private inner class HeroVue(v: View) : RecyclerView.ViewHolder(v) {
        val ciel: View = v.findViewById(R.id.hero_ciel)
        val phrase: TextView = v.findViewById(R.id.hero_phrase)
        val compte: LinearLayout = v.findViewById(R.id.compte)
        val direct: View = v.findViewById(R.id.direct)
        val pastille: TextView = v.findViewById(R.id.direct_pastille)
        val titre: TextView = v.findViewById(R.id.direct_titre)
        val texte: TextView = v.findViewById(R.id.direct_texte)
        val progression: ProgressBar = v.findViewById(R.id.direct_progression)
        val chiffres = ArrayList<TextView>()

        init {
            val d = resources.displayMetrics.density
            listOf("JOURS", "H", "MIN", "S").forEachIndexed { i, etiquette ->
                val case = LinearLayout(this@AccueilActivity).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER
                    setBackgroundResource(R.drawable.ste_chip_compte)
                    minimumWidth = (62 * d).toInt()
                    setPadding((8 * d).toInt(), (6 * d).toInt(), (8 * d).toInt(), (5 * d).toInt())
                    elevation = 4 * d
                }
                val n = TextView(this@AccueilActivity).apply {
                    setTextColor(0xFFFFFFFF.toInt()); textSize = 28f
                    typeface = ResourcesCompat.getFont(this@AccueilActivity, R.font.lobster)
                    gravity = Gravity.CENTER; includeFontPadding = false
                }
                val e = TextView(this@AccueilActivity).apply {
                    text = etiquette; setTextColor(0xE6FFFFFF.toInt()); textSize = 9.5f
                    gravity = Gravity.CENTER; letterSpacing = .08f
                    setTypeface(typeface, android.graphics.Typeface.BOLD)
                }
                case.addView(n); case.addView(e)
                chiffres.add(n)
                compte.addView(case, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT).apply { if (i > 0) marginStart = (8 * d).toInt() })
            }
            PereNoelAnime.preparer(v.findViewById(R.id.hero_pere_noel), 0.78f)
            val badge = v.findViewById<ImageView>(R.id.badge_suivre)
            try {
                assets.open("noel/st/v2026/scenes/modvil/img/suivre-pere-noel.webp").use { badge.setImageBitmap(BitmapFactory.decodeStream(it)) }
            } catch (e: Exception) {
            }
            badge.setOnClickListener { ouvrirTracker() }
            appui(badge)
            v.findViewById<View>(R.id.direct).setOnClickListener { ouvrirTracker() }
            Glide.with(v).load(Uri.parse("file:///android_asset/noel/st/v2026/scenes/modvil/img/top.png"))
                    .format(DecodeFormat.PREFER_RGB_565).into(v.findViewById(R.id.hero_village))
            val jouer = v.findViewById<View>(R.id.bouton_jouer)
            jouer.setOnClickListener {
                val s = object : LinearSmoothScroller(this@AccueilActivity) {
                    override fun getVerticalSnapPreference() = SNAP_TO_START
                }
                s.targetPosition = 2
                liste.layoutManager?.startSmoothScroll(s)
            }
            appui(jouer)
            ciel.setPadding(ciel.paddingLeft, dp(70) + hautBarre, ciel.paddingRight, ciel.paddingBottom)
        }
    }

    private fun majHero(h: HeroVue) {
        val maintenant = AdminClock.now()
        when (val etat = Tournee.etat(this, maintenant)) {
            is Tournee.Etat.Avant -> {
                h.direct.visibility = View.GONE
                h.compte.visibility = View.VISIBLE
                h.phrase.text = "Le père Noël décolle dans"
                val s = ((etat.depart - maintenant) / 1000).coerceAtLeast(0)
                val v = longArrayOf(s / 86400, (s % 86400) / 3600, (s % 3600) / 60, s % 60)
                for (i in 0 until 4) h.chiffres[i].text = String.format("%02d", v[i])
            }
            is Tournee.Etat.EnCours -> {
                h.compte.visibility = View.GONE
                h.direct.visibility = View.VISIBLE
                h.phrase.text = "Le père Noël est parti ! Touche le traîneau pour le suivre"
                h.pastille.text = "●  EN DIRECT · étape ${etat.numero} sur ${etat.total}"
                val suivante = etat.prochaine
                if (etat.enVol && suivante != null) {
                    h.titre.text = "En route vers ${suivante.ville}"
                    h.texte.text = "Arrivée dans " + chrono((suivante.arrivee - maintenant).coerceAtLeast(0)) +
                            " · 🎁 " + Tournee.formatCadeaux(etat.cadeaux)
                } else {
                    h.titre.text = "Le père Noël est à ${etat.actuelle.ville}"
                    h.texte.text = "🎁 " + Tournee.formatCadeaux(etat.cadeaux) + " cadeaux distribués"
                }
                h.progression.progress = etat.progression
            }
            Tournee.Etat.Apres -> {
                h.compte.visibility = View.GONE
                h.direct.visibility = View.GONE
                h.phrase.text = "Joyeux Noël ! Le père Noël est rentré au pôle Nord."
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
        if (Tournee.etat(this) !is Tournee.Etat.EnCours) {
            Toast.makeText(this, "Le suivi commence le 24 décembre au départ du père Noël.", Toast.LENGTH_LONG).show()
            return
        }
        try {
            startActivity(Intent().setClassName(this, "com.google.android.apps.santatracker.tracker.ui.TrackerActivity"))
        } catch (e: Exception) {
            Toast.makeText(this, "Impossible d'ouvrir la carte", Toast.LENGTH_SHORT).show()
        }
    }

    /* ---------- Étages du village ---------- */

    private inner class EtageVue(v: View) : RecyclerView.ViewHolder(v) {
        val fond: ImageView = v.findViewById(R.id.etage_fond)
        val cartes: LinearLayout = v.findViewById(R.id.etage_cartes)
        val guirlande: GuirlandeView = v.findViewById(R.id.etage_guirlande)
        val anims = ArrayList<LottieAnimationView>()
    }

    private fun remplirEtage(h: EtageVue, position: Int) {
        val e = etages[position]
        h.guirlande.couleur = e.guirlande
        Glide.with(h.fond).load(Uri.parse("file:///android_asset/noel/st/v2026/scenes/modvil/img/modules/${e.module}/mobile.png"))
                .format(DecodeFormat.PREFER_RGB_565).into(h.fond)
        h.cartes.removeAllViews()
        h.anims.clear()
        val ecran = resources.displayMetrics.widthPixels
        val marge = dp(14)
        val ecart = dp(12)
        val largeur = (ecran - marge * 2 - ecart) / 2
        var ligne: LinearLayout? = null
        e.jeux.forEachIndexed { i, jeu ->
            if (i % 2 == 0) {
                ligne = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; clipChildren = false; clipToPadding = false }
                h.cartes.addView(ligne, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT).apply { if (i > 0) topMargin = dp(18) })
            }
            val c = LayoutInflater.from(this).inflate(R.layout.ste_item_carte, ligne, false)
            (c as com.google.android.material.card.MaterialCardView).setCardBackgroundColor(jeu.couleur)
            c.findViewById<TextView>(R.id.carte_titre).text = jeu.titre
            c.findViewById<View>(R.id.carte_dessin).layoutParams.height = (largeur * 0.70f).toInt()
            val badge = c.findViewById<TextView>(R.id.carte_badge)
            val maintenant = AdminClock.now()
            val ouvert = Catalogue.estOuvert(jeu, maintenant)
            when {
                !ouvert -> {
                    badge.visibility = View.VISIBLE; badge.text = "🔒  " + Catalogue.texteOuverture(jeu)
                    badge.setBackgroundResource(R.drawable.ste_cadenas); badge.setTextColor(0xFFFFFFFF.toInt())
                }
                Catalogue.nouveauAujourdhui(jeu, maintenant) -> { badge.visibility = View.VISIBLE; badge.text = "NOUVEAU" }
                jeu is Catalogue.Natif -> { badge.visibility = View.VISIBLE; badge.text = "ANDROID" }
            }
            c.findViewById<View>(R.id.carte_dessin).alpha = if (ouvert) 1f else 0.35f
            val anim = c.findViewById<LottieAnimationView>(R.id.carte_anim)
            if (jeu is Catalogue.Web && jeu.scene == "elfexpress") {
                anim.visibility = View.GONE
                val im = c.findViewById<ImageView>(R.id.carte_image)
                im.visibility = View.VISIBLE
                Glide.with(im).load(Uri.parse("file:///android_asset/noel/st/v2026/img/scenes/elfexpress_2x.png")).into(im)
            } else {
                anim.setAnimation(Catalogue.cheminCarte(jeu))
                anim.repeatMode = LottieDrawable.REVERSE
                anim.repeatCount = 1
                h.anims.add(anim)
            }
            c.contentDescription = jeu.titre
            c.setOnClickListener {
                if (anim.visibility == View.VISIBLE) anim.playAnimation()
                if (Catalogue.estOuvert(jeu, AdminClock.now())) presenter(jeu)
                else Toast.makeText(this, "Patience ! « ${jeu.titre} » s'ouvre le ${Catalogue.jour(jeu)} décembre.", Toast.LENGTH_LONG).show()
            }
            appui(c)
            // colonne de droite un peu plus bas : effet de zigzag
            ligne?.addView(c, LinearLayout.LayoutParams(largeur, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                if (i % 2 == 0) marginStart = marge else { marginStart = ecart; topMargin = dp(34) }
            })
        }
    }

    /* ---------- Bas de page ---------- */

    private inner class PiedVue(v: View) : RecyclerView.ViewHolder(v) {
        init {
            Glide.with(v).load(Uri.parse("file:///android_asset/noel/st/v2026/scenes/modvil/img/modules/footer/mobile.png"))
                    .format(DecodeFormat.PREFER_RGB_565).into(v.findViewById<ImageView>(R.id.pied_fond))
            v.findViewById<View>(R.id.lien_suivi).setOnClickListener { SuiviDirectService.demarrer(this@AccueilActivity) }
            v.findViewById<View>(R.id.lien_maj).setOnClickListener { MiseAJour.verifierMaintenant(this@AccueilActivity) }
            v.findViewById<TextView>(R.id.version).text = "SantaTrackExplor · version " + versionNom()
        }
    }

    private inner class JourVue(v: View) : RecyclerView.ViewHolder(v) {
        val carte: com.google.android.material.card.MaterialCardView = v.findViewById(R.id.jour_carte)
        val anim: LottieAnimationView = v.findViewById(R.id.jour_anim)
        val image: ImageView = v.findViewById(R.id.jour_image)
        val pastille: TextView = v.findViewById(R.id.jour_pastille)
        val titre: TextView = v.findViewById(R.id.jour_titre)
        var cle = ""
        init {
            appui(carte)
            appui(v.findViewById(R.id.jour_jouer))
        }
    }

    private fun remplirJour(h: JourVue) {
        val maintenant = AdminClock.now()
        val jeu = Catalogue.jeuDuJour(maintenant)
        h.carte.setCardBackgroundColor(jeu.couleur)
        h.titre.text = jeu.titre
        h.pastille.text = if (Catalogue.nouveauAujourdhui(jeu, maintenant)) "NOUVEAU AUJOURD'HUI" else "LE JEU DU JOUR"
        if (h.cle != Catalogue.cle(jeu)) {
            h.cle = Catalogue.cle(jeu)
            if (jeu is Catalogue.Web && jeu.scene == "elfexpress") {
                h.anim.visibility = View.GONE; h.image.visibility = View.VISIBLE
                Glide.with(h.image).load(Uri.parse("file:///android_asset/noel/st/v2026/img/scenes/elfexpress_2x.png")).into(h.image)
            } else {
                h.image.visibility = View.GONE; h.anim.visibility = View.VISIBLE
                h.anim.setAnimation(Catalogue.cheminCarte(jeu))
                h.anim.repeatMode = LottieDrawable.REVERSE
                h.anim.repeatCount = LottieDrawable.INFINITE
                h.anim.playAnimation()
            }
        }
        val ouvrir = View.OnClickListener { presenter(jeu) }
        h.carte.setOnClickListener(ouvrir)
        h.itemView.findViewById<View>(R.id.jour_jouer).setOnClickListener(ouvrir)
    }

    private inner class Adaptateur : RecyclerView.Adapter<RecyclerView.ViewHolder>() {
        override fun getItemCount() = etages.size + 3
        override fun getItemViewType(position: Int) = when (position) {
            0 -> 0
            1 -> 3
            itemCount - 1 -> 2
            else -> 1
        }

        override fun onCreateViewHolder(parent: ViewGroup, type: Int): RecyclerView.ViewHolder {
            val inf = LayoutInflater.from(parent.context)
            return when (type) {
                0 -> HeroVue(inf.inflate(R.layout.ste_item_hero, parent, false)).also { hero = it; majHero(it) }
                2 -> PiedVue(inf.inflate(R.layout.ste_item_pied, parent, false))
                3 -> JourVue(inf.inflate(R.layout.ste_item_jour, parent, false))
                else -> EtageVue(inf.inflate(R.layout.ste_item_etage, parent, false))
            }
        }

        override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
            if (holder is EtageVue) remplirEtage(holder, position - 2)
            if (holder is HeroVue) majHero(holder)
            if (holder is JourVue) remplirJour(holder)
        }

        override fun onViewAttachedToWindow(holder: RecyclerView.ViewHolder) {
            if (holder is EtageVue) holder.anims.forEachIndexed { i, a -> a.postDelayed({ a.playAnimation() }, 250L + i * 180L) }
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
