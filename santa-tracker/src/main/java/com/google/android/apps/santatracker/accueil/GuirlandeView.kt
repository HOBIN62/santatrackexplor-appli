package com.google.android.apps.santatracker.accueil

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View

/** Bande de guirlande (points verts et rouges) entre deux étages du village, comme sur Santa Tracker. */
class GuirlandeView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {

    private val bande = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF9FCEFF.toInt() }
    private val vert = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF32A658.toInt() }
    private val rouge = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFF3333.toInt() }

    var couleur: Int
        get() = bande.color
        set(v) { bande.color = v; invalidate() }

    override fun onDraw(canvas: Canvas) {
        val h = height.toFloat()
        // proportions du dessin d'origine (72 de haut : bande de 40, points de rayon 6 tous les 35)
        val haut = h * 16f / 72f
        canvas.drawRect(0f, haut, width.toFloat(), h - haut, bande)
        val r = h * 6f / 72f
        val pas = h * 35f / 72f
        var x = h * 39f / 72f
        var i = 0
        while (x < width + r) {
            canvas.drawCircle(x, h / 2f, r, if (i % 2 == 0) vert else rouge)
            x += pas; i++
        }
    }
}
