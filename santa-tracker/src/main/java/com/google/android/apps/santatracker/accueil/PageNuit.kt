package com.google.android.apps.santatracker.accueil

import android.app.Activity
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.content.res.ResourcesCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import com.google.android.apps.santatracker.R

/** Squelette commun des pages « Jeux » et « Calendrier » : ciel de nuit, titre Lobster, retour. */
object PageNuit {

    fun dp(a: Activity, v: Int) = (v * a.resources.displayMetrics.density).toInt()

    private const val REPERE = "page_nuit"

    /**
     * Construit la page et renvoie le conteneur où ajouter le contenu.
     * Une page reconstruite (retour d'un jeu, cadeau coché…) reste où l'enfant l'avait laissée, sauf si [garder] est faux.
     */
    fun construire(a: Activity, titre: String, sousTitre: String, garder: Boolean = true): LinearLayout {
        val position = if (garder) a.window.decorView.findViewWithTag<ScrollView>(REPERE)?.scrollY ?: 0 else 0
        val tele = Tele.estTele(a)
        // sur la télé (espace admin), la page reste centrée
        val marge = if (!tele) dp(a, 16) else maxOf(dp(a, 48), (a.resources.displayMetrics.widthPixels - dp(a, 640)) / 2)
        Textes.init(a); Distant.init(a)
        WindowCompat.setDecorFitsSystemWindows(a.window, false)
        val racine = FrameLayout(a).apply {
            background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                    intArrayOf(0xFF061433.toInt(), 0xFF0E2A63.toInt(), 0xFF2A4C8F.toInt()))
        }
        val neige = NeigeView(a)
        racine.addView(neige, FrameLayout.LayoutParams(-1, -1))
        val defil = ScrollView(a).apply { isFillViewport = true; clipToPadding = false; tag = REPERE }
        val contenu = LinearLayout(a).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(marge, dp(a, 70), marge, dp(a, 28))
        }
        val lobster = ResourcesCompat.getFont(a, R.font.lobster)
        contenu.addView(TextView(a).apply {
            text = titre; textSize = 34f; setTextColor(Color.WHITE); typeface = lobster
            gravity = Gravity.CENTER; setShadowLayer(18f, 0f, 0f, 0x99FFD86B.toInt())
        })
        contenu.addView(TextView(a).apply {
            text = sousTitre; textSize = 15f; setTextColor(0xCCFFFFFF.toInt())
            gravity = Gravity.CENTER; setPadding(0, dp(a, 4), 0, dp(a, 18))
        })
        defil.addView(contenu, ViewGroup.LayoutParams(-1, -2))
        val lpD = FrameLayout.LayoutParams(-1, -1)
        racine.addView(defil, lpD)

        val retour = TextView(a).apply {
            text = "‹"; textSize = 30f; setTextColor(Color.WHITE); gravity = Gravity.CENTER
            setBackgroundResource(R.drawable.ste_rond_verre); includeFontPadding = false
            setPadding(0, 0, 0, dp(a, 4)); contentDescription = Textes.t("Retour")
            setOnClickListener { a.finish() }
        }
        FicheJeu.appui(retour)
        val lpR = FrameLayout.LayoutParams(dp(a, 46), dp(a, 46)).apply {
            leftMargin = dp(a, 14); topMargin = dp(a, 14)
        }
        racine.addView(retour, lpR)
        a.setContentView(racine)
        if (tele) {
            Tele.telecommande(racine)
            racine.post {
                Tele.preparer(racine)
                val f = racine.findFocus()
                if (f == null || f === retour || f === defil) contenu.requestFocus(View.FOCUS_DOWN)
            }
        }

        ViewCompat.setOnApplyWindowInsetsListener(racine) { _, insets ->
            val b = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            lpR.topMargin = dp(a, 14) + b.top; retour.layoutParams = lpR
            contenu.setPadding(marge, dp(a, 70) + b.top, marge, dp(a, 28) + b.bottom)
            // le clavier pousse la page au lieu de cacher ce qu'on écrit
            val clavier = insets.getInsets(WindowInsetsCompat.Type.ime()).bottom
            if (lpD.bottomMargin != clavier) { lpD.bottomMargin = clavier; defil.layoutParams = lpD }
            insets
        }
        ViewCompat.requestApplyInsets(racine)
        if (position > 0) defil.post { defil.scrollTo(0, position) }
        return contenu
    }

    /** Une rangée de [n] colonnes égales. */
    fun rangee(a: Activity, parent: LinearLayout): LinearLayout {
        val l = LinearLayout(a).apply { orientation = LinearLayout.HORIZONTAL }
        parent.addView(l, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(a, 12) })
        return l
    }

    fun section(a: Activity, parent: LinearLayout, texte: String) {
        parent.addView(TextView(a).apply {
            text = texte; textSize = 24f; setTextColor(Color.WHITE)
            typeface = ResourcesCompat.getFont(a, R.font.lobster)
            setPadding(dp(a, 4), dp(a, 10), 0, dp(a, 10))
        })
    }

    fun vide(a: Activity, r: LinearLayout) {
        r.addView(View(a), LinearLayout.LayoutParams(0, 1, 1f).apply { marginStart = dp(a, 12) })
    }
}
