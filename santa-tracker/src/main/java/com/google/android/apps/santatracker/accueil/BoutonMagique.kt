package com.google.android.apps.santatracker.accueil

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.SweepGradient
import android.graphics.Matrix
import android.util.AttributeSet
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.core.content.res.ResourcesCompat
import com.google.android.apps.santatracker.R
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * Le bouton du 24 décembre : on ne le voit qu'une nuit par an.
 * Halo doré qui respire, rayons qui tournent, bord d'or qui file, reflet qui passe,
 * étoiles qui scintillent autour. La première apparition de l'année est une explosion d'étoiles.
 */
class BoutonMagique @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {

    private val d = resources.displayMetrics.density
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val bord = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val texte = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textAlign = Paint.Align.CENTER
        typeface = ResourcesCompat.getFont(context, R.font.lobster)
        setShadowLayer(6 * resources.displayMetrics.density, 0f, 2 * resources.displayMetrics.density, 0x66000000)
    }
    private val pilule = RectF()
    private val chemin = Path()
    private val etoile = Path()
    private val mat = Matrix()
    private val debut = System.nanoTime()
    private var revelation = -1f          // instant de l'explosion (s), -1 = aucune
    private var apparition = 0f            // instant où le bouton est apparu

    var libelle = Textes.t("Suivre le père Noël")

    private class Eclat(val ang: Float, val vit: Float, val taille: Float, val or: Boolean, val tourne: Float)
    private val eclats = List(46) {
        Eclat(Random.nextFloat() * 2 * PI.toFloat(), 0.6f + Random.nextFloat() * 1.0f,
                2.5f + Random.nextFloat() * 4f, Random.nextFloat() < 0.7f, Random.nextFloat() * 6f - 3f)
    }
    private class Scintille(val u: Float, val v: Float, val phase: Float, val taille: Float)
    private val scintilles = List(16) {
        Scintille(Random.nextFloat(), Random.nextFloat(), Random.nextFloat() * 6.3f, 3f + Random.nextFloat() * 3.5f)
    }

    private fun maintenant() = (System.nanoTime() - debut) / 1e9f

    /** Première fois de l'année : grosse apparition avec explosion d'étoiles. */
    fun reveler() {
        revelation = maintenant(); apparition = revelation
        performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        invalidate()
    }

    /** Les fois suivantes : apparition douce. */
    fun montrer() {
        apparition = maintenant(); revelation = -1f
        invalidate()
    }

    override fun onDraw(c: Canvas) {
        val t = maintenant()
        val w = width.toFloat(); val h = height.toFloat()
        val cx = w / 2; val cy = h / 2
        val bw = min(w - 30 * d, 300 * d); val bh = min(h * 0.56f, 64 * d)

        // apparition : rebond (ressort) puis respiration
        val ta = t - apparition
        val entree = if (revelation >= 0) ressort(ta / 0.9f) else min(1f, ta / 0.35f)
        val souffle = 1f + 0.035f * sin(t * 2.6f)
        val ech = entree * souffle
        c.save()
        c.scale(ech, ech, cx, cy)

        // halo doré qui respire
        val halo = bw * (0.62f + 0.05f * sin(t * 2.6f))
        p.color = Color.WHITE
        p.shader = RadialGradient(cx, cy, halo, intArrayOf(0x88FFD86B.toInt(), 0x33FF6FA0, 0x00FF6FA0), floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
        c.drawCircle(cx, cy, halo, p)
        p.shader = null

        // rayons de lumière qui tournent lentement
        c.save(); c.rotate(t * 14f, cx, cy)
        p.color = Color.WHITE
        p.shader = RadialGradient(cx, cy, bw * 0.75f, intArrayOf(0x55FFF3C4, 0x22FFF3C4, 0x00FFF3C4), floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP)
        for (k in 0 until 12) {
            val a0 = (k * 30f) * PI.toFloat() / 180f
            chemin.reset()
            chemin.moveTo(cx, cy)
            chemin.lineTo(cx + cos(a0 - 0.07f) * bw * 0.75f, cy + sin(a0 - 0.07f) * bw * 0.75f)
            chemin.lineTo(cx + cos(a0 + 0.07f) * bw * 0.75f, cy + sin(a0 + 0.07f) * bw * 0.75f)
            chemin.close()
            c.drawPath(chemin, p)
        }
        p.shader = null
        c.restore()

        // la pilule : rouge-rose profond
        pilule.set(cx - bw / 2, cy - bh / 2, cx + bw / 2, cy + bh / 2)
        val rr = bh / 2
        p.color = 0x55000000
        c.drawRoundRect(pilule.left, pilule.top + 4 * d, pilule.right, pilule.bottom + 5 * d, rr, rr, p)
        p.color = Color.WHITE
        p.shader = LinearGradient(0f, pilule.top, 0f, pilule.bottom, intArrayOf(0xFFFF4F7B.toInt(), 0xFFE8173F.toInt(), 0xFFB80F3A.toInt()), null, Shader.TileMode.CLAMP)
        c.drawRoundRect(pilule, rr, rr, p)
        p.shader = null

        // reflet qui passe en travers, toutes les 2,6 s
        chemin.reset(); chemin.addRoundRect(pilule, rr, rr, Path.Direction.CW)
        c.save(); c.clipPath(chemin)
        val cycle = (t % 2.6f) / 2.6f
        p.color = Color.WHITE
        val xr = pilule.left - bw * 0.3f + cycle * bw * 1.8f
        p.shader = LinearGradient(xr - 40 * d, 0f, xr + 40 * d, 0f, intArrayOf(0x00FFFFFF, 0x66FFFFFF, 0x00FFFFFF), null, Shader.TileMode.CLAMP)
        c.save(); c.skew(-0.4f, 0f)
        c.drawRect(xr - 40 * d + pilule.top * 0.4f, pilule.top - 10 * d, xr + 40 * d + pilule.bottom * 0.4f, pilule.bottom + 10 * d, p)
        c.restore()
        p.shader = null
        // brillance en haut
        p.shader = LinearGradient(0f, pilule.top, 0f, cy, intArrayOf(0x55FFFFFF, 0x00FFFFFF), null, Shader.TileMode.CLAMP)
        c.drawRect(pilule.left, pilule.top, pilule.right, cy, p)
        p.shader = null
        c.restore()

        // bord d'or qui file tout autour
        val sweep = SweepGradient(cx, cy, intArrayOf(0xFFFFE9A0.toInt(), 0xFFF5B731.toInt(), 0xFFFFFFFF.toInt(), 0xFFF5B731.toInt(), 0xFFFFE9A0.toInt()), null)
        mat.reset(); mat.setRotate(t * 120f, cx, cy); sweep.setLocalMatrix(mat)
        bord.shader = sweep; bord.strokeWidth = 3.2f * d
        c.drawRoundRect(pilule, rr, rr, bord)

        // le texte
        texte.textSize = min(26 * d * resources.configuration.fontScale.coerceAtMost(1.15f), bh * 0.5f)
        val fm = texte.fontMetrics
        c.drawText(libelle, cx, cy - (fm.ascent + fm.descent) / 2, texte)

        // étoiles qui scintillent autour
        for (s in scintilles) {
            val a = 0.5f + 0.5f * sin(t * 3.1f + s.phase)
            val ex = pilule.left - 18 * d + s.u * (bw + 36 * d)
            val ey = if (s.v < 0.5f) pilule.top - 6 * d - s.v * 26 * d else pilule.bottom + 6 * d + (s.v - 0.5f) * 26 * d
            dessinerEtoile(c, ex, ey, s.taille * d * (0.5f + a * 0.7f), if (s.u < 0.5f) 0xFFFFE08A.toInt() else Color.WHITE, (a * 255).toInt(), t * 40f)
        }
        c.restore()

        // explosion d'étoiles de la révélation
        if (revelation >= 0) {
            val tr = t - revelation
            if (tr < 2.2f) {
                val flash = max(0f, 1f - tr / 0.5f)
                if (flash > 0) {
                    p.color = Color.WHITE
                    p.shader = RadialGradient(cx, cy, bw, intArrayOf(((flash * 200).toInt() shl 24) or 0xFFF6D0, 0x00FFF6D0), null, Shader.TileMode.CLAMP)
                    c.drawCircle(cx, cy, bw, p); p.shader = null
                }
                for (e in eclats) {
                    val dist = e.vit * bw * 0.75f * (1 - (1 - min(1f, tr / 1.2f)).let { it * it })
                    val ex = cx + cos(e.ang) * dist
                    val ey = cy + sin(e.ang) * dist * 0.75f + 40 * d * tr * tr
                    val a = (255 * max(0f, 1f - tr / 2.2f)).toInt()
                    dessinerEtoile(c, ex, ey, e.taille * d, if (e.or) 0xFFFFD54A.toInt() else Color.WHITE, a, tr * 200 * e.tourne)
                }
            } else revelation = -1f
        }
        if (isShown) postInvalidateOnAnimation()
    }

    private fun ressort(x: Float): Float {
        if (x <= 0f) return 0f
        if (x >= 1f) return 1f
        return 1f - cos(x * PI.toFloat() * 2.5f) * kotlin.math.exp(-x * 5.5f)
    }

    private fun dessinerEtoile(c: Canvas, x: Float, y: Float, r: Float, couleur: Int, alpha: Int, rot: Float) {
        etoile.reset()
        for (k in 0 until 8) {
            val a = (k * 45f + rot) * PI.toFloat() / 180f
            val rad = if (k % 2 == 0) r else r * 0.32f
            val px = x + cos(a) * rad; val py = y + sin(a) * rad
            if (k == 0) etoile.moveTo(px, py) else etoile.lineTo(px, py)
        }
        etoile.close()
        p.color = couleur; p.alpha = alpha.coerceIn(0, 255)
        c.drawPath(etoile, p)
        p.alpha = 255
    }
}
