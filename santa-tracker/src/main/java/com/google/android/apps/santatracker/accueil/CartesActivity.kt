package com.google.android.apps.santatracker.accueil

import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.res.ResourcesCompat
import com.google.android.apps.santatracker.R
import com.google.android.apps.santatracker.util.AdminClock

/** L'album des cartes postales du père Noël : celles reçues, et des cases mystère pour les autres. */
class CartesActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AdminClock.init(this)
    }

    override fun onResume() {
        super.onResume()
        Cartes.verifierNouvelles(this)
        val toutes = Cartes.toutes(this)
        val recues = Cartes.recues(this)
        val c = PageNuit.construire(this, Textes.t("Cartes postales"),
                Textes.t("{n} sur {t} reçues", "n" to toutes.count { it.id in recues }, "t" to toutes.size))
        fun dp(v: Int) = PageNuit.dp(this, v)
        val lobster = ResourcesCompat.getFont(this, R.font.lobster)

        // la boîte aux lettres
        val boite = ImageView(this).apply {
            try { assets.open("cartes/mailbox.png").use { setImageBitmap(BitmapFactory.decodeStream(it)) } } catch (e: Exception) { }
            adjustViewBounds = true
        }
        c.addView(boite, LinearLayout.LayoutParams(dp(150), dp(140)).apply { gravity = Gravity.CENTER_HORIZONTAL })
        if (recues.isEmpty()) {
            c.addView(TextView(this).apply {
                text = Textes.t("Le 24 décembre, le père Noël t'enverra une carte postale de chaque grande ville qu'il survole. Elles arriveront ici !")
                textSize = 15f; setTextColor(0xE6FFFFFF.toInt()); gravity = Gravity.CENTER; setPadding(dp(10), dp(6), dp(10), dp(16))
            })
        } else c.addView(android.view.View(this), LinearLayout.LayoutParams(1, dp(14)))

        toutes.chunked(2).forEach { paire ->
            val r = PageNuit.rangee(this, c)
            paire.forEach { carte ->
                val ok = carte.id in recues
                val cadre = com.google.android.material.card.MaterialCardView(this).apply {
                    radius = dp(14).toFloat(); cardElevation = dp(if (ok) 6 else 0).toFloat()
                    setCardBackgroundColor(if (ok) Color.WHITE else 0x1FFFFFFF); strokeWidth = 0
                }
                val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
                val img = FrameLayout(this)
                if (ok) {
                    img.addView(ImageView(this).apply {
                        scaleType = ImageView.ScaleType.CENTER_CROP
                        Thread { val b = Cartes.image(this@CartesActivity, carte.id, petite = true); post { setImageBitmap(b) } }.start()
                    }, FrameLayout.LayoutParams(-1, -1))
                } else {
                    img.addView(TextView(this).apply {
                        text = "?"; typeface = lobster; textSize = 40f; setTextColor(0x66FFFFFF); gravity = Gravity.CENTER
                    }, FrameLayout.LayoutParams(-1, -1))
                }
                col.addView(img, LinearLayout.LayoutParams(-1, dp(112)))
                col.addView(TextView(this).apply {
                    text = if (ok) carte.ville else "· · ·"; textSize = 14f; maxLines = 1
                    setTextColor(if (ok) 0xFF3E2723.toInt() else 0x99FFFFFF.toInt()); gravity = Gravity.CENTER
                    typeface = if (ok) lobster else null
                    setPadding(dp(6), dp(5), dp(6), dp(7))
                })
                cadre.addView(col)
                cadre.contentDescription = if (ok) carte.ville else Textes.t("Carte pas encore arrivée")
                cadre.setOnClickListener {
                    if (ok) startActivity(Intent(this, CarteActivity::class.java).putExtra(CarteActivity.EXTRA_ID, carte.id))
                    else android.widget.Toast.makeText(this, Textes.t("Cette carte arrivera quand le père Noël passera par là, le 24 décembre."), android.widget.Toast.LENGTH_SHORT).show()
                }
                FicheJeu.appui(cadre)
                r.addView(cadre, LinearLayout.LayoutParams(0, -2, 1f).apply { if (r.childCount > 0) marginStart = dp(12) })
            }
            if (paire.size == 1) PageNuit.vide(this, r)
        }
        c.addView(TextView(this).apply {
            text = Textes.t("Cartes postales : Google Santa Tracker (CC BY)"); textSize = 11f; setTextColor(0x80FFFFFF.toInt())
            gravity = Gravity.CENTER; setPadding(0, dp(10), 0, 0)
        })
    }
}
