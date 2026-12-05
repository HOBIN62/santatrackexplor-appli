package com.google.android.apps.santatracker.accueil

import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.res.ResourcesCompat
import com.airbnb.lottie.LottieAnimationView
import com.airbnb.lottie.LottieDrawable
import com.google.android.apps.santatracker.R
import com.google.android.apps.santatracker.util.AdminClock

/** SantaTrackExplor : le calendrier de l'avent, 24 cases ; une case s'ouvre chaque jour de décembre. */
class CalendrierActivity : AppCompatActivity() {

    private val couleurs = intArrayOf(0xFFE53950.toInt(), 0xFF2E9E5A.toInt(), 0xFF2F7BFF.toInt(),
            0xFFFF8A3D.toInt(), 0xFF8C3DD6.toInt(), 0xFF12B8A6.toInt())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AdminClock.init(this)
    }

    override fun onResume() {
        super.onResume()
        Textes.init(this); Distant.init(this)
        val maintenant = AdminClock.now()
        val c0 = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("Europe/Paris")).apply { timeInMillis = maintenant }
        val aujourdhui = when (c0.get(java.util.Calendar.MONTH)) {
            java.util.Calendar.DECEMBER -> c0.get(java.util.Calendar.DAY_OF_MONTH)
            java.util.Calendar.NOVEMBER -> 0
            else -> 25
        }
        val c = PageNuit.construire(this, Textes.t("Calendrier de l'avent"),
                when {
                    aujourdhui == 0 -> Textes.t("La première case s'ouvre le 1er décembre")
                    aujourdhui <= 24 -> Textes.t("Ouvre la case du jour !")
                    else -> Textes.t("Toutes les cases sont ouvertes")
                })
        val lobster = ResourcesCompat.getFont(this, R.font.lobster)
        val vues = getSharedPreferences("santatrackexplor_accueil", MODE_PRIVATE).getStringSet("cases_vues", emptySet())!!
        (1..23).chunked(3).forEach { rangee ->
            val r = PageNuit.rangee(this, c)
            rangee.forEach { j ->
                val jeu = Catalogue.selection.firstOrNull { Catalogue.jour(it) == j }
                val ouverte = Distant.caseOuverte(j, maintenant)
                val type = Textes.caseCalendrier(j).optString("type")
                val nouvelle = ouverte && j.toString() !in vues
                val case = FrameLayout(this).apply {
                    background = GradientDrawable().apply {
                        cornerRadius = PageNuit.dp(this@CalendrierActivity, 20).toFloat()
                        setColor(if (ouverte) couleurs[j % couleurs.size] else 0x22FFFFFF)
                        if (nouvelle) setStroke(PageNuit.dp(this@CalendrierActivity, 3), 0xFFFFD86B.toInt())
                    }
                    clipToOutline = true
                    elevation = if (ouverte) PageNuit.dp(this@CalendrierActivity, 6).toFloat() else 0f
                }
                if (j == 24) {
                    // la case du 24 : la pleine lune et le traîneau
                    val dpx = { v: Int -> PageNuit.dp(this, v) }
                    (case.background as GradientDrawable).setColor(0xFF0B1D47.toInt())
                    case.addView(android.view.View(this).apply {
                        background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(if (ouverte) 0xFFF4ECC4.toInt() else 0x55F4ECC4) }
                    }, FrameLayout.LayoutParams(dpx(70), dpx(70), Gravity.CENTER).apply { topMargin = dpx(6) })
                    case.addView(android.widget.ImageView(this).apply {
                        setImageResource(R.drawable.g_traineau_rennes); scaleX = -1f
                        setColorFilter(0xFF081230.toInt(), android.graphics.PorterDuff.Mode.SRC_IN)
                        alpha = if (ouverte) 1f else .5f
                    }, FrameLayout.LayoutParams(-1, dpx(30), Gravity.CENTER).apply { leftMargin = dpx(6); rightMargin = dpx(6); topMargin = dpx(2) })
                } else if (ouverte && jeu != null) {
                    val a = LottieAnimationView(this)
                    val img = android.widget.ImageView(this).apply { scaleType = android.widget.ImageView.ScaleType.CENTER_CROP }
                    case.addView(a, FrameLayout.LayoutParams(-1, -1))
                    case.addView(img, FrameLayout.LayoutParams(-1, -1))
                    FicheJeu.afficher(this, jeu, a, img, boucle = nouvelle)
                } else if (ouverte) {
                    case.addView(TextView(this).apply {
                        text = icone(type); textSize = 34f; gravity = Gravity.CENTER
                    }, FrameLayout.LayoutParams(-1, -1))
                }
                case.addView(TextView(this).apply {
                    text = j.toString(); typeface = lobster; setTextColor(Color.WHITE)
                    textSize = if (ouverte) 22f else 34f
                    gravity = if (ouverte) Gravity.TOP or Gravity.START else Gravity.CENTER
                    setShadowLayer(8f, 0f, 2f, 0x66000000)
                    setPadding(PageNuit.dp(this@CalendrierActivity, 10), PageNuit.dp(this@CalendrierActivity, 4), 0, 0)
                    alpha = if (ouverte) 1f else .75f
                }, FrameLayout.LayoutParams(-1, -1))
                if (ouverte && jeu != null && type.isNotEmpty() && j != 24) {
                    case.addView(TextView(this).apply { text = icone(type); textSize = 18f },
                            FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM or Gravity.END).apply {
                                rightMargin = PageNuit.dp(this@CalendrierActivity, 6); bottomMargin = PageNuit.dp(this@CalendrierActivity, 4)
                            })
                }
                case.contentDescription = Textes.t("Case du {j} décembre", "j" to j)
                case.setOnClickListener {
                    if (!ouverte) Toast.makeText(this, Textes.t("Patience ! Cette case s'ouvre le {j} décembre.", "j" to j), Toast.LENGTH_SHORT).show()
                    else {
                        val p = getSharedPreferences("santatrackexplor_accueil", MODE_PRIVATE)
                        p.edit().putStringSet("cases_vues", HashSet(p.getStringSet("cases_vues", emptySet())!!).apply { add(j.toString()) }).apply()
                        if (j == 24) CaseCalendrier.ouvrir24(this) else CaseCalendrier.ouvrir(this, j, jeu)
                    }
                }
                FicheJeu.appui(case)
                r.addView(case, LinearLayout.LayoutParams(0, PageNuit.dp(this, 112), 1f).apply {
                    if (r.childCount > 0) marginStart = PageNuit.dp(this@CalendrierActivity, 12)
                })
            }
            repeat(3 - rangee.size) { r.addView(android.view.View(this), LinearLayout.LayoutParams(0, 1, 1f).apply { marginStart = PageNuit.dp(this@CalendrierActivity, 12) }) }
        }
        grandeCase24(c, maintenant)
    }

    /** Le grand final du calendrier : le père Noël dans son traîneau, sous cadenas jusqu'au décollage. */
    private fun grandeCase24(c: LinearLayout, maintenant: Long) {
        val dp = { v: Int -> PageNuit.dp(this, v) }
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
    }

    private fun icone(type: String) = when (type) {
        "histoire" -> "📖"; "blague" -> "😄"; "recette" -> "🍪"; "video" -> "🎬"; else -> "✨"
    }
}
