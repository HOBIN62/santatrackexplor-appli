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
        val c0 = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("Europe/Paris"))
                .apply { timeInMillis = AdminClock.now() }
        val mois = c0.get(java.util.Calendar.MONTH)
        val aujourdhui = when (mois) {
            java.util.Calendar.DECEMBER -> c0.get(java.util.Calendar.DAY_OF_MONTH)
            java.util.Calendar.NOVEMBER -> 0
            else -> 25
        }
        val c = PageNuit.construire(this, "Calendrier de l'avent",
                when {
                    aujourdhui == 0 -> "La première case s'ouvre le 1er décembre"
                    aujourdhui <= 24 -> "Ouvre la case du jour !"
                    else -> "Toutes les cases sont ouvertes"
                })
        val lobster = ResourcesCompat.getFont(this, R.font.lobster)
        (1..24).chunked(3).forEach { rangee ->
            val r = PageNuit.rangee(this, c)
            rangee.forEach { j ->
                val jeu = Catalogue.selection.firstOrNull { Catalogue.jour(it) == j }
                val ouverte = j <= aujourdhui
                val case = FrameLayout(this).apply {
                    background = GradientDrawable().apply {
                        cornerRadius = PageNuit.dp(this@CalendrierActivity, 20).toFloat()
                        setColor(if (ouverte) couleurs[j % couleurs.size] else 0x22FFFFFF)
                        if (j == aujourdhui) setStroke(PageNuit.dp(this@CalendrierActivity, 3), 0xFFFFD86B.toInt())
                    }
                    clipToOutline = true
                    elevation = if (ouverte) PageNuit.dp(this@CalendrierActivity, 6).toFloat() else 0f
                }
                if (ouverte && jeu != null) {
                    val a = LottieAnimationView(this)
                    a.setAnimation(Catalogue.cheminCarte(jeu))
                    a.repeatMode = LottieDrawable.REVERSE
                    a.repeatCount = if (j == aujourdhui) LottieDrawable.INFINITE else 0
                    a.playAnimation()
                    if (jeu is Catalogue.Web && jeu.scene == "elfexpress") a.visibility = android.view.View.GONE
                    case.addView(a, FrameLayout.LayoutParams(-1, -1))
                } else if (ouverte) {
                    case.addView(TextView(this).apply {
                        text = "✨"; textSize = 30f; gravity = Gravity.CENTER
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
                case.contentDescription = "Case du $j décembre"
                case.setOnClickListener {
                    when {
                        !ouverte -> Toast.makeText(this, "Patience ! Cette case s'ouvre le $j décembre.", Toast.LENGTH_SHORT).show()
                        jeu != null -> FicheJeu.ouvrir(this, jeu)
                        else -> Toast.makeText(this, "Surprise ! Les histoires, blagues et recettes arrivent dans la prochaine mise à jour.", Toast.LENGTH_LONG).show()
                    }
                }
                FicheJeu.appui(case)
                r.addView(case, LinearLayout.LayoutParams(0, PageNuit.dp(this, 112), 1f).apply {
                    if (r.childCount > 0) marginStart = PageNuit.dp(this@CalendrierActivity, 12)
                })
            }
        }
    }
}
