package com.google.android.apps.santatracker.accueil

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.util.AttributeSet
import android.view.View
import com.google.android.apps.santatracker.R
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/**
 * SantaTrackExplor : « La lune de Noël ».
 * Un ciel de nuit, une lune qui grandit chaque soir de décembre (pleine le 24), une forêt enneigée sur
 * plusieurs plans, les lumières d'un village au loin, la neige qui tombe. On penche le téléphone :
 * les plans glissent à des vitesses différentes. Le 24, le traîneau et ses rennes traversent la pleine lune.
 */
class LuneView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : View(context, attrs), SensorEventListener {

    enum class Moment { AVANT, NUIT_DE_NOEL, APRES }

    var moment = Moment.AVANT
        set(v) { if (field != v) { field = v; invalidate() } }
    /** Part éclairée de la lune (0 = nouvelle lune, 1 = pleine). */
    var phase = 0.2f
    var actif = false
        set(v) {
            if (field == v) return
            field = v
            val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
            val g = sm?.getDefaultSensor(Sensor.TYPE_GRAVITY) ?: sm?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
            if (v) { if (g != null) sm?.registerListener(this, g, SensorManager.SENSOR_DELAY_UI); postInvalidateOnAnimation() }
            else sm?.unregisterListener(this)
        }

    private val d = resources.displayMetrics.density
    private val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val chemin = Path()
    private val ovale = RectF()
    private val m = Matrix()
    private val debut = System.nanoTime()
    private var inclX = 0f; private var inclY = 0f      // inclinaison lissée (-1..1)
    private var cibleX = 0f; private var cibleY = 0f

