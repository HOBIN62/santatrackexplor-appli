package com.google.android.apps.santatracker.accueil

import android.app.Activity
import android.app.Dialog
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.content.res.ResourcesCompat
import com.google.android.apps.santatracker.R
import com.google.android.apps.santatracker.direct.Tournee
import com.google.android.apps.santatracker.util.AdminClock

/**
 * Le menu de SantaTrackExplor : un tiroir de nuit qui glisse depuis la gauche.
 * En haut, deux grandes cartes : « Le village » (aujourd'hui) et « Suivre le père Noël »,
 * fermée par un cadenas doré jusqu'au décollage du 24 décembre. Dessous, les coins de l'appli.
 */
object MenuTiroir {

    class Lien(val icone: String, val titre: String, val action: () -> Unit)

    fun ouvrir(a: Activity, version: String, suivre: () -> Unit, coins: List<Lien>, reglages: List<Lien>) {
        fun dp(v: Int) = (v * a.resources.displayMetrics.density).toInt()
        val lobster = ResourcesCompat.getFont(a, R.font.lobster)
        val dlg = Dialog(a)
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE)

        val tiroir = LinearLayout(a).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                    intArrayOf(0xFF0E2257.toInt(), 0xFF081638.toInt())).apply {
                val r = dp(30).toFloat(); cornerRadii = floatArrayOf(0f, 0f, r, r, r, r, 0f, 0f)
            }
            setPadding(dp(18), dp(44), dp(18), dp(22))
        }

        // en-tête
        val haut = LinearLayout(a).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        haut.addView(TextView(a).apply { text = "SantaTrackExplor"; typeface = lobster; textSize = 24f; setTextColor(0xFFF3EAD0.toInt()) },
                LinearLayout.LayoutParams(0, -2, 1f))
        haut.addView(TextView(a).apply {
            text = "✕"; textSize = 17f; setTextColor(Color.WHITE); gravity = Gravity.CENTER
            setBackgroundResource(R.drawable.ste_rond_verre); contentDescription = Textes.t("Fermer")
            setOnClickListener { dlg.dismiss() }
        }, LinearLayout.LayoutParams(dp(40), dp(40)))
        tiroir.addView(haut, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(16) })

        val maintenant = AdminClock.now()
        val cal = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("Europe/Paris")).apply { timeInMillis = maintenant }
        val etat = Tournee.etat(a, maintenant)

        // carte 1 : le village
        tiroir.addView(grandeCarte(a, "noel/st/v2026/img/menu-village.png",
                // la date du jour n'a de sens qu'en décembre
                if (cal.get(java.util.Calendar.MONTH) == java.util.Calendar.DECEMBER)
                    Textes.t("{j} décembre", "j" to cal.get(java.util.Calendar.DAY_OF_MONTH)).uppercase() else "",
                Textes.t("Le village"), ferme = false, brille = false, sous = null) { dlg.dismiss() },
                LinearLayout.LayoutParams(-1, dp(118)).apply { bottomMargin = dp(12) })

        // carte 2 : suivre le père Noël, fermée jusqu'au décollage
        val ouverte = etat is Tournee.Etat.EnCours
        val sous = when (etat) {
            is Tournee.Etat.Avant -> {
                val s = ((etat.depart - maintenant) / 1000).coerceAtLeast(0)
                if (s < 86400) Textes.t("Le père Noël décolle dans {h} h {m} min", "h" to s / 3600, "m" to (s % 3600) / 60)
                else Textes.t("Dans {j} j {h} h", "j" to s / 86400, "h" to (s % 86400) / 3600)
            }
            is Tournee.Etat.EnCours -> Textes.t("C'est maintenant !")
            else -> Textes.t("À l'année prochaine")
        }
        tiroir.addView(grandeCarte(a, "noel/st/v2026/img/menu-tracker.png", Textes.t("24 décembre").uppercase(),
                Textes.t("Suivre le père Noël"), ferme = !ouverte, brille = ouverte, sous = sous) {
            if (ouverte && Tournee.etat(a) is Tournee.Etat.EnCours) { dlg.dismiss(); suivre() }
            else android.widget.Toast.makeText(a, Textes.t("Le suivi commence le 24 décembre au départ du père Noël."), android.widget.Toast.LENGTH_LONG).show()
        }, LinearLayout.LayoutParams(-1, dp(118)).apply { bottomMargin = dp(18) })

        // les coins de l'appli, deux par ligne
        val couleurs = intArrayOf(0xFFE53950.toInt(), 0xFF2E9E5A.toInt(), 0xFF8C3DD6.toInt(), 0xFF2F7BFF.toInt())
        coins.chunked(2).forEachIndexed { r, paire ->
            val ligne = LinearLayout(a).apply { orientation = LinearLayout.HORIZONTAL }
            paire.forEachIndexed { k, l ->
                val tuile = LinearLayout(a).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(10), dp(10), dp(10), dp(10))
                    background = GradientDrawable().apply { cornerRadius = dp(18).toFloat(); setColor(0x1AFFFFFF) }
                    setOnClickListener { dlg.dismiss(); l.action() }
                }
                tuile.addView(TextView(a).apply {
                    text = l.icone; textSize = 17f; gravity = Gravity.CENTER
                    background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(couleurs[(r * 2 + k) % 4]) }
                }, LinearLayout.LayoutParams(dp(36), dp(36)))
                tuile.addView(TextView(a).apply {
                    text = l.titre; typeface = lobster; textSize = 17f; setTextColor(Color.WHITE); setPadding(dp(10), 0, 0, 0); maxLines = 1
                })
                FicheJeu.appui(tuile)
                ligne.addView(tuile, LinearLayout.LayoutParams(0, -2, 1f).apply { if (k > 0) marginStart = dp(10) })
            }
            if (paire.size == 1) ligne.addView(View(a), LinearLayout.LayoutParams(0, 1, 1f).apply { marginStart = dp(10) })
            tiroir.addView(ligne, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) })
        }

        // réglages, en liste discrète
        tiroir.addView(View(a).apply { setBackgroundColor(0x22FFFFFF) }, LinearLayout.LayoutParams(-1, dp(1)).apply { topMargin = dp(8); bottomMargin = dp(6) })
        for (l in reglages) {
            tiroir.addView(TextView(a).apply {
                text = l.icone + "   " + l.titre; textSize = 15f; setTextColor(0xD9FFFFFF.toInt())
                setPadding(dp(4), dp(11), dp(4), dp(11))
                setOnClickListener { dlg.dismiss(); l.action() }
            })
        }
        tiroir.addView(TextView(a).apply {
            text = Textes.t("Version {v}", "v" to version); textSize = 12f; setTextColor(0x80FFFFFF.toInt()); setPadding(dp(4), dp(10), 0, 0)
        })

        val defil = ScrollView(a).apply { isVerticalScrollBarEnabled = false }
        defil.addView(tiroir, ViewGroup.LayoutParams(-1, -2))
        dlg.setContentView(defil)
        dlg.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            val w = (a.resources.displayMetrics.widthPixels * 0.86f).toInt()
            setLayout(w, ViewGroup.LayoutParams.MATCH_PARENT)
            setGravity(Gravity.START or Gravity.TOP)
            addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND); setDimAmount(0.55f)
            attributes = attributes.apply { windowAnimations = android.R.style.Animation_Translucent }
        }
        dlg.show()
        // glisse depuis la gauche
        defil.translationX = -a.resources.displayMetrics.widthPixels.toFloat()
        defil.animate().translationX(0f).setDuration(320).setInterpolator(android.view.animation.DecelerateInterpolator(2f)).start()
    }

    private fun grandeCarte(a: Activity, image: String, date: String, titre: String, ferme: Boolean, brille: Boolean,
                            sous: String?, action: () -> Unit): View {
        fun dp(v: Int) = (v * a.resources.displayMetrics.density).toInt()
        val carte = com.google.android.material.card.MaterialCardView(a).apply {
            radius = dp(22).toFloat(); cardElevation = dp(6).toFloat(); setCardBackgroundColor(0xFF1B3570.toInt())
            strokeWidth = if (brille) dp(3) else 0; strokeColor = 0xFFF5C23A.toInt()
        }
        val cadre = FrameLayout(a)
        val img = ImageView(a).apply { scaleType = ImageView.ScaleType.CENTER_CROP }
        try { a.assets.open(image).use { img.setImageBitmap(BitmapFactory.decodeStream(it)) } } catch (e: Exception) { }
        if (ferme) img.colorFilter = ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(0.25f) })
        cadre.addView(img, FrameLayout.LayoutParams(-1, -1))
        // voile de nuit pour lire le texte
        cadre.addView(View(a).apply {
            background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                    intArrayOf(if (ferme) 0xE60B1D47.toInt() else 0xCC0B1D47.toInt(), if (ferme) 0x990B1D47.toInt() else 0x000B1D47))
        }, FrameLayout.LayoutParams(-1, -1))
        val txt = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_VERTICAL; setPadding(dp(18), 0, dp(80), 0) }
        if (date.isNotEmpty()) txt.addView(TextView(a).apply { text = date; textSize = 11f; setTextColor(0xFFFFE08A.toInt()); letterSpacing = 0.12f; setTypeface(typeface, android.graphics.Typeface.BOLD) })
        txt.addView(TextView(a).apply {
            text = titre; typeface = ResourcesCompat.getFont(a, R.font.lobster); textSize = 25f; setTextColor(Color.WHITE)
            setShadowLayer(8f, 0f, 2f, 0x66000000)
        })
        if (sous != null) txt.addView(TextView(a).apply { text = sous; textSize = 13f; setTextColor(0xCCFFFFFF.toInt()) })
        cadre.addView(txt, FrameLayout.LayoutParams(-1, -1))
        if (ferme) {
            cadre.addView(TextView(a).apply {
                text = "🔒"; textSize = 20f; gravity = Gravity.CENTER
                background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(0xFF0B1D47.toInt()); setStroke(dp(3), 0xFFF5B731.toInt()) }
                elevation = dp(4).toFloat()
            }, FrameLayout.LayoutParams(dp(48), dp(48), Gravity.END or Gravity.CENTER_VERTICAL).apply { rightMargin = dp(16) })
        } else if (brille) {
            cadre.addView(TextView(a).apply {
                text = "▶"; textSize = 18f; setTextColor(Color.WHITE); gravity = Gravity.CENTER; setPadding(dp(3), 0, 0, 0)
                background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(0xFFE53935.toInt()) }
            }, FrameLayout.LayoutParams(dp(48), dp(48), Gravity.END or Gravity.CENTER_VERTICAL).apply { rightMargin = dp(16) })
        }
        carte.addView(cadre)
        carte.contentDescription = titre
        carte.setOnClickListener { action() }
        FicheJeu.appui(carte)
        return carte
    }
}
