package com.google.android.apps.santatracker.accueil

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.view.View
import androidx.core.content.res.ResourcesCompat
import com.google.android.apps.santatracker.R
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Une porte du calendrier de l'avent. Elle ne montre que son numéro : rien ne laisse deviner la surprise.
 * Verrouillée : bois bleu de nuit, givre et cadenas. Prête : porte de couleur, couronne de Noël et poignée dorée.
 */
class PorteView(context: Context, private val numero: Int, private val couleur: Int,
                private val verrouillee: Boolean, private val duJour: Boolean) : View(context) {

    private val d = resources.displayMetrics.density
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val texte = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER; color = Color.WHITE
        typeface = ResourcesCompat.getFont(context, R.font.lobster) ?: Typeface.DEFAULT_BOLD
    }
    private val r = RectF()

    private fun melange(a: Int, b: Int, t: Float) = Color.rgb(
            (Color.red(a) + (Color.red(b) - Color.red(a)) * t).toInt(),
            (Color.green(a) + (Color.green(b) - Color.green(a)) * t).toInt(),
            (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t).toInt())

    override fun onDraw(c: Canvas) {
        val l = width.toFloat(); val h = height.toFloat()
        val fond = if (verrouillee) 0xFF1D3768.toInt() else couleur
        // le bois et son cadre
        p.style = Paint.Style.FILL; p.color = melange(fond, Color.BLACK, .28f)
        r.set(0f, 0f, l, h); c.drawRoundRect(r, 20 * d, 20 * d, p)
        p.color = fond
        r.set(4 * d, 4 * d, l - 4 * d, h - 4 * d); c.drawRoundRect(r, 16 * d, 16 * d, p)
        // deux panneaux moulurés
        val milieu = h * .5f
        for (i in 0..1) {
            r.set(12 * d, if (i == 0) 12 * d else milieu + 3 * d, l - 12 * d, if (i == 0) milieu - 3 * d else h - 12 * d)
            p.style = Paint.Style.FILL; p.color = melange(fond, Color.BLACK, .13f); c.drawRoundRect(r, 8 * d, 8 * d, p)
            p.style = Paint.Style.STROKE; p.strokeWidth = 1.5f * d; p.color = melange(fond, Color.WHITE, .22f); c.drawRoundRect(r, 8 * d, 8 * d, p)
        }
        val cx = l / 2; val cy = h / 2; val rayon = min(l, h) * .29f
        // le médaillon du numéro
        p.style = Paint.Style.FILL; p.color = melange(fond, Color.BLACK, if (verrouillee) .3f else .22f); c.drawCircle(cx, cy, rayon, p)
        if (!verrouillee) {
            // la couronne de sapin et ses boules rouges et dorées
            for (i in 0 until 18) {
                val a = Math.toRadians(i * 20.0)
                p.color = if (i % 2 == 0) 0xFF1F7A3D.toInt() else 0xFF2FA557.toInt()
                c.drawCircle(cx + (rayon * cos(a)).toFloat(), cy + (rayon * sin(a)).toFloat(), rayon * .22f, p)
            }
            for (i in 0 until 6) {
                val a = Math.toRadians(i * 60.0 + 30)
                p.color = if (i % 2 == 0) 0xFFFFD86B.toInt() else 0xFFFFFFFF.toInt()
                c.drawCircle(cx + (rayon * cos(a)).toFloat(), cy + (rayon * sin(a)).toFloat(), rayon * .11f, p)
            }
            // la poignée
            p.color = 0xFFB9872B.toInt(); c.drawCircle(l - 15 * d, cy + 1.5f * d, 5.5f * d, p)
            p.color = 0xFFFFD86B.toInt(); c.drawCircle(l - 15 * d, cy, 5 * d, p)
        } else {
            // la neige posée en haut de la porte
            p.color = 0xCCEAF3FF.toInt()
            c.save(); r.set(0f, 0f, l, 11 * d); c.clipRect(r)
            r.set(0f, 0f, l, h); c.drawRoundRect(r, 20 * d, 20 * d, p); c.restore()
            for (i in 0..5) c.drawCircle(l * (.12f + i * .152f), 10 * d, (if (i % 2 == 0) 6 else 4) * d, p)
            // le cadenas
            val x = cx; val y = h - 17 * d
            p.style = Paint.Style.STROKE; p.strokeWidth = 2.4f * d; p.color = 0xFFF5C23A.toInt()
            r.set(x - 4.5f * d, y - 9 * d, x + 4.5f * d, y + 3 * d); c.drawArc(r, 180f, 180f, false, p)
            p.style = Paint.Style.FILL
            r.set(x - 7 * d, y - 3 * d, x + 7 * d, y + 7 * d); c.drawRoundRect(r, 2.5f * d, 2.5f * d, p)
        }
        texte.textSize = rayon * 1.15f; texte.alpha = if (verrouillee) 190 else 255
        texte.setShadowLayer(4 * d, 0f, 1.5f * d, 0x66000000)
        c.drawText(numero.toString(), cx, cy - (texte.ascent() + texte.descent()) / 2, texte)
        if (duJour) {
            p.style = Paint.Style.STROKE; p.strokeWidth = 4 * d; p.color = 0xFFFFD86B.toInt()
            r.set(2 * d, 2 * d, l - 2 * d, h - 2 * d); c.drawRoundRect(r, 18 * d, 18 * d, p)
        }
    }
}