    private class Etoile(val x: Float, val y: Float, val r: Float, val ph: Float, val v: Float, val brillante: Boolean)
    private class Sapin(val x: Float, val h: Float, val base: Float)
    private class Flocon(val x: Float, val y: Float, val r: Float, val v: Float, val ph: Float)
    private class Cratere(val a: Float, val dist: Float, val r: Float, val o: Int)
    private var etoiles = emptyList<Etoile>()
    private var loin = emptyList<Sapin>()
    private var milieu = emptyList<Sapin>()
    private var flocons = emptyList<Flocon>()
    private var lumieres = emptyList<Triple<Float, Float, Float>>()
    private val crateres = Random(5).let { r -> List(18) { Cratere(r.nextFloat() * 6.28f, r.nextFloat().pow(0.7f) * 0.85f, 0.03f + r.nextFloat() * 0.11f, (30 + r.nextFloat() * 46).toInt()) } }
    private val traineau: Bitmap? = try { BitmapFactory.decodeResource(resources, R.drawable.g_traineau_rennes) } catch (e: Throwable) { null }
    private val silhouette = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
        colorFilter = PorterDuffColorFilter(0xFF081230.toInt(), PorterDuff.Mode.SRC_IN)
    }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        val r = Random(7)
        etoiles = List(170) {
            Etoile(r.nextFloat() * w, r.nextFloat().pow(1.4f) * h * 0.78f, (0.5f + r.nextFloat() * 0.8f) * d,
                    r.nextFloat() * 6.28f, 0.6f + r.nextFloat() * 2f, it < 8)
        }
        loin = List(28) { Sapin(-10 * d + r.nextFloat() * (w + 20 * d), (14 + r.nextFloat().pow(1.5f) * 20) * d, 0f) }.sortedBy { it.x }
        milieu = List(9) { Sapin(r.nextFloat() * w, (40 + r.nextFloat().pow(1.5f) * 30) * d, 0f) }.sortedBy { it.x }
        flocons = List(60) { Flocon(r.nextFloat() * w, r.nextFloat() * h, (1f + r.nextFloat() * 1.5f) * d, (18 + r.nextFloat() * 30) * d, r.nextFloat() * 6.28f) }
        lumieres = List(12) { Triple(w * 0.40f + r.nextFloat() * w * 0.2f, r.nextFloat() * 6 * d, r.nextFloat() * 6.28f) }
    }

    override fun onSensorChanged(e: SensorEvent) {
        cibleX = (-e.values[0] / 9.81f).coerceIn(-1f, 1f)
        cibleY = ((e.values[1] - 6.5f) / 9.81f).coerceIn(-1f, 1f)
    }
    override fun onAccuracyChanged(s: Sensor?, a: Int) {}

    override fun onDraw(c: Canvas) {
        val t = (System.nanoTime() - debut) / 1e9f
        val w = width.toFloat(); val h = height.toFloat()
        if (w <= 0f) return
        inclX += (cibleX - inclX) * 0.06f; inclY += (cibleY - inclY) * 0.06f
        val nuit = moment != Moment.AVANT

        // ciel
        p.shader = LinearGradient(0f, 0f, 0f, h, intArrayOf(0xFF040A1D.toInt(), 0xFF0B1D47.toInt(), 0xFF18397A.toInt(), 0xFF24508F.toInt()),
                floatArrayOf(0f, 0.45f, 0.8f, 1f), Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, w, h, p); p.shader = null

        // étoiles
        c.save(); c.translate(inclX * 3 * d, inclY * 2 * d)
        for (s in etoiles) {
            val tw = 0.5f + 0.5f * sin(t * s.v + s.ph)
            if (s.brillante) {
                p.shader = RadialGradient(s.x, s.y, 6 * d, 0x66FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP)
                p.alpha = (120 + 135 * tw).toInt(); c.drawCircle(s.x, s.y, 6 * d, p); p.shader = null
            }
            p.color = Color.WHITE; p.alpha = (70 + 170 * tw).toInt()
            c.drawCircle(s.x, s.y, s.r * (if (s.brillante) 1.4f else 1f), p)
        }
        c.restore(); p.alpha = 255

        // lune
        // SantaTrackExplor : à l'horizontale (télé), la lune garde une taille raisonnable et se place à droite
        val paysage = w > h * 1.2f
        val base = if (paysage) h * 0.62f else w
        val rL = if (nuit) base * 0.32f else base * 0.225f
        val cxL = (if (paysage) w * 0.70f else if (nuit) w * 0.5f else w * 0.61f) + inclX * 6 * d
        val cyL = (if (paysage) h * 0.36f else if (nuit) h * CENTRE_NUIT else h * 0.42f) + inclY * 4 * d
        dessinerLune(c, cxL, cyL, rL, if (nuit) 1f else phase)

        // voiles de nuages qui glissent devant la lune
        for ((k, decal) in listOf(0f to 0.6f, 1f to 0.8f)) {
            val x = ((t * (8 + k * 5) * d + k * w * 0.6f) % (w + 260 * d)) - 130 * d
            val y = cyL + rL * decal
            c.save(); c.translate(x, y); c.scale(1f, 0.07f)
            p.shader = RadialGradient(0f, 0f, 120 * d, 0x559DB4E6, 0x009DB4E6, Shader.TileMode.CLAMP)
            c.drawCircle(0f, 0f, 120 * d, p); p.shader = null; c.restore()
        }

        // le traîneau et ses rennes traversent la pleine lune (nuit du 24)
        val tr = traineau
        if (moment == Moment.NUIT_DE_NOEL && tr != null) {
            val cycle = 13f; val u = (t % cycle) / 7f
            if (u <= 1f) {
                val lw = w * 0.72f; val lh = lw * tr.height / tr.width
                val x = w + lw * 0.1f - u * (w + lw * 1.2f)
                val y = cyL - rL * 0.95f - u * rL * 0.2f
                m.reset(); m.postScale(-lw / tr.width, lh / tr.height); m.postTranslate(x + lw, y)
                m.postRotate(-5f, x + lw / 2, y + lh / 2)
                c.drawBitmap(tr, m, silhouette)
            }
        }

        // brume, collines et forêt (chaque plan bouge un peu plus que le précédent)
        p.shader = LinearGradient(0f, h * 0.66f, 0f, h * 0.87f, 0x004F78C4, 0x596D93D8, Shader.TileMode.CLAMP)
        c.drawRect(0f, h * 0.66f, w, h * 0.87f, p); p.shader = null
        c.save(); c.translate(inclX * 8 * d, 0f)
        colline(c, h * 0.81f, h * 0.785f, h * 0.80f, w, 0xFF9FB6E2.toInt(), 0xFF7F9BD2.toInt())
        for (s in loin) sapin(c, s.x, h * 0.81f + sin(s.x / (90 * d)) * 6 * d, s.h, 0xFF3A5D9E.toInt(), null)
        for ((x, dy, ph) in lumieres) {
            p.color = 0xFFFFD27A.toInt(); p.alpha = (150 + 105 * (0.5f + 0.5f * sin(t * 2 + ph))).toInt()
            c.drawCircle(x, h * 0.815f + dy, 1.4f * d, p)
        }
        p.alpha = 255
        c.restore()
        c.save(); c.translate(inclX * 13 * d, 0f)
        colline(c, h * 0.885f, h * 0.84f, h * 0.87f, w, if (nuit) 0xFFCFDCF3.toInt() else 0xFFE3ECFB.toInt(), if (nuit) 0xFFA4B9E2.toInt() else 0xFFB3C7EA.toInt())
        for (s in milieu) sapin(c, s.x, h * 0.87f + sin(s.x / (90 * d) + 2) * 6 * d, s.h, 0xFF1E3A74.toInt(), 0xFFDFE9FB.toInt())
        c.restore()
        c.save(); c.translate(inclX * 20 * d, 0f)
        sapin(c, w * 0.04f, h, 150 * d, 0xFF0F2250.toInt(), 0xFFCFDCF3.toInt())
        sapin(c, w * 0.97f, h + 4 * d, 170 * d, 0xFF0F2250.toInt(), 0xFFCFDCF3.toInt())
        sapin(c, w * 0.89f, h, 96 * d, 0xFF132A5C.toInt(), 0xFFCFDCF3.toInt())
        c.restore()

        // neige qui tombe
        p.color = Color.WHITE
        for (f in flocons) {
            val y = (f.y + t * f.v) % (h + 10 * d)
            val x = f.x + sin(t * 0.8f + f.ph) * 10 * d + inclX * 10 * d
            p.alpha = 200; c.drawCircle(x, y, f.r, p)
        }
        p.alpha = 255
        if (actif) postInvalidateOnAnimation()
    }

    private fun colline(c: Canvas, bas: Float, y1: Float, y2: Float, w: Float, haut: Int, fond: Int) {
        chemin.reset()
        chemin.moveTo(-20 * d, height.toFloat()); chemin.lineTo(-20 * d, bas)
        chemin.quadTo(w * 0.27f, y1, w * 0.52f, (bas + y2) / 2)
        chemin.quadTo(w * 0.78f, y2 + (bas - y1) * 0.4f, w + 20 * d, y1 + (bas - y1) * 0.3f)
        chemin.lineTo(w + 20 * d, height.toFloat()); chemin.close()
        p.shader = LinearGradient(0f, y1, 0f, height.toFloat(), haut, fond, Shader.TileMode.CLAMP)
        c.drawPath(chemin, p); p.shader = null
    }

    private fun sapin(c: Canvas, x: Float, base: Float, h: Float, coul: Int, neige: Int?) {
        val lw = h * 0.46f
        for (k in 0 until 3) {
            val tt = k / 3f; val y = base - h * tt * 0.78f; val ww = lw * (1 - tt * 0.55f)
            chemin.reset(); chemin.moveTo(x - ww / 2, y); chemin.lineTo(x, y - h * 0.42f); chemin.lineTo(x + ww / 2, y); chemin.close()
            p.color = coul; c.drawPath(chemin, p)
            if (neige != null) {
                val yy = y - h * 0.42f
                chemin.reset(); chemin.moveTo(x - ww * 0.22f, yy + h * 0.19f); chemin.lineTo(x, yy); chemin.lineTo(x + ww * 0.22f, yy + h * 0.19f); chemin.close()
                p.color = neige; p.alpha = 205; c.drawPath(chemin, p); p.alpha = 255
            }
        }
        p.color = coul; c.drawRect(x - lw * 0.05f, base - 2 * d, x + lw * 0.05f, base + 8 * d, p)
    }

    private fun dessinerLune(c: Canvas, cx: Float, cy: Float, r: Float, ph: Float) {
        // halo
        p.shader = RadialGradient(cx, cy, r * 2.1f, intArrayOf(0x2EE9F0FF, 0x2EE9F0FF, 0x129FB8FF, 0x009FB8FF), floatArrayOf(0f, 0.45f, 0.7f, 1f), Shader.TileMode.CLAMP)
        c.drawCircle(cx, cy, r * 2.1f, p); p.shader = null
        // lumière cendrée (la partie dans l'ombre, à peine visible)
        p.color = 0xFF1B2D55.toInt(); p.alpha = 130; c.drawCircle(cx, cy, r, p); p.alpha = 255
        // partie éclairée : demi-disque droit + terminateur en ellipse
        chemin.reset()
        ovale.set(cx - r, cy - r, cx + r, cy + r)
        chemin.arcTo(ovale, -90f, 180f, true)
        val k = 1 - 2 * ph.coerceIn(0f, 1f)
        ovale.set(cx - abs(k) * r, cy - r, cx + abs(k) * r, cy + r)
        // du bas vers le haut : par la droite (croissant) ou par la gauche (gibbeuse)
        chemin.arcTo(ovale, 90f, if (k > 0) -180f else 180f, false)
        chemin.close()
        c.save(); c.clipPath(chemin)
        p.shader = RadialGradient(cx - r * 0.2f, cy - r * 0.24f, r * 1.1f, intArrayOf(0xFFFFFBE6.toInt(), 0xFFF4ECC4.toInt(), 0xFFDDCF95.toInt()), floatArrayOf(0f, 0.6f, 1f), Shader.TileMode.CLAMP)
        c.drawCircle(cx, cy, r, p); p.shader = null
        for (q in crateres) {
            p.color = 0xFFB9AB78.toInt(); p.alpha = q.o
            val x = cx + cos(q.a) * q.dist * r; val y = cy + sin(q.a) * q.dist * r
            ovale.set(x - q.r * r, y - q.r * r * 0.85f, x + q.r * r, y + q.r * r * 0.85f); c.drawOval(ovale, p)
        }
        p.alpha = 255
        p.shader = RadialGradient(cx, cy, r, intArrayOf(0x00000000, 0x00000000, 0x478A7A45), floatArrayOf(0f, 0.78f, 1f), Shader.TileMode.CLAMP)
        c.drawCircle(cx, cy, r, p); p.shader = null
        c.restore()
    }

    companion object {
        /** Hauteur du centre de la pleine lune (part de la hauteur de la scène). */
        const val CENTRE_NUIT = 0.40f
        /** La phase de la lune pour une date : un fin croissant le 1er décembre, presque pleine le 24. */
        fun phasePour(maintenant: Long): Float {
            val cal = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("Europe/Paris")).apply { timeInMillis = maintenant }
            val jour = cal.get(java.util.Calendar.DAY_OF_MONTH)
            val heure = cal.get(java.util.Calendar.HOUR_OF_DAY) / 24f
            return when (cal.get(java.util.Calendar.MONTH)) {
                java.util.Calendar.DECEMBER -> min(0.93f, 0.10f + (jour - 1 + heure) / 23f * 0.82f)
                java.util.Calendar.NOVEMBER -> 0.06f
                else -> max(0.06f, 0.06f)
            }
        }
    }
}
