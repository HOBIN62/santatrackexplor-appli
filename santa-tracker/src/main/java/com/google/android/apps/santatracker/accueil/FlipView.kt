package com.google.android.apps.santatracker.accueil

import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.util.AttributeSet
import android.view.View

/**
 * Le compte à rebours de l'accueil : une horloge à volets (jours, heures, minutes, secondes).
 * Quand un chiffre change, son volet bascule comme dans une gare.
 */
class FlipView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {

    private val d = resources.displayMetrics.density
    private val chiffres = CharArray(8) { '0' }
    private val anciens = CharArray(8) { '0' }
    private val bascule = LongArray(8)
    private val DUREE = 260L
    var etiquettes = listOf("JOURS", "HEURES", "MIN", "SEC")
        set(v) { field = v; invalidate() }

    private val fond = Paint(Paint.ANTI_ALIAS_FLAG)
    private val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFF6F1DE.toInt(); textAlign = Paint.Align.CENTER; typeface = Typeface.create("sans-serif", Typeface.BOLD)
    }
    private val lab = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF9CB0DE.toInt(); textAlign = Paint.Align.CENTER; typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        letterSpacing = 0.15f
    }
    private val r = RectF()
    private val tw = 30 * d; private val th = 44 * d; private val gap = 3 * d; private val gGap = 12 * d

    override fun onMeasure(wm: Int, hm: Int) {
        val w = (4 * (2 * tw + gap) + 3 * gGap + 8 * d).toInt()
        val h = (th + 22 * d).toInt()
        setMeasuredDimension(resolveSize(w, wm), resolveSize(h, hm))
    }

    /** Valeurs : jours, heures, minutes, secondes. */
    fun afficher(j: Long, hh: Long, mm: Long, ss: Long) {
        val s = String.format("%02d%02d%02d%02d", j.coerceAtMost(99), hh, mm, ss)
        val now = System.currentTimeMillis()
        for (i in 0 until 8) if (s[i] != chiffres[i]) {
            anciens[i] = chiffres[i]; chiffres[i] = s[i]; bascule[i] = now
        }
        invalidate()
    }

    override fun onDraw(c: Canvas) {
        val total = 4 * (2 * tw + gap) + 3 * gGap
        var x = (width - total) / 2f
        val now = System.currentTimeMillis()
        var anime = false
        txt.textSize = th * 0.68f
        lab.textSize = 9.5f * d
        for (g in 0 until 4) {
            val gx = x
            for (k in 0 until 2) {
                val i = g * 2 + k
                val p = ((now - bascule[i]).toFloat() / DUREE).coerceIn(0f, 1f)
                if (p < 1f) anime = true
                tuile(c, x, 0f, chiffres[i], anciens[i], p)
                x += tw + gap
            }
            c.drawText(etiquettes.getOrElse(g) { "" }, gx + tw + gap / 2, th + 16 * d, lab)
            x += gGap - gap
        }
        if (anime) postInvalidateOnAnimation()
    }

    private fun moitie(c: Canvas, x: Float, y: Float, ch: Char, haut: Boolean, sy: Float, assombrir: Float) {
        val mid = y + th / 2
        c.save()
        if (haut) c.clipRect(x, y, x + tw, mid) else c.clipRect(x, mid, x + tw, y + th)
        c.scale(1f, sy, x, mid)
        fond.shader = LinearGradient(0f, y, 0f, y + th, intArrayOf(0xFF1E3264.toInt(), 0xFF1A2B57.toInt(), 0xFF12204A.toInt(), 0xFF0F1B40.toInt()),
                floatArrayOf(0f, 0.5f, 0.5f, 1f), Shader.TileMode.CLAMP)
        r.set(x, y, x + tw, y + th); c.drawRoundRect(r, 6 * d, 6 * d, fond); fond.shader = null
        val fm = txt.fontMetrics
        c.drawText(ch.toString(), x + tw / 2, mid - (fm.ascent + fm.descent) / 2, txt)
        if (assombrir > 0f) { fond.color = 0xFF000000.toInt(); fond.alpha = (assombrir * 120).toInt(); c.drawRect(x, y, x + tw, y + th, fond); fond.alpha = 255 }
        c.restore()
    }

    private fun tuile(c: Canvas, x: Float, y: Float, neuf: Char, ancien: Char, p: Float) {
        // ombre
        fond.color = 0x66000000; r.set(x, y + 3 * d, x + tw, y + th + 3 * d); c.drawRoundRect(r, 6 * d, 6 * d, fond)
        // fond : haut = nouveau chiffre, bas = ancien tant que le volet n'est pas retombé
        moitie(c, x, y, neuf, true, 1f, 0f)
        moitie(c, x, y, if (p < 1f) ancien else neuf, false, 1f, 0f)
        if (p < 1f) {
            if (p < 0.5f) moitie(c, x, y, ancien, true, 1f - p * 2, p * 1.2f)          // le haut de l'ancien chiffre tombe
            else moitie(c, x, y, neuf, false, (p - 0.5f) * 2, (1 - p) * 1.2f)          // le bas du nouveau se déplie
        }
        // charnière
        fond.color = 0xFF050B1F.toInt(); c.drawRect(x, y + th / 2 - 0.6f * d, x + tw, y + th / 2 + 0.6f * d, fond)
    }
}
