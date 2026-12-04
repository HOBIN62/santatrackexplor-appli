package com.google.android.apps.santatracker.accueil

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.util.AttributeSet
import android.view.View
import com.google.android.apps.santatracker.R
import org.json.JSONArray
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * SantaTrackExplor : la scène de nuit de l'accueil.
 * Ciel étoilé, aurore boréale, la Terre qui tourne (vrais continents), le traîneau de Google
 * et ses rennes en orbite, et le village illuminé sur l'horizon.
 * Le 24 décembre, la Terre se tourne vers la ville où se trouve le père Noël.
 */
class NuitView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {

    private val d = resources.displayMetrics.density
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val trait = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val terre = Path()
    private val tmp = Path()
    private val r = RectF()
    private val m = Matrix()

    /** Continents : pour chaque terre, longitudes et latitudes en radians. */
    private val terres: List<DoubleArray> = chargerTerres()
    private val traineau: Bitmap? = BitmapFactory.decodeResource(resources, R.drawable.g_traineau_rennes)

    private class Etoile(val x: Float, val y: Float, val rayon: Float, val phase: Float, val vitesse: Float)
    private var etoiles = listOf<Etoile>()
    private var ciel: Shader? = null
    private var village = Path()
    private val fenetres = ArrayList<RectF>()

    var actif = true
        set(v) { field = v; if (v) invalidate() }

    /** Pendant la tournée : position du père Noël (degrés), sinon null = la Terre tourne seule. */
    var pereNoel: Pair<Double, Double>? = null

    /** Les villes de la tournée (lat, lng), dans l'ordre de passage. */
    var villes: List<Pair<Double, Double>> = emptyList()
    /** Nombre de villes déjà livrées ; -1 = la répétition en boucle (avant le 24). */
    var livrees = -1
    private val couleursCadeaux = intArrayOf(0xFFE53950.toInt(), 0xFF2E9E5A.toInt(), 0xFF2F7BFF.toInt(), 0xFFFF8A3D.toInt(), 0xFF8C3DD6.toInt())
    private val boite = RectF()

    private val debut = System.nanoTime()
    private var lonVue = -10.0

