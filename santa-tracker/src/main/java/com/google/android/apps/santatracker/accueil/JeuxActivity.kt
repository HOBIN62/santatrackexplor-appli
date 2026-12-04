package com.google.android.apps.santatracker.accueil

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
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
        val (ouverts, fermes) = Catalogue.selection.partition { Catalogue.estOuvert(it, maintenant) }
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
                (v as com.google.android.material.card.MaterialCardView).setCardBackgroundColor(jeu.couleur)
                v.findViewById<TextView>(R.id.carte_titre).apply {
                    text = jeu.titre; setTextColor(android.graphics.Color.WHITE)
                }
                val badge = v.findViewById<TextView>(R.id.carte_badge)
                if (!ouvert) {
                    badge.visibility = View.VISIBLE
                    badge.text = "🔒 " + Catalogue.texteOuverture(jeu)
                    v.alpha = .62f
                } else if (Catalogue.nouveauAujourdhui(jeu, maintenant)) {
                    badge.visibility = View.VISIBLE
                    badge.text = "NOUVEAU"
                }
                FicheJeu.afficher(this, jeu, v.findViewById<LottieAnimationView>(R.id.carte_anim),
                        v.findViewById(R.id.carte_image), boucle = ouvert)
                if (!ouvert) v.findViewById<LottieAnimationView>(R.id.carte_anim).pauseAnimation()
                v.setOnClickListener { FicheJeu.ouvrir(this, jeu) }
                FicheJeu.appui(v)
                r.addView(v, LinearLayout.LayoutParams(0, -2, 1f).apply {
                    if (r.childCount > 0) marginStart = PageNuit.dp(this@JeuxActivity, 12)
                })
            }
            if (paire.size == 1) PageNuit.vide(this, r)
        }
    }
}
