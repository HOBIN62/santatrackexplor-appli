package com.google.android.apps.santatracker.accueil

import android.Manifest
import android.animation.ObjectAnimator
import android.animation.PropertyValuesHolder
import android.animation.ValueAnimator
import android.app.Activity
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import com.airbnb.lottie.LottieAnimationView
import com.google.android.apps.santatracker.R
import com.google.android.apps.santatracker.util.AdminClock

/**
 * SantaTrackExplor : le calendrier de l'avent. Vingt-quatre portes fermées qui ne montrent que leur numéro ;
 * une porte se déverrouille chaque jour de décembre et c'est l'enfant qui l'ouvre.
 */
open class CalendrierActivity : AppCompatActivity() {

    private val couleurs = intArrayOf(0xFFC9303F.toInt(), 0xFF2E7D4F.toInt(), 0xFF2A62C9.toInt(),
            0xFFD9722B.toInt(), 0xFF7434B0.toInt(), 0xFF128C80.toInt())

    protected open val colonnes = 3
    protected open val tele = false

    private var compteur: TextView? = null
    private var bravo: View? = null
    private var defil: ScrollView? = null
    private var hauteur = 0
    private var ouvertureEnCours = false
    private val animations = ArrayList<ObjectAnimator>()

    private fun dp(v: Int) = PageNuit.dp(this, v)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AdminClock.init(this)
    }

    override fun onResume() {
        super.onResume()
        afficher()
    }

    override fun onPause() {
        hauteur = defil?.scrollY ?: 0
        arreterAnimations()
        super.onPause()
    }

    private fun arreterAnimations() { animations.forEach { it.cancel() }; animations.clear() }

    private fun afficher() {
        Textes.init(this); Distant.init(this)
        arreterAnimations()
        ouvertureEnCours = false
        val maintenant = AdminClock.now()
        val jour = Avent.jour(maintenant)
        val vues = Avent.ouvertes(this, maintenant)
        val duJour = Avent.porteDuJour(this, maintenant)
        val c = PageNuit.construire(this, Textes.t("Calendrier de l'avent"),
                when {
                    duJour != null -> Textes.t("Ouvre la case du jour !")
                    jour == 0 -> Textes.t("La première case s'ouvre le 1er décembre")
                    jour < 24 -> Textes.t("Reviens demain pour la prochaine surprise !")
                    vues.size < 24 -> Textes.t("Il reste des portes à ouvrir !")
                    else -> Textes.t("Toutes les cases sont ouvertes")
                })
        c.clipChildren = false
        defil = c.parent as? ScrollView
        compteur = TextView(this).apply {
            textSize = 15f; gravity = Gravity.CENTER; setTextColor(0xFFFFE9A8.toInt())
            setTypeface(typeface, android.graphics.Typeface.BOLD); setPadding(0, 0, 0, dp(12))
        }
        c.addView(compteur)
        bravo = TextView(this).apply {
            text = Textes.t("🏆 Bravo ! Tu as ouvert toutes tes portes !")
            typeface = ResourcesCompat.getFont(this@CalendrierActivity, R.font.lobster); textSize = 21f
            gravity = Gravity.CENTER; setTextColor(0xFF5A3A00.toInt()); setPadding(dp(16), dp(14), dp(16), dp(16))
            background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(0xFFFFE9A8.toInt(), 0xFFF5C23A.toInt())).apply { cornerRadius = dp(22).toFloat() }
        }
        c.addView(bravo, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(16) })
        majCompteur()

        var aViser: View? = null
        (1..23).chunked(colonnes).forEach { rangee ->
            val r = PageNuit.rangee(this, c).apply { clipChildren = false }
            if (tele) (r.layoutParams as LinearLayout.LayoutParams).apply { marginStart = dp(32); marginEnd = dp(32) }
            rangee.forEach { j ->
                val case = case(j, maintenant, j.toString() in vues, j == duJour)
                r.addView(case, LinearLayout.LayoutParams(0, dp(if (tele) 104 else 112), 1f).apply {
                    if (r.childCount > 0) marginStart = dp(12)
                })
                if (j == duJour || (aViser == null && Distant.caseOuverte(j, maintenant) && j.toString() !in vues)) aViser = case
            }
            repeat(colonnes - rangee.size) { PageNuit.vide(this, r) }
        }
        grandeCase24(c, maintenant)
        if (Distant.caseOuverte(24, maintenant)) {
            c.addView(PN.bouton(this, "🎁 " + Textes.t("Ouvrir la surprise du 24")) { ouvrirSurprise24() },
                    LinearLayout.LayoutParams(-2, -2).apply { gravity = Gravity.CENTER_HORIZONTAL; topMargin = dp(10); bottomMargin = dp(14) })
        }
        if (tele) (aViser ?: c.getChildAt(4)).let { v -> v.post { v.requestFocus() } } else rappel(c)
        val y = hauteur
        if (y > 0) defil?.post { defil?.scrollTo(0, y) }
    }

    private fun majCompteur() {
        val n = Avent.ouvertes(this).size.coerceAtMost(24)
        compteur?.text = Textes.t("Portes ouvertes : {n} sur 24", "n" to n)
        bravo?.visibility = if (n == 24) View.VISIBLE else View.GONE
    }

    /** Une case : la surprise n'est dessinée qu'une fois la porte ouverte par l'enfant. */
    private fun case(j: Int, maintenant: Long, vue: Boolean, duJour: Boolean): View {
        val libre = Distant.caseOuverte(j, maintenant)
        val case = FrameLayout(this).apply { clipChildren = false; isFocusable = true }
        val interieur = FrameLayout(this).apply {
            background = GradientDrawable().apply { cornerRadius = dp(20).toFloat(); setColor(0xFF081638.toInt()) }
            clipToOutline = true
        }
        case.addView(interieur, FrameLayout.LayoutParams(-1, -1))
        var porte: PorteView? = null
        if (libre && vue) remplir(interieur, j)
        else porte = PorteView(this, j, couleurs[j % couleurs.size], verrouillee = !libre, duJour = duJour).also { case.addView(it, FrameLayout.LayoutParams(-1, -1)) }
        // cadre blanc quand la télécommande est dessus
        val contour = View(this).apply {
            background = GradientDrawable().apply { cornerRadius = dp(20).toFloat(); setStroke(dp(4), Color.WHITE); setColor(0) }
            visibility = View.GONE
        }
        case.addView(contour, FrameLayout.LayoutParams(-1, -1))
        case.setOnFocusChangeListener { v, f ->
            contour.visibility = if (f) View.VISIBLE else View.GONE
            v.translationZ = if (f) dp(8).toFloat() else 0f
        }
        case.contentDescription = Textes.t("Case du {j} décembre", "j" to j)
        case.setOnClickListener {
            val p = porte
            when {
                ouvertureEnCours -> { }
                !Distant.caseOuverte(j, AdminClock.now()) ->
                    Toast.makeText(this, Textes.t("Patience ! Cette case s'ouvre le {j} décembre.", "j" to j), Toast.LENGTH_SHORT).show()
                p == null -> CaseCalendrier.ouvrir(this, j, jeuDe(j))
                else -> { porte = null; ouvrirPorte(case, interieur, p, j) }
            }
        }
        if (duJour) {
            // la porte du jour respire pour appeler l'enfant
            animations += ObjectAnimator.ofPropertyValuesHolder(case,
                    PropertyValuesHolder.ofFloat("scaleX", 1f, 1.06f), PropertyValuesHolder.ofFloat("scaleY", 1f, 1.06f)).apply {
                duration = 900; repeatCount = ValueAnimator.INFINITE; repeatMode = ValueAnimator.REVERSE; start()
            }
        } else FicheJeu.appui(case)
        return case
    }

    private fun jeuDe(j: Int) = Catalogue.selection.firstOrNull { Catalogue.jour(it) == j }

    /** La porte pivote sur ses gonds, la surprise apparaît, puis la case s'ouvre en grand. */
    private fun ouvrirPorte(case: View, interieur: FrameLayout, porte: PorteView, j: Int) {
        ouvertureEnCours = true
        arreterAnimations()
        case.scaleX = 1f; case.scaleY = 1f
        Avent.marquerOuverte(this, j)
        if (j == Avent.jour(AdminClock.now())) RappelAvent.effacer(this)
        remplir(interieur, j)
        majCompteur()
        case.translationZ = dp(10).toFloat()
        porte.pivotX = 0f; porte.pivotY = porte.height / 2f
        porte.cameraDistance = 9000 * resources.displayMetrics.density
        porte.animate().rotationY(-105f).setDuration(750).setInterpolator(AccelerateDecelerateInterpolator()).withEndAction {
            porte.visibility = View.GONE
            case.translationZ = 0f
            ouvertureEnCours = false
            if (!isFinishing && !isDestroyed) CaseCalendrier.ouvrir(this, j, jeuDe(j))
        }.start()
    }

    /** Ce qu'il y a derrière la porte : le jeu du jour, ou un dessin du village. */
    private fun remplir(interieur: FrameLayout, j: Int) {
        interieur.removeAllViews()
        (interieur.background as GradientDrawable).setColor(couleurs[j % couleurs.size])
        val s = Textes.caseCalendrier(j)
        val type = s.optString("type")
        val jeu = jeuDe(j)
        val img = ImageView(this).apply { scaleType = ImageView.ScaleType.CENTER_CROP }
        var dessin = true
        if (jeu != null) {
            val a = LottieAnimationView(this)
            interieur.addView(a, FrameLayout.LayoutParams(-1, -1))
            interieur.addView(img, FrameLayout.LayoutParams(-1, -1))
            FicheJeu.afficher(this, jeu, a, img, boucle = false)
        } else {
            interieur.addView(img, FrameLayout.LayoutParams(-1, -1))
            dessin = scene(img, if (type == "video") s.optString("video") else "") || scene(img, DESSINS[j] ?: "")
        }
        interieur.addView(TextView(this).apply {
            text = j.toString(); typeface = ResourcesCompat.getFont(this@CalendrierActivity, R.font.lobster); setTextColor(Color.WHITE)
            textSize = 22f; setShadowLayer(8f, 0f, 2f, 0xAA000000.toInt()); setPadding(dp(10), dp(4), dp(10), 0)
        }, FrameLayout.LayoutParams(-2, -2, Gravity.TOP or Gravity.START))
        if (type.isNotEmpty()) interieur.addView(TextView(this).apply {
            text = icone(type); textSize = if (dessin) 17f else 34f; setTextColor(Color.WHITE)
        }, FrameLayout.LayoutParams(-2, -2, if (dessin) Gravity.BOTTOM or Gravity.END else Gravity.CENTER).apply {
            if (dessin) { rightMargin = dp(6); bottomMargin = dp(4) }
        })
    }

    private fun scene(img: ImageView, nom: String): Boolean {
        if (nom.isEmpty()) return false
        val b = try { assets.open("noel/st/v2026/img/scenes/${nom}_1x.png").use { BitmapFactory.decodeStream(it) } } catch (e: Exception) { null } ?: return false
        img.setImageBitmap(b)
        return true
    }

    private fun ouvrirSurprise24() {
        val dernierePorte = "24" !in Avent.ouvertes(this)
        Avent.marquerOuverte(this, 24)
        RappelAvent.effacer(this)
        majCompteur()
        if (dernierePorte && Avent.ouvertes(this).size >= 24) Toast.makeText(this, Textes.t("🏆 Bravo ! Tu as ouvert toutes tes portes !"), Toast.LENGTH_LONG).show()
        CaseCalendrier.ouvrir(this, 24, null)
    }

    /* ---------- Rappel du jour, au choix des parents ---------- */

    private fun rappel(c: LinearLayout) {
        val bloc = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dp(16), dp(12), dp(16), dp(14))
            background = GradientDrawable().apply { cornerRadius = dp(20).toFloat(); setColor(0x22FFFFFF) }
        }
        @Suppress("DEPRECATION")
        bloc.addView(Switch(this).apply {
            text = "🔔 " + Textes.t("Me rappeler la case du jour"); textSize = 16f; setTextColor(Color.WHITE); minHeight = dp(48)
            isChecked = RappelAvent.actif(this@CalendrierActivity)
            setOnCheckedChangeListener { _, oui ->
                RappelAvent.activer(this@CalendrierActivity, oui)
                if (oui && Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(this@CalendrierActivity,
                                Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
                    requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), DEMANDE_NOTIF)
            }
        }, LinearLayout.LayoutParams(-1, -2))
        bloc.addView(TextView(this).apply {
            text = Textes.t("Une notification par jour à 17 h, du 1er au 24 décembre. Réglage réservé aux parents.")
            textSize = 13f; setTextColor(0xCCFFFFFF.toInt())
        })
        c.addView(bloc, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(14) })
    }

    override fun onRequestPermissionsResult(code: Int, permissions: Array<String>, resultats: IntArray) {
        super.onRequestPermissionsResult(code, permissions, resultats)
        if (code != DEMANDE_NOTIF || resultats.firstOrNull() == PackageManager.PERMISSION_GRANTED) return
        RappelAvent.activer(this, false)
        Toast.makeText(this, Textes.t("Autorise les notifications pour recevoir le rappel."), Toast.LENGTH_LONG).show()
        afficher()
    }

    /** Le grand final du calendrier : le père Noël dans son traîneau, sous cadenas jusqu'au décollage. */
    private fun grandeCase24(c: LinearLayout, maintenant: Long) {
        val etat = com.google.android.apps.santatracker.direct.Tournee.etat(this, maintenant)
        val ouvert = etat is com.google.android.apps.santatracker.direct.Tournee.Etat.EnCours
        val bloc = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL; setPadding(0, dp(18), 0, dp(10)) }
        val scene = FrameLayout(this).apply { clipChildren = false; clipToPadding = false }
        // halo doré derrière
        scene.addView(android.view.View(this).apply {
            background = GradientDrawable().apply {
                gradientType = GradientDrawable.RADIAL_GRADIENT; gradientRadius = dp(150).toFloat()
                colors = intArrayOf(if (ouvert) 0x88FFD86B.toInt() else 0x44FFE9A8, 0x00FFD86B)
            }
        }, FrameLayout.LayoutParams(dp(300), dp(300), Gravity.CENTER))
        val image = android.widget.ImageView(this).apply {
            setImageResource(R.drawable.android_game_cards_track_santa_no_arrow); adjustViewBounds = true
            elevation = dp(10).toFloat()
            if (!ouvert) colorFilter = android.graphics.ColorMatrixColorFilter(android.graphics.ColorMatrix().apply { setSaturation(0.55f) })
        }
        val carte = FrameLayout(this).apply { clipChildren = false }
        carte.addView(image, FrameLayout.LayoutParams(-1, -1))
        if (!ouvert) {
            carte.addView(android.widget.ImageView(this).apply { setImageResource(R.drawable.locked); elevation = dp(14).toFloat() },
                    FrameLayout.LayoutParams(dp(78), dp(78), Gravity.BOTTOM or Gravity.END).apply { rightMargin = -dp(14); bottomMargin = -dp(10) })
        }
        carte.addView(TextView(this).apply {
            text = "24"; typeface = ResourcesCompat.getFont(this@CalendrierActivity, R.font.lobster); textSize = 30f; setTextColor(Color.WHITE)
            gravity = Gravity.CENTER; elevation = dp(14).toFloat()
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(0xFFE53935.toInt()); setStroke(dp(3), Color.WHITE) }
        }, FrameLayout.LayoutParams(dp(62), dp(62), Gravity.TOP or Gravity.START).apply { leftMargin = -dp(12); topMargin = -dp(10) })
        scene.addView(carte, FrameLayout.LayoutParams(dp(250), dp(222), Gravity.CENTER))
        bloc.addView(scene, LinearLayout.LayoutParams(-1, dp(300)))
        bloc.addView(TextView(this).apply {
            text = Textes.t("Suivre le père Noël"); typeface = ResourcesCompat.getFont(this@CalendrierActivity, R.font.lobster)
            textSize = 30f; setTextColor(Color.WHITE); gravity = Gravity.CENTER; setShadowLayer(16f, 0f, 0f, 0x99FFD86B.toInt())
        })
        val sous = when (etat) {
            is com.google.android.apps.santatracker.direct.Tournee.Etat.Avant -> {
                val s = ((etat.depart - maintenant) / 1000).coerceAtLeast(0)
                "🔒 " + if (s < 86400) Textes.t("Le père Noël décolle dans {h} h {m} min", "h" to s / 3600, "m" to (s % 3600) / 60)
                else Textes.t("Dans {j} j {h} h", "j" to s / 86400, "h" to (s % 86400) / 3600)
            }
            is com.google.android.apps.santatracker.direct.Tournee.Etat.EnCours -> Textes.t("C'est maintenant !")
            else -> Textes.t("À l'année prochaine")
        }
        bloc.addView(TextView(this).apply { text = sous; textSize = 15f; setTextColor(0xFFFFE9A8.toInt()); gravity = Gravity.CENTER; setPadding(0, dp(4), 0, 0) })
        bloc.setOnClickListener {
            if (ouvert && com.google.android.apps.santatracker.direct.Tournee.etat(this) is com.google.android.apps.santatracker.direct.Tournee.Etat.EnCours) try { startActivity(android.content.Intent().setClassName(this, "com.google.android.apps.santatracker.tracker.ui.TrackerActivity")) } catch (e: Exception) { }
            else CaseCalendrier.ouvrir24(this)
        }
        bloc.contentDescription = Textes.t("Suivre le père Noël")
        FicheJeu.appui(bloc)
        c.addView(bloc, LinearLayout.LayoutParams(-1, -2))
        // il respire doucement ; le 24, il bat plus fort
        image.animate().cancel()
        val anim = android.animation.ObjectAnimator.ofPropertyValuesHolder(image,
                android.animation.PropertyValuesHolder.ofFloat("scaleX", 1f, if (ouvert) 1.07f else 1.03f),
                android.animation.PropertyValuesHolder.ofFloat("scaleY", 1f, if (ouvert) 1.07f else 1.03f))
        anim.duration = if (ouvert) 700 else 1600; anim.repeatCount = android.animation.ValueAnimator.INFINITE
        anim.repeatMode = android.animation.ValueAnimator.REVERSE; anim.start()
        animations += anim
    }

    private fun icone(type: String) = when (type) {
        "histoire" -> "📖"; "blague" -> "😄"; "recette" -> "🍪"; "video" -> "🎬"; else -> "✨"
    }

    companion object {
        private const val DEMANDE_NOTIF = 4244
        /** Les cases sans jeu : un dessin du village derrière la porte. */
        private val DESSINS = mapOf(16 to "storybook", 17 to "playground", 18 to "factory", 19 to "commandcentre",
                20 to "traditionsquiz", 21 to "callfromsanta", 22 to "smatch", 23 to "airport")

        fun ouvrir(a: Activity) = a.startActivity(android.content.Intent(a, CalendrierActivity::class.java))
    }
}

/** Le calendrier sur la télévision : une grille large, parcourue à la télécommande. */
class CalendrierTvActivity : CalendrierActivity() {
    override val colonnes = 8
    override val tele = true
}
