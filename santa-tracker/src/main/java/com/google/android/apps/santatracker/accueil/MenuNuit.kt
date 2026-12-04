package com.google.android.apps.santatracker.accueil

import android.app.Activity
import android.app.Dialog
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.res.ResourcesCompat
import com.google.android.apps.santatracker.R

/** Le menu de l'accueil : un panneau de nuit qui monte du bas de l'écran. */
object MenuNuit {

    class Choix(val icone: String, val couleur: Int, val titre: String, val texte: String, val action: () -> Unit)

    fun ouvrir(a: Activity, version: String, choix: List<Choix>) {
        fun dp(v: Int) = (v * a.resources.displayMetrics.density).toInt()
        val dlg = Dialog(a)
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE)
        val lobster = ResourcesCompat.getFont(a, R.font.lobster)

        val panneau = LinearLayout(a).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(10), dp(20), dp(22))
            background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                    intArrayOf(0xFF1B3577.toInt(), 0xFF0B1A44.toInt())).apply {
                val r = dp(30).toFloat()
                cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f)
            }
        }
        // poignée
        panneau.addView(View(a).apply {
            background = GradientDrawable().apply { cornerRadius = dp(3).toFloat(); setColor(0x40FFFFFF) }
        }, LinearLayout.LayoutParams(dp(40), dp(5)).apply { gravity = Gravity.CENTER_HORIZONTAL; bottomMargin = dp(14) })
        panneau.addView(TextView(a).apply {
            text = "SantaTrackExplor"; typeface = lobster; textSize = 26f; setTextColor(Color.WHITE)
            setShadowLayer(14f, 0f, 0f, 0x88FFD86B.toInt())
        })
        panneau.addView(TextView(a).apply {
            text = Textes.t("Version {v}", "v" to version); textSize = 13f; setTextColor(0x99FFFFFF.toInt())
            setPadding(0, 0, 0, dp(14))
        })

        for (c in choix) {
            val ligne = LinearLayout(a).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(12), dp(11), dp(12), dp(11))
                background = GradientDrawable().apply { cornerRadius = dp(20).toFloat(); setColor(0x14FFFFFF) }
                isClickable = true; isFocusable = true
                setOnClickListener { dlg.dismiss(); c.action() }
            }
            ligne.addView(TextView(a).apply {
                text = c.icone; textSize = 20f; gravity = Gravity.CENTER
                background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(c.couleur) }
            }, LinearLayout.LayoutParams(dp(44), dp(44)))
            val textes = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(14), 0, 0, 0) }
            textes.addView(TextView(a).apply {
                text = c.titre; textSize = 16f; setTextColor(Color.WHITE)
                setTypeface(typeface, android.graphics.Typeface.BOLD)
            })
            textes.addView(TextView(a).apply { text = c.texte; textSize = 13f; setTextColor(0xA6FFFFFF.toInt()) })
            ligne.addView(textes, LinearLayout.LayoutParams(0, -2, 1f))
            ligne.addView(TextView(a).apply { text = "›"; textSize = 24f; setTextColor(0x66FFFFFF) })
            FicheJeu.appui(ligne)
            panneau.addView(ligne, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) })
        }

        dlg.setContentView(panneau)
        dlg.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            setGravity(Gravity.BOTTOM)
            addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            setDimAmount(0.55f)
            setWindowAnimations(android.R.style.Animation_InputMethod)
            navigationBarColor = 0xFF0B1A44.toInt()
        }
        dlg.show()
    }
}
