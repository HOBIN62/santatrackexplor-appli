package com.google.android.apps.santatracker.accueil

import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.airbnb.lottie.LottieAnimationView
import com.google.android.apps.santatracker.R
import com.google.android.apps.santatracker.util.AdminClock

/** SantaTrackExplor : tous les jeux, ceux déjà ouverts puis ceux qui arrivent (avec cadenas). */
class JeuxActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AdminClock.init(this)
    }

    override fun onResume() {
        super.onResume()
        val maintenant = AdminClock.now()
        val (ouverts, fermes) = Catalogue.selection.partition { Catalogue.estOuvert(it, maintenant) && !Avent.encoreCache(this, it, maintenant) }
        val c = PageNuit.construire(this, Textes.t("Les jeux"),
                if (fermes.isEmpty()) Textes.t("Tous les jeux sont ouverts !") else Textes.t("Un nouveau jeu s'ouvre chaque jour"))
        PageNuit.section(this, c, Textes.t("Prêts à jouer"))
        grille(c, ouverts, true, maintenant)
        if (fermes.isNotEmpty()) {
            PageNuit.section(this, c, Textes.t("Bientôt"))
            grille(c, fermes, false, maintenant)
        }
    }

    private fun grille(c: LinearLayout, jeux: List<Catalogue.Jeu>, ouvert: Boolean, maintenant: Long) {
        jeux.chunked(2).forEach { paire ->
            val r = PageNuit.rangee(this, c)
            paire.forEach { jeu ->
                val v = LayoutInflater.from(this).inflate(R.layout.ste_item_carte, r, false)
                if (!ouvert) {
                    mystere(v, jeu, maintenant)
                    r.addView(v, LinearLayout.LayoutParams(0, -2, 1f).apply {
                        if (r.childCount > 0) marginStart = PageNuit.dp(this@JeuxActivity, 12)
                    })
                    return@forEach
                }
                (v as com.google.android.material.card.MaterialCardView).setCardBackgroundColor(jeu.couleur)
                v.findViewById<TextView>(R.id.carte_titre).apply {
                    text = jeu.titre; setTextColor(android.graphics.Color.WHITE)
                }
                val badge = v.findViewById<TextView>(R.id.carte_badge)
                if (Catalogue.nouveauAujourdhui(jeu, maintenant)) {
                    badge.visibility = View.VISIBLE
                    badge.text = Textes.t("NOUVEAU")
                }
                FicheJeu.afficher(this, jeu, v.findViewById<LottieAnimationView>(R.id.carte_anim),
                        v.findViewById(R.id.carte_image), boucle = true)
                v.setOnClickListener { FicheJeu.ouvrir(this, jeu) }
                FicheJeu.appui(v)
                r.addView(v, LinearLayout.LayoutParams(0, -2, 1f).apply {
                    if (r.childCount > 0) marginStart = PageNuit.dp(this@JeuxActivity, 12)
                })
            }
            if (paire.size == 1) PageNuit.vide(this, r)
        }
    }

    /** Un jeu encore caché : ni son nom ni son dessin, juste un cadeau et sa date. */
    private fun mystere(v: View, jeu: Catalogue.Jeu, maintenant: Long) {
        val duJour = Avent.encoreCache(this, jeu, maintenant)
        (v as com.google.android.material.card.MaterialCardView).setCardBackgroundColor(if (duJour) 0xFFC9303F.toInt() else 0xFF1D3768.toInt())
        v.findViewById<TextView>(R.id.carte_titre).text = Textes.t("Surprise !")
        v.findViewById<View>(R.id.carte_anim).visibility = View.GONE
        v.findViewById<FrameLayout>(R.id.carte_dessin).addView(TextView(this).apply {
            text = "🎁"; textSize = 58f; gravity = Gravity.CENTER; setTextColor(android.graphics.Color.WHITE)
        }, 0, FrameLayout.LayoutParams(-1, -1))
        v.findViewById<TextView>(R.id.carte_badge).apply {
            visibility = View.VISIBLE
            text = if (duJour) Textes.t("Ouvre ta porte !") else "🔒 " + Catalogue.texteOuverture(jeu)
        }
        v.setOnClickListener { if (duJour) CalendrierActivity.ouvrir(this) else FicheJeu.ouvrir(this, jeu) }
        FicheJeu.appui(v)
    }
}