    private fun chargerTerres(): List<DoubleArray> = try {
        val txt = context.assets.open("accueil/terres.json").bufferedReader().use { it.readText() }
        val a = JSONArray(txt)
        List(a.length()) { i ->
            val poly = a.getJSONArray(i)
            DoubleArray(poly.length() * 2) { k ->
                val pt = poly.getJSONArray(k / 2)
                pt.getDouble(k % 2) * PI / 180.0
            }
        }
    } catch (e: Exception) {
        emptyList()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        ciel = LinearGradient(0f, 0f, 0f, h.toFloat(), intArrayOf(0xFF0A1235.toInt(), 0xFF13296E.toInt(), 0xFF1B3A8A.toInt()),
                floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
        val rnd = Random(24)
        etoiles = List(110) {
            Etoile(rnd.nextFloat() * w, rnd.nextFloat() * h * 0.82f, (0.4f + rnd.nextFloat() * 1.3f) * d,
                    rnd.nextFloat() * 6.28f, 0.6f + rnd.nextFloat() * 1.8f)
        }
        // village en silhouette sur l'horizon
        village = Path()
        fenetres.clear()
        val sol = h - 26 * d
        village.moveTo(0f, h.toFloat())
        village.lineTo(0f, sol)
        var x = 0f
        var i = 0
        while (x < w + 40 * d) {
            val haut = (16 + (i * 7 % 3) * 9) * d
            val larg = (26 + (i * 5 % 3) * 6) * d
            village.lineTo(x, sol - haut)
            village.lineTo(x + larg / 2, sol - haut - 14 * d)
            village.lineTo(x + larg, sol - haut)
            village.lineTo(x + larg, sol)
            fenetres.add(RectF(x + larg / 2 - 3 * d, sol - haut + 5 * d, x + larg / 2 + 3 * d, sol - haut + 11 * d))
            x += larg + 6 * d
            village.lineTo(x, sol)
            i++
        }
        village.lineTo(w.toFloat(), h.toFloat())
        village.close()
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        val t = (System.nanoTime() - debut) / 1e9f

        // ciel
        p.shader = ciel; canvas.drawRect(0f, 0f, w, h, p); p.shader = null
        // aurore boréale qui ondule
        aurore(canvas, w, h * 0.36f, 0x553CF2B5, t * 0.6f, 22 * d)
        aurore(canvas, w, h * 0.42f, 0x3353B8FF, t * 0.45f + 2f, 16 * d)
        // étoiles qui scintillent
        p.color = Color.WHITE
        for (e in etoiles) {
            p.alpha = (140 + 115 * sin(t * e.vitesse + e.phase)).toInt().coerceIn(40, 255)
            canvas.drawCircle(e.x, e.y, e.rayon, p)
        }
        p.alpha = 255

        // la Terre
        val cx = w / 2f
        val cy = h * 0.635f
        val rayon = min(w * 0.29f, h * 0.215f)
        val cible = pereNoel
        val lat0: Double
        if (cible != null) {
            // on tourne doucement vers le père Noël
            var dl = cible.second - lonVue
            while (dl > 180) dl -= 360
            while (dl < -180) dl += 360
            lonVue += dl * 0.05
            lat0 = 30.0
        } else {
            lonVue = -10.0 - t * 6.0
            lat0 = 26.0
        }
        val lon0r = lonVue * PI / 180.0
        val lat0r = lat0 * PI / 180.0

        // orbite (moitié arrière avant la Terre)
        val tr = traineau
        val ang = t * 0.35f
        val ea = rayon + 34 * d; val eb = 58 * d
        val th = (-20.0 * PI / 180.0).toFloat()
        val px = ea * cos(ang); val py = eb * sin(ang)
        val ox = cx + px * cos(th) - py * sin(th)
        val oy = cy + px * sin(th) + py * cos(th)
        val devant = sin(ang) > 0
        trait.color = 0x66FFFFFF; trait.strokeWidth = 1.5f * d
        trait.pathEffect = DashPathEffect(floatArrayOf(3 * d, 7 * d), 0f)
        canvas.save(); canvas.rotate(-20f, cx, cy)
        r.set(cx - rayon - 34 * d, cy - 58 * d, cx + rayon + 34 * d, cy + 58 * d)
        canvas.drawOval(r, trait)
        canvas.restore()
        trait.pathEffect = null
        if (tr != null && cible == null && !devant) dessinerTraineau(canvas, tr, ox, oy, 0.5f, false)

        // halo
        p.shader = RadialGradient(cx, cy, rayon * 1.4f, intArrayOf(0x7360C8FF, 0x0060C8FF), floatArrayOf(0.64f, 1f), Shader.TileMode.CLAMP)
        canvas.drawCircle(cx, cy, rayon * 1.4f, p)
        // océan
        p.shader = RadialGradient(cx - rayon * 0.35f, cy - rayon * 0.4f, rayon * 1.3f,
                intArrayOf(0xFF4FC3F7.toInt(), 0xFF1565C0.toInt()), null, Shader.TileMode.CLAMP)
        canvas.drawCircle(cx, cy, rayon, p)
        p.shader = null

        // continents (projection orthographique, les points cachés ramenés sur le bord)
        canvas.save()
        tmp.reset(); tmp.addCircle(cx, cy, rayon, Path.Direction.CW); canvas.clipPath(tmp)
        val sinLat0 = sin(lat0r); val cosLat0 = cos(lat0r)
        terre.reset()
        for (poly in terres) {
            var visible = false
            var k = 0
            while (k < poly.size) {
                val lo = poly[k]; val la = poly[k + 1]
                val cosLa = cos(la)
                val cosc = sinLat0 * sin(la) + cosLat0 * cosLa * cos(lo - lon0r)
                var x = (cosLa * sin(lo - lon0r)).toFloat()
                var y = (cosLat0 * sin(la) - sinLat0 * cosLa * cos(lo - lon0r)).toFloat()
                if (cosc < 0) {
                    val n = hypot(x, y); if (n > 0) { x /= n; y /= n }
                } else visible = true
                val sx = cx + rayon * x; val sy = cy - rayon * y
                if (k == 0) terre.moveTo(sx, sy) else terre.lineTo(sx, sy)
                k += 2
            }
            terre.close()
            if (!visible) { /* entièrement derrière : on le laisse quand même, il est sur le bord */ }
        }
        // calotte de neige du pôle Nord
        tmp.reset()
        var premier = true
        var lo = -PI
        while (lo <= PI + 0.01) {
            val la = 79 * PI / 180
            val cosc = sinLat0 * sin(la) + cosLat0 * cos(la) * cos(lo - lon0r)
            var x = (cos(la) * sin(lo - lon0r)).toFloat()
            var y = (cosLat0 * sin(la) - sinLat0 * cos(la) * cos(lo - lon0r)).toFloat()
            if (cosc < 0) { val n = hypot(x, y); if (n > 0) { x /= n; y /= n } }
            val sx = cx + rayon * x; val sy = cy - rayon * y
            if (premier) { tmp.moveTo(sx, sy); premier = false } else tmp.lineTo(sx, sy)
            lo += PI / 36
        }
        tmp.close()
        p.color = 0xB3FFFFFF.toInt(); canvas.drawPath(tmp, p)
        p.color = 0xFF7ED07A.toInt()
        canvas.drawPath(terre, p)
        // côté nuit
        p.shader = LinearGradient(cx - rayon, 0f, cx + rayon, 0f, intArrayOf(0x00050F32, 0x00050F32, 0x99050F32.toInt()),
                floatArrayOf(0f, 0.6f, 1f), Shader.TileMode.CLAMP)
        canvas.drawRect(cx - rayon, cy - rayon, cx + rayon, cy + rayon, p)
        p.shader = null
        canvas.restore()

        cadeaux(canvas, cx, cy, rayon, sinLat0, cosLat0, lon0r, t)

        // le père Noël en direct : un point lumineux sur sa ville
        if (cible != null) {
            val la = cible.first * PI / 180; val lon = cible.second * PI / 180
            val cosc = sinLat0 * sin(la) + cosLat0 * cos(la) * cos(lon - lon0r)
            if (cosc > 0) {
                val sx = cx + rayon * (cos(la) * sin(lon - lon0r)).toFloat()
                val sy = cy - rayon * (cosLat0 * sin(la) - sinLat0 * cos(la) * cos(lon - lon0r)).toFloat()
                val pulse = 1f + 0.35f * sin(t * 4f)
                p.color = 0x55FFD54A; canvas.drawCircle(sx, sy, 16 * d * pulse, p)
                p.color = 0xFFFFD54A.toInt(); canvas.drawCircle(sx, sy, 6 * d, p)
                if (tr != null) dessinerTraineau(canvas, tr, sx + 40 * d, sy - 34 * d, 0.62f, false)
            }
        } else if (tr != null && devant) {
            dessinerTraineau(canvas, tr, ox, oy, 0.62f, true)
        }

        // village illuminé
        p.color = 0xFF0E1F5C.toInt(); canvas.drawPath(village, p)
        p.color = 0xFFFFE08A.toInt()
        for ((i, f) in fenetres.withIndex()) {
            p.alpha = if ((i + (t * 0.7f).toInt()) % 9 == 0) 120 else 255
            canvas.drawRect(f, p)
        }
        p.alpha = 255
        // neige au pied du village
        p.color = 0xFFE9F3FF.toInt(); canvas.drawRect(0f, h - 26 * d, w, h, p)

        if (actif) postInvalidateOnAnimation()
    }

    private fun aurore(c: Canvas, w: Float, y: Float, couleur: Int, phase: Float, amp: Float) {
        p.shader = LinearGradient(0f, y - 70 * d, 0f, y + 70 * d, intArrayOf(0x00000000, couleur, 0x00000000), null, Shader.TileMode.CLAMP)
        tmp.reset()
        tmp.moveTo(0f, y)
        var x = 0f
        while (x <= w) { tmp.lineTo(x, y + sin(x / (52 * d) + phase) * amp + sin(x / (23 * d) - phase) * amp * 0.3f); x += 8 * d }
        x = w
        while (x >= 0) { tmp.lineTo(x, y + 70 * d + sin(x / (40 * d) + phase) * amp * 0.5f); x -= 8 * d }
        tmp.close()
        c.drawPath(tmp, p)
        p.shader = null
    }

    private fun dessinerTraineau(c: Canvas, b: Bitmap, x: Float, y: Float, taille: Float, versGauche: Boolean) {
        val lw = width * taille
        val lh = lw * b.height / b.width
        m.reset()
        m.postScale(lw / b.width * (if (versGauche) -1 else 1), lh / b.height)
        m.postTranslate(if (versGauche) x + lw / 2 else x - lw / 2, y - lh / 2)
        c.drawBitmap(b, m, p)
    }

    /** Les petits cadeaux déposés sur les villes, comme sur la carte du 24 décembre. */
    private fun cadeaux(canvas: Canvas, cx: Float, cy: Float, rayon: Float, sinLat0: Double, cosLat0: Double, lon0r: Double, t: Float) {
        val n = villes.size
        if (n == 0) return
        val parSeconde = 9f
        val nb: Float
        var fondu = 1f
        if (livrees >= 0) {
            nb = livrees.coerceAtMost(n).toFloat()
        } else {
            // répétition : les cadeaux tombent ville après ville, puis on recommence
            val cycle = n / parSeconde + 5f
            val u = t % cycle
            nb = min(n.toFloat(), u * parSeconde)
            if (u > cycle - 2f) fondu = (cycle - u) / 2f
        }
        val cote = 3.6f * d
        for (i in 0 until nb.toInt()) {
            val (laD, loD) = villes[i]
            val la = laD * PI / 180; val lo = loD * PI / 180
            val cosc = sinLat0 * sin(la) + cosLat0 * cos(la) * cos(lo - lon0r)
            if (cosc <= 0.08) continue
            val sx = cx + rayon * (cos(la) * sin(lo - lon0r)).toFloat()
            val sy = cy - rayon * (cosLat0 * sin(la) - sinLat0 * cos(la) * cos(lo - lon0r)).toFloat()
            // le dernier cadeau posé rebondit
            val age = nb - i
            val echelle = if (livrees < 0 && age < 3f) 1f + 0.9f * (1f - age / 3f) else 1f
            val a = (fondu * min(1.0, cosc * 3).toFloat() * 255).toInt().coerceIn(0, 255)
            val c = cote * echelle * (0.75f + 0.25f * cosc.toFloat())
            p.color = 0xFFFFD86B.toInt(); p.alpha = a / 3
            canvas.drawCircle(sx, sy, c * 1.9f, p)
            p.color = couleursCadeaux[i % couleursCadeaux.size]; p.alpha = a
            boite.set(sx - c, sy - c, sx + c, sy + c)
            canvas.drawRoundRect(boite, c * 0.3f, c * 0.3f, p)
            p.color = 0xFFFFE08A.toInt(); p.alpha = a
            canvas.drawRect(sx - c * 0.18f, sy - c, sx + c * 0.18f, sy + c, p)
            canvas.drawRect(sx - c, sy - c * 0.18f, sx + c, sy + c * 0.18f, p)
            canvas.drawCircle(sx - c * 0.3f, sy - c * 1.1f, c * 0.32f, p)
            canvas.drawCircle(sx + c * 0.3f, sy - c * 1.1f, c * 0.32f, p)
        }
        p.alpha = 255
    }
}
