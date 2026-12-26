package com.google.android.apps.santatracker.accueil

import android.app.Activity
import android.app.Dialog
import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.airbnb.lottie.LottieAnimationView
import com.airbnb.lottie.LottieDrawable

/** La fenêtre d'une case du calendrier : le nouveau jeu du jour (s'il y en a un) et la surprise. */
object CaseCalendrier {

    private val couleurs = intArrayOf(0xFFE53950.toInt(), 0xFF2E9E5A.toInt(), 0xFF2F7BFF.toInt(),
            0xFFFF8A3D.toInt(), 0xFF8C3DD6.toInt(), 0xFF12B8A6.toInt())

    fun ouvrir(a: Activity, jour: Int, jeu: Catalogue.Jeu?) {
        fun dp(v: Int) = PN.dp(a, v)
        val dlg = Dialog(a)
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE)
        val couleur = couleurs[jour % couleurs.size]

        val carte = LinearLayout(a).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply { cornerRadius = dp(28).toFloat(); setColor(0xFFFFF8E8.toInt()) }
            clipToOutline = true
        }
        // bandeau du jour
        val bandeau = FrameLayout(a).apply { setBackgroundColor(couleur) }
        bandeau.addView(TextView(a).apply {
            text = Textes.t("{j} décembre", "j" to jour); typeface = PN.lobster(a); textSize = 30f; setTextColor(Color.WHITE)
            gravity = Gravity.CENTER; setPadding(0, dp(16), 0, dp(16)); setShadowLayer(8f, 0f, 2f, 0x55000000)
        })
        bandeau.addView(TextView(a).apply {
            text = "✕"; textSize = 20f; setTextColor(Color.WHITE); gravity = Gravity.CENTER
            setOnClickListener { dlg.dismiss() }
        }, FrameLayout.LayoutParams(dp(48), dp(48), Gravity.END or Gravity.CENTER_VERTICAL))
        carte.addView(bandeau)

        val corps = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(14), dp(20), dp(20)) }

        // le nouveau jeu du jour
        if (jeu != null) {
            val ligne = LinearLayout(a).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                background = GradientDrawable().apply { cornerRadius = dp(20).toFloat(); setColor(jeu.couleur) }
                setPadding(dp(8), dp(8), dp(14), dp(8))
            }
            val cadre = FrameLayout(a)
            val an = LottieAnimationView(a); val img = ImageView(a).apply { scaleType = ImageView.ScaleType.CENTER_CROP }
            cadre.addView(an, FrameLayout.LayoutParams(-1, -1)); cadre.addView(img, FrameLayout.LayoutParams(-1, -1))
            FicheJeu.afficher(a, jeu, an, img, boucle = true)
            ligne.addView(cadre, LinearLayout.LayoutParams(dp(92), dp(76)))
            val tx = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(10), 0, 0, 0) }
            tx.addView(TextView(a).apply { text = Textes.t("Nouveau jeu !"); textSize = 12f; setTextColor(0xE6FFFFFF.toInt()); setTypeface(typeface, android.graphics.Typeface.BOLD) })
            tx.addView(TextView(a).apply { text = jeu.titre; typeface = PN.lobster(a); textSize = 19f; setTextColor(Color.WHITE) })
            ligne.addView(tx, LinearLayout.LayoutParams(0, -2, 1f))
            ligne.addView(TextView(a).apply { text = "▶"; textSize = 22f; setTextColor(Color.WHITE) })
            ligne.setOnClickListener { dlg.dismiss(); FicheJeu.ouvrir(a, jeu) }
            FicheJeu.appui(ligne)
            corps.addView(ligne, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(16) })
        }

        // la surprise
        val s = Textes.caseCalendrier(jour)
        val brun = 0xFF3E2723.toInt()
        fun titre(t: String) = corps.addView(TextView(a).apply { text = t; typeface = PN.lobster(a); textSize = 24f; setTextColor(0xFFC62828.toInt()) })
        fun paragraphe(t: String) = TextView(a).apply { text = t; textSize = 17f; setTextColor(brun); setLineSpacing(0f, 1.25f); setPadding(0, dp(8), 0, 0) }
        fun bouton(t: String, action: () -> Unit) = corps.addView(PN.bouton(a, t, couleur, action),
                LinearLayout.LayoutParams(-2, -2).apply { gravity = Gravity.CENTER_HORIZONTAL; topMargin = dp(16) })

        when (s.optString("type")) {
            "blague" -> {
                titre(s.optString("titre", Textes.t("La blague du jour")))
                val morceaux = s.optString("texte").split("\n\n", limit = 2)
                corps.addView(paragraphe(morceaux[0]))
                if (morceaux.size > 1) {
                    val reponse = paragraphe(morceaux[1]).apply { visibility = View.GONE; textSize = 19f; setTypeface(typeface, android.graphics.Typeface.BOLD) }
                    var b: View? = null
                    b = PN.bouton(a, Textes.t("Voir la réponse 😄"), couleur) { reponse.visibility = View.VISIBLE; b?.visibility = View.GONE }
                    corps.addView(b, LinearLayout.LayoutParams(-2, -2).apply { gravity = Gravity.CENTER_HORIZONTAL; topMargin = dp(14) })
                    corps.addView(reponse)
                }
            }
            "recette" -> {
                corps.addView(TextView(a).apply { text = "🍪 " + Textes.t("Recette de Noël"); textSize = 13f; setTextColor(0xFF8D6E63.toInt()) })
                titre(s.optString("titre"))
                corps.addView(paragraphe(s.optString("texte")))
                corps.addView(TextView(a).apply {
                    text = Textes.t("Demande toujours à un adulte de t'aider en cuisine !"); textSize = 13f
                    setTextColor(0xFF8D6E63.toInt()); setPadding(0, dp(12), 0, 0)
                })
            }
            "video" -> {
                corps.addView(TextView(a).apply { text = "🎬 " + Textes.t("La vidéo du jour"); textSize = 13f; setTextColor(0xFF8D6E63.toInt()) })
                val id = s.optString("video", "takeoff")
                titre(s.optString("titre"))
                val img = ImageView(a).apply { scaleType = ImageView.ScaleType.CENTER_CROP; clipToOutline = true
                    background = GradientDrawable().apply { cornerRadius = dp(16).toFloat(); setColor(couleur) } }
                try { a.assets.open("noel/st/v2026/img/scenes/${id}_2x.png").use { img.setImageBitmap(BitmapFactory.decodeStream(it)) } } catch (e: Exception) { img.visibility = View.GONE }
                corps.addView(img, LinearLayout.LayoutParams(-1, dp(150)).apply { topMargin = dp(10) })
                if (s.optString("texte").isNotBlank()) corps.addView(paragraphe(s.optString("texte")))
                bouton("▶  " + Textes.t("Regarder")) { dlg.dismiss(); a.startActivity(Intent(a, VideoActivity::class.java).putExtra("id", id)) }
            }
            "histoire" -> {
                corps.addView(TextView(a).apply { text = "📖 " + Textes.t("L'histoire du soir"); textSize = 13f; setTextColor(0xFF8D6E63.toInt()) })
                val n = s.optInt("histoire", -1)
                if (n >= 0 && n < Textes.nbHistoires) {
                    val h = Textes.histoire(n)
                    titre(h.titre)
                    corps.addView(paragraphe(h.resume))
                    bouton(Textes.t("Lire l'histoire")) { dlg.dismiss(); a.startActivity(Intent(a, HistoireActivity::class.java).putExtra("n", n)) }
                } else {
                    // histoire écrite depuis l'admin du site
                    titre(s.optString("titre"))
                    corps.addView(paragraphe(s.optString("texte")))
                }
            }
            else -> if (jeu == null) {
                titre(Textes.t("Surprise !"))
                corps.addView(paragraphe(Textes.t("Les lutins préparent encore cette case…")))
            }
        }

        val defil = ScrollView(a)
        defil.addView(corps)
        carte.addView(defil, LinearLayout.LayoutParams(-1, -2))
        val racine = FrameLayout(a).apply { setPadding(dp(18), dp(40), dp(18), dp(40)); setOnClickListener { dlg.dismiss() } }
        carte.setOnClickListener { }
        // télécommande : le fond ne doit pas prendre la main à la place des boutons
        racine.isFocusable = false; carte.isFocusable = false
        val large = if (a.resources.configuration.screenWidthDp >= 700) dp(480) else -1
        racine.addView(carte, FrameLayout.LayoutParams(large, -2, Gravity.CENTER))
        dlg.setContentView(racine)
        dlg.window?.apply {
            setBackgroundDrawable(ColorDrawable(0xAA000000.toInt()))
            setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            setWindowAnimations(android.R.style.Animation_Dialog)
        }
        // la case s'ouvre avec un petit rebond
        carte.scaleX = 0.6f; carte.scaleY = 0.6f; carte.alpha = 0f
        carte.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(380)
                .setInterpolator(android.view.animation.OvershootInterpolator(1.6f)).start()
        dlg.show()
    }

    /** La case du 24 : la pleine lune, le traîneau, et le bouton « Suivre le père Noël ». */
    fun ouvrir24(a: Activity) {
        fun dp(v: Int) = PN.dp(a, v)
        val dlg = Dialog(a)
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE)
        val maintenant = com.google.android.apps.santatracker.util.AdminClock.now()
        val etat = com.google.android.apps.santatracker.direct.Tournee.etat(a, maintenant)
        val carte = FrameLayout(a).apply {
            background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(0xFF040A1D.toInt(), 0xFF0B1D47.toInt(), 0xFF24508F.toInt()))
                    .apply { cornerRadius = dp(28).toFloat() }
            clipToOutline = true
        }
        // étoiles
        val r = java.util.Random(4)
        repeat(40) {
            val tt = dp(2 + r.nextInt(2))
            carte.addView(View(a).apply { background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.WHITE) }; alpha = 0.3f + r.nextFloat() * 0.7f },
                    FrameLayout.LayoutParams(tt, tt).apply { leftMargin = r.nextInt(dp(320)); topMargin = r.nextInt(dp(300)) })
        }
        carte.addView(TextView(a).apply {
            text = Textes.t("{j} décembre", "j" to 24); typeface = PN.lobster(a); textSize = 26f; setTextColor(0xFFF3EAD0.toInt()); gravity = Gravity.CENTER
        }, FrameLayout.LayoutParams(-1, -2, Gravity.TOP).apply { topMargin = dp(18) })
        val lune = View(a).apply {
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(0xFFFFFBE6.toInt(), 0xFFF4ECC4.toInt(), 0xFFDDCF95.toInt())).apply { shape = GradientDrawable.OVAL }
        }
        carte.addView(lune, FrameLayout.LayoutParams(dp(210), dp(210), Gravity.CENTER_HORIZONTAL or Gravity.TOP).apply { topMargin = dp(70) })
        val traineau = ImageView(a).apply {
            setImageResource(com.google.android.apps.santatracker.R.drawable.g_traineau_rennes); scaleX = -1f
            setColorFilter(0xFF081230.toInt(), android.graphics.PorterDuff.Mode.SRC_IN)
        }
        carte.addView(traineau, FrameLayout.LayoutParams(dp(250), dp(58), Gravity.CENTER_HORIZONTAL or Gravity.TOP).apply { topMargin = dp(80) })
        // le traîneau traverse la lune en boucle
        traineau.translationX = dp(300).toFloat()
        traineau.animate().translationX(-dp(300).toFloat()).setDuration(5200).setInterpolator(android.view.animation.LinearInterpolator())
                .withEndAction(object : Runnable { override fun run() {
                    if (!dlg.isShowing) return
                    traineau.translationX = dp(300).toFloat()
                    traineau.animate().translationX(-dp(300).toFloat()).setDuration(5200).withEndAction(this).start()
                } }).start()
        val ouvert = etat is com.google.android.apps.santatracker.direct.Tournee.Etat.EnCours
        val bouton = TextView(a).apply {
            setBackgroundResource(com.google.android.apps.santatracker.R.drawable.ste_ruban_2019)
            text = Textes.t("SUIVRE LE\nPÈRE NOËL"); setTextColor(Color.WHITE); textSize = 16f
            setTypeface(typeface, android.graphics.Typeface.BOLD); gravity = Gravity.CENTER; setPadding(dp(16), dp(8), dp(16), dp(10))
            if (!ouvert) alpha = 0.55f
            setOnClickListener {
                if (ouvert && com.google.android.apps.santatracker.direct.Tournee.etat(a) is com.google.android.apps.santatracker.direct.Tournee.Etat.EnCours) {
                    dlg.dismiss()
                    try { a.startActivity(Intent().setClassName(a, "com.google.android.apps.santatracker.tracker.ui.TrackerActivity")) } catch (e: Exception) { }
                } else android.widget.Toast.makeText(a, Textes.t("Le suivi commence le 24 décembre au départ du père Noël."), android.widget.Toast.LENGTH_LONG).show()
            }
        }
        FicheJeu.appui(bouton)
        carte.addView(bouton, FrameLayout.LayoutParams(dp(196), dp(90), Gravity.CENTER_HORIZONTAL or Gravity.TOP).apply { topMargin = dp(130) })
        val sous = when (etat) {
            is com.google.android.apps.santatracker.direct.Tournee.Etat.Avant -> {
                val s = ((etat.depart - maintenant) / 1000).coerceAtLeast(0)
                "🔒 " + if (s < 86400) Textes.t("Le père Noël décolle dans {h} h {m} min", "h" to s / 3600, "m" to (s % 3600) / 60)
                else Textes.t("Dans {j} j {h} h", "j" to s / 86400, "h" to (s % 86400) / 3600)
            }
            is com.google.android.apps.santatracker.direct.Tournee.Etat.EnCours -> Textes.t("✨ Une seule nuit par an ✨")
            else -> Textes.t("À l'année prochaine")
        }
        carte.addView(TextView(a).apply { text = sous; textSize = 15f; setTextColor(0xFFFFE9A8.toInt()); gravity = Gravity.CENTER },
                FrameLayout.LayoutParams(-1, -2, Gravity.TOP).apply { topMargin = dp(300) })
        carte.addView(TextView(a).apply {
            text = "✕"; textSize = 20f; setTextColor(Color.WHITE); gravity = Gravity.CENTER; setOnClickListener { dlg.dismiss() }
        }, FrameLayout.LayoutParams(dp(48), dp(48), Gravity.END or Gravity.TOP).apply { topMargin = dp(8); rightMargin = dp(8) })

        val racine = FrameLayout(a).apply { setPadding(dp(18), dp(40), dp(18), dp(40)); setOnClickListener { dlg.dismiss() } }
        carte.setOnClickListener { }
        // télécommande : le fond ne doit pas prendre la main à la place des boutons
        racine.isFocusable = false; carte.isFocusable = false
        val large = if (a.resources.configuration.screenWidthDp >= 700) dp(480) else -1
        racine.addView(carte, FrameLayout.LayoutParams(large, dp(350), Gravity.CENTER))
        dlg.setContentView(racine)
        dlg.window?.apply {
            setBackgroundDrawable(ColorDrawable(0xAA000000.toInt()))
            setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        }
        carte.scaleX = 0.6f; carte.scaleY = 0.6f; carte.alpha = 0f
        carte.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(420).setInterpolator(android.view.animation.OvershootInterpolator(1.6f)).start()
        dlg.show()
    }
}
