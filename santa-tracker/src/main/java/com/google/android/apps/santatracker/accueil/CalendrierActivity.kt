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
        (1..24).chunked(3).forEach { rangee ->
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
        }
    }

    private fun icone(type: String) = when (type) {
        "histoire" -> "📖"; "blague" -> "😄"; "recette" -> "🍪"; "video" -> "🎬"; else -> "✨"
    }
}
