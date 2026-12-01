package com.google.android.apps.santatracker.accueil

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View
import kotlin.random.Random

/** Flocons qui tombent doucement devant le village (ne capte pas les touchers). */
class NeigeView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {

    private class Flocon(var x: Float, var y: Float, val r: Float, val v: Float, val phase: Float)

    private val d = resources.displayMetrics.density
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt() }
    private val flocons = ArrayList<Flocon>()
    private var dernier = 0L
    var actif = true

    init {
        isClickable = false
        isFocusable = false
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        flocons.clear()
        val rnd = Random(12)
        repeat(55) {
            flocons.add(Flocon(rnd.nextFloat() * w, rnd.nextFloat() * h, (1.2f + rnd.nextFloat() * 2.4f) * d,
                    (18f + rnd.nextFloat() * 34f) * d, rnd.nextFloat() * 6.28f))
        }
    }

    override fun onDraw(canvas: Canvas) {
        val t = System.nanoTime()
        val dt = if (dernier == 0L) 0f else ((t - dernier) / 1e9f).coerceAtMost(0.05f)
        dernier = t
        val h = height.toFloat(); val w = width.toFloat()
        val s = t / 1e9f
        for (f in flocons) {
            f.y += f.v * dt
            f.x += (Math.sin((s * 0.8f + f.phase).toDouble()) * 10 * d * dt).toFloat()
            if (f.y > h + 6 * d) { f.y = -6 * d; f.x = Random.nextFloat() * w }
            p.alpha = (110 + f.r / d * 40).toInt().coerceAtMost(230)
            canvas.drawCircle(f.x, f.y, f.r, p)
        }
        if (actif) postInvalidateOnAnimation()
    }

    override fun onAttachedToWindow() { super.onAttachedToWindow(); dernier = 0L; invalidate() }
}
