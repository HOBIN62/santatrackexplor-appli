package com.google.android.apps.santatracker.accueil

import android.app.Activity
import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.res.ResourcesCompat
import com.google.android.apps.santatracker.R
import com.google.android.apps.santatracker.direct.Tournee
import com.google.android.apps.santatracker.util.AdminClock

/**
 * Accueil pour la télévision (Android TV / Google TV) : la nuit et la lune en grand, le compte
 * à rebours, et la grande carte qui ouvre le suivi. Les jeux et le reste sont sur le téléphone.
 */
class AccueilTvActivity : Activity() {

    private lateinit var nuit: LuneView
    private lateinit var compte: FlipView
    private lateinit var phrase: TextView
    private val cartes = mutableListOf<Pair<View, () -> Unit>>()
    private var carteSuivi: View? = null
    private var sousSuivi: TextView? = null
    private var cadenas: View? = null
    private val tic = Handler(Looper.getMainLooper())

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AdminClock.init(this)
        Textes.init(this); Distant.init(this)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        val racine = FrameLayout(this).apply { setBackgroundColor(0xFF0B1D47.toInt()) }
        nuit = LuneView(this)
        racine.addView(nuit, FrameLayout.LayoutParams(-1, -1))

        // voile bas pour lire les cartes
        racine.addView(View(this).apply {
            background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                    intArrayOf(0x000B1D47, 0xCC0B1D47.toInt(), 0xF00B1D47.toInt()))
        }, FrameLayout.LayoutParams(-1, dp(330), Gravity.BOTTOM))

        // titre en haut à gauche
        racine.addView(TextView(this).apply {
            text = "SantaTrackExplor"; typeface = ResourcesCompat.getFont(this@AccueilTvActivity, R.font.lobster)
            textSize = 34f; setTextColor(Color.WHITE); setShadowLayer(18f, 0f, 2f, 0x99000000.toInt())
        }, FrameLayout.LayoutParams(-2, -2, Gravity.TOP or Gravity.START).apply { leftMargin = dp(48); topMargin = dp(32) })

        // compte à rebours sous la lune
        val bloc = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.START }
        phrase = TextView(this).apply {
            textSize = 26f; setTextColor(0xFFFFE9A8.toInt()); gravity = Gravity.START
            setShadowLayer(12f, 0f, 2f, 0xAA000000.toInt())
        }
        bloc.addView(phrase)
        compte = FlipView(this, null, 1.6f)
        compte.etiquettes = listOf(Textes.t("JOURS"), Textes.t("HEURES"), Textes.t("MIN"), Textes.t("SEC"))
        bloc.addView(compte, LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(10) })
        racine.addView(bloc, FrameLayout.LayoutParams(-2, -2, Gravity.START or Gravity.TOP).apply { leftMargin = dp(48); topMargin = dp(110) })

        // la rangée de cartes
        val rangee = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            clipChildren = false; clipToPadding = false
            setPadding(dp(48), dp(16), dp(48), dp(16))
        }
        // sur la télé : le compte à rebours et le suivi, rien d'autre
        carteSuivi = carteImage("noel/st/v2026/img/menu-tracker.png", Textes.t("Suivre le père Noël"), grande = true) { ouvrirSuivi() }
        rangee.addView(carteSuivi)
        carteSuivi?.setOnKeyListener { _, code, e -> toucheOk(code, e) }
        racine.addView(rangee, FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM or Gravity.START).apply { bottomMargin = dp(28) })

        setContentView(racine)
        rangee.getChildAt(0).requestFocus()
        traiterIntent(intent)
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        traiterIntent(intent)
    }

    /** Une notification du 24 demande d'ouvrir le suivi. */
    private fun traiterIntent(i: android.content.Intent?) {
        if (i?.getBooleanExtra(AccueilActivity.EXTRA_TRACKER, false) != true) return
        i.removeExtra(AccueilActivity.EXTRA_TRACKER)
        nuit.post { ouvrirSuivi() }
    }

    private var adminOuvert = false
    private val ouvrirAdmin = Runnable {
        adminOuvert = true
        com.google.android.apps.santatracker.admin.AdminActivity.open(this)
    }

    /**
     * OK maintenu trois secondes sur la carte du suivi : espace admin (code PIN), pour les
     * télécommandes sans touche Menu. Un appui normal ouvre le suivi comme avant.
     */
    private fun toucheOk(code: Int, e: android.view.KeyEvent): Boolean {
        if (code != android.view.KeyEvent.KEYCODE_DPAD_CENTER && code != android.view.KeyEvent.KEYCODE_ENTER &&
                code != android.view.KeyEvent.KEYCODE_NUMPAD_ENTER && code != android.view.KeyEvent.KEYCODE_BUTTON_A) return false
        if (e.action == android.view.KeyEvent.ACTION_DOWN) {
            if (e.repeatCount == 0) {
                adminOuvert = false
                tic.removeCallbacks(ouvrirAdmin)
                tic.postDelayed(ouvrirAdmin, 3000)
            }
            return false
        }
        tic.removeCallbacks(ouvrirAdmin)
        // après un appui long, relâcher OK ne doit pas ouvrir le suivi
        return adminOuvert
    }

    /** Touche Menu de la télécommande : espace admin (code PIN). */
    override fun onKeyDown(keyCode: Int, event: android.view.KeyEvent): Boolean {
        if (keyCode == android.view.KeyEvent.KEYCODE_MENU) {
            com.google.android.apps.santatracker.admin.AdminActivity.open(this); return true
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onResume() {
        super.onResume()
        nuit.actif = true
        com.google.android.apps.santatracker.direct.MiseAJour.verifierAuDemarrage(this)
        tic.post(object : Runnable {
            override fun run() { majEtat(); tic.postDelayed(this, 1000) }
        })
    }

    override fun onPause() {
        super.onPause()
        nuit.actif = false
        tic.removeCallbacksAndMessages(null)
    }

    private fun majEtat() {
        val maintenant = AdminClock.now()
        when (val etat = Tournee.etat(this, maintenant)) {
            is Tournee.Etat.Avant -> {
                nuit.moment = LuneView.Moment.AVANT
                nuit.phase = LuneView.phasePour(maintenant)
                val s = ((etat.depart - maintenant) / 1000).coerceAtLeast(0)
                phrase.text = Textes.t("Le père Noël décolle dans")
                compte.visibility = View.VISIBLE
                compte.afficher(s / 86400, (s % 86400) / 3600, (s % 3600) / 60, s % 60)
                verrouiller(true, Textes.t("Le 24 décembre"))
            }
            is Tournee.Etat.EnCours -> {
                nuit.moment = LuneView.Moment.NUIT_DE_NOEL
                phrase.text = Textes.t("Le père Noël est en route !")
                compte.visibility = View.GONE
                verrouiller(false, Textes.t("C'est maintenant !"))
            }
            Tournee.Etat.Apres -> {
                nuit.moment = LuneView.Moment.APRES
                phrase.text = Textes.t("Joyeux Noël !")
                compte.visibility = View.GONE
                verrouiller(true, Textes.t("À l'année prochaine"))
            }
        }
        nuit.invalidate()
    }

    private fun verrouiller(ferme: Boolean, sous: String) {
        sousSuivi?.text = sous
        cadenas?.visibility = if (ferme) View.VISIBLE else View.GONE
        (carteSuivi?.tag as? ImageView)?.colorFilter = if (ferme) ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(0.25f) }) else null
    }

    private fun ouvrirSuivi() {
        if (Tournee.etat(this) !is Tournee.Etat.EnCours) {
            Toast.makeText(this, Textes.t("Le suivi commence le 24 décembre au départ du père Noël."), Toast.LENGTH_LONG).show()
            return
        }
        try {
            startActivity(Intent().setClassName(this, "com.google.android.apps.santatracker.tracker.ui.TrackerActivity"))
        } catch (e: Exception) { }
    }

    /* ---------- cartes ---------- */

    private fun cadreCarte(titre: String, grande: Boolean, action: () -> Unit): Pair<FrameLayout, FrameLayout> {
        val l = if (grande) dp(300) else dp(200)
        val h = dp(170)
        val carte = FrameLayout(this).apply {
            isFocusable = true; isClickable = true
            background = GradientDrawable().apply { cornerRadius = dp(20).toFloat(); setColor(0xFF1B3570.toInt()) }
            clipToOutline = true
            elevation = dp(4).toFloat()
            contentDescription = titre
            setOnClickListener { action() }
        }
        val interieur = FrameLayout(this)
        carte.addView(interieur, FrameLayout.LayoutParams(-1, -1))
        // voile + titre en bas
        carte.addView(View(this).apply {
            background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(0x000B1D47, 0xE60B1D47.toInt()))
        }, FrameLayout.LayoutParams(-1, dp(110), Gravity.BOTTOM))
        carte.addView(TextView(this).apply {
            text = titre; typeface = ResourcesCompat.getFont(this@AccueilTvActivity, R.font.lobster)
            textSize = if (grande) 26f else 20f; setTextColor(Color.WHITE); setShadowLayer(8f, 0f, 2f, 0x88000000.toInt())
        }, FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM or Gravity.START).apply { leftMargin = dp(18); bottomMargin = dp(if (grande) 40 else 14) })
        // cadre doré quand la télécommande est dessus
        val contour = View(this).apply {
            background = GradientDrawable().apply { cornerRadius = dp(20).toFloat(); setStroke(dp(4), 0xFFF5C23A.toInt()); setColor(0) }
            alpha = 0f
        }
        carte.addView(contour, FrameLayout.LayoutParams(-1, -1))
        carte.setOnFocusChangeListener { v, f ->
            val s = if (f) 1.1f else 1f
            v.animate().scaleX(s).scaleY(s).translationZ(if (f) dp(12).toFloat() else 0f)
                    .setDuration(180).setInterpolator(DecelerateInterpolator()).start()
            contour.animate().alpha(if (f) 1f else 0f).setDuration(180).start()
        }
        carte.layoutParams = LinearLayout.LayoutParams(l, h).apply { rightMargin = dp(22) }
        cartes += carte to action
        return carte to interieur
    }

    private fun carteImage(image: String, titre: String, grande: Boolean = false, repli: String? = null, action: () -> Unit): View {
        val (carte, interieur) = cadreCarte(titre, grande, action)
        val img = ImageView(this).apply { scaleType = ImageView.ScaleType.CENTER_CROP }
        for (chemin in listOfNotNull(image, repli)) {
            try { assets.open(chemin).use { img.setImageBitmap(BitmapFactory.decodeStream(it)) }; break } catch (e: Exception) { }
        }
        interieur.addView(img, FrameLayout.LayoutParams(-1, -1))
        if (grande) {
            carte.tag = img
            sousSuivi = TextView(this).apply { textSize = 15f; setTextColor(0xFFFFE08A.toInt()) }
            carte.addView(sousSuivi, FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM or Gravity.START).apply { leftMargin = dp(20); bottomMargin = dp(16) })
            cadenas = TextView(this).apply {
                text = "🔒"; textSize = 18f; gravity = Gravity.CENTER
                background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(0xFF0B1D47.toInt()); setStroke(dp(3), 0xFFF5B731.toInt()) }
            }
            carte.addView(cadenas, FrameLayout.LayoutParams(dp(46), dp(46), Gravity.TOP or Gravity.END).apply { topMargin = dp(12); rightMargin = dp(12) })
        }
        return carte
    }
}
