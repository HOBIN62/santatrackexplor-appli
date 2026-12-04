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
import kotlin.math.abs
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
    @Volatile private var t3d: Traineau3D? = null
    private val vF = FloatArray(3); private val vU = FloatArray(3); private val vP = FloatArray(3)

    init {
        Thread { t3d = Traineau3D.charger(context) }.start()
    }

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
    private val epingle = androidx.core.content.ContextCompat.getDrawable(context, com.google.android.apps.santatracker.R.drawable.ste_marker_pin)!!.mutate()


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

        // vol du traîneau : une orbite inclinée autour de la Terre, sans ligne tracée
        val tr = traineau
        val vol = Vol(cx, cy, rayon, t)
        if (tr != null && cible == null) dessinerVol(canvas, tr, vol, t, devant = false)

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
                if (tr != null) {
                    // il vole au-dessus de sa ville, en se balançant doucement
                    val bx = sx + 26 * d + sin(t * 0.9f) * 6 * d
                    val by = sy - 30 * d + sin(t * 2.1f) * 4 * d
                    sillage(canvas, bx + (if (t3d != null) 0.27f else 0.15f) * width, by + 4 * d, t, 1f)
                    val m3 = t3d
                    if (m3 != null) {
                        val yaw = 0.45f + sin(t * 0.6f) * 0.15f
                        vF[0] = -cos(yaw); vF[1] = 0.04f * sin(t * 2.1f); vF[2] = sin(yaw)
                        vU[0] = 0f; vU[1] = 1f; vU[2] = 0f
                        val dd = vU[0] * vF[0] + vU[1] * vF[1] + vU[2] * vF[2]
                        for (q in 0..2) vU[q] -= dd * vF[q]
                        val nu = kotlin.math.sqrt(vU[0] * vU[0] + vU[1] * vU[1] + vU[2] * vU[2])
                        for (q in 0..2) vU[q] /= nu
                        val nf = kotlin.math.sqrt(vF[0] * vF[0] + vF[1] * vF[1] + vF[2] * vF[2])
                        for (q in 0..2) vF[q] /= nf
                        m3.dessiner(canvas, bx + 0.04f * width, by - 6 * d, width * 0.50f, vF, vU, t, 1f)
                    } else dessinerTraineau(canvas, tr, bx, by, 0.36f, 1f, -1f, sin(t * 2.1f + 1f) * 3f)
                }
            }
        } else if (tr != null) {
            dessinerVol(canvas, tr, vol, t, devant = true)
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

    /** Position du traîneau sur son orbite à l'instant [t]. */
    private inner class Vol(val cx: Float, val cy: Float, val rayon: Float, t: Float) {
        fun pos(ang: Float): FloatArray {
            val ea = rayon * 1.32f; val eb = rayon * 0.42f
            val th = (-16.0 * PI / 180.0).toFloat()
            val px = ea * cos(ang); val py = eb * sin(ang)
            return floatArrayOf(cx + px * cos(th) - py * sin(th), cy + px * sin(th) + py * cos(th) - rayon * 0.08f)
        }
        val ang = t * 0.26f
    }

    /** Orbite 3D : position (repère écran, z vers nous) et direction d'avancée à l'angle [a]. */
    private fun orbite3d(v: Vol, a: Float, pos: FloatArray, dir: FloatArray?, haut: FloatArray?) {
        val ro = v.rayon * 1.32f
        val inc = 0.32f; val ci = cos(inc); val si = sin(inc)
        val roll = 0.28f; val cr = cos(roll); val sr = sin(roll)
        fun place(x: Float, y: Float, z: Float, out: FloatArray) {
            val y1 = y * ci - z * si; val z1 = y * si + z * ci
            out[0] = x * cr - y1 * sr; out[1] = x * sr + y1 * cr; out[2] = z1
        }
        place(ro * cos(a), 0f, ro * sin(a), pos)
        pos[0] += v.cx; pos[1] = v.cy - v.rayon * 0.08f - pos[1]
        if (dir != null) place(-sin(a), 0f, cos(a), dir)
        if (haut != null) place(0f, 1f, 0f, haut)
    }

    private fun dessinerVol3d(c: Canvas, m: Traineau3D, v: Vol, t: Float, devant: Boolean) {
        orbite3d(v, v.ang, vP, vF, vU)
        if ((vP[2] > 0) != devant) return
        val prof = 0.76f + 0.24f * sin(v.ang)
        val taille = width * 0.50f * prof
        val y = vP[1] + sin(t * 2.3f) * 3 * d
        // traînée d'étincelles qui part de l'arrière du traîneau
        val fx = vF[0]; val fy = -vF[1]
        val fl = kotlin.math.max(0.25f, kotlin.math.hypot(fx, fy))
        val ux = fx / fl; val uy = fy / fl
        val arriere = taille * 0.5f * kotlin.math.hypot(fx, fy)
        val rx = vP[0] - fx / fl * arriere; val ry = y - fy / fl * arriere + 0.05f * taille
        for (k in 1..16) {
            val q = 1f - k / 17f
            p.color = if (k % 3 == 0) Color.WHITE else 0xFFFFD86B.toInt()
            p.alpha = (q * 210 * prof).toInt().coerceIn(0, 255)
            c.drawCircle(rx - ux * k * 7 * d, ry - uy * k * 7 * d + sin(t * 5 + k) * 1.5f * d, (1.2f + 2.2f * q) * d * prof, p)
        }
        p.alpha = 255
        m.dessiner(c, vP[0], y, taille, vF, vU, t, if (devant) 1f else 0.85f)
    }

    private fun dessinerVol(c: Canvas, b: Bitmap, v: Vol, t: Float, devant: Boolean) {
        t3d?.let { dessinerVol3d(c, it, v, t, devant); return }
        // la traînée d'étincelles, point par point, chacun du bon côté de la Terre
        for (k in 22 downTo 1) {
            val a = v.ang - k * 0.035f
            if ((sin(a) > 0) != devant) continue
            val q = v.pos(a)
            val f = 1f - k / 23f
            val prof = 0.65f + 0.35f * sin(a)
            p.color = if (k % 3 == 0) Color.WHITE else 0xFFFFD86B.toInt()
            p.alpha = (f * 200 * prof).toInt().coerceIn(0, 255)
            c.drawCircle(q[0], q[1] + sin(t * 5 + k) * 1.5f * d, (1.2f + 2.2f * f) * d * prof, p)
        }
        p.alpha = 255
        val s = sin(v.ang)
        if ((s > 0) != devant) return
        val q = v.pos(v.ang)
        val q2 = v.pos(v.ang + 0.02f)
        // il se retourne en douceur aux extrémités (comme s'il virait)
        val sens = -s
        val largeur = Math.sqrt(abs(sens).toDouble()).toFloat() * (if (sens < 0) -1f else 1f)
        val prof = 0.72f + 0.28f * s          // plus petit quand il passe derrière
        val pente = Math.toDegrees(kotlin.math.atan2((q2[1] - q[1]).toDouble(), abs(q2[0] - q[0]).toDouble() + 1e-3)).toFloat()
        val incl = pente.coerceIn(-14f, 14f) * (if (sens < 0) -1f else 1f)
        val by = q[1] + sin(t * 2.3f) * 3 * d
        dessinerTraineau(c, b, q[0], by, 0.34f * prof, if (devant) 1f else 0.82f, largeur, incl)
    }

    /** Petite traînée derrière le traîneau quand il fait du sur-place au-dessus d'une ville. */
    private fun sillage(c: Canvas, x: Float, y: Float, t: Float, alpha: Float) {
        for (k in 1..12) {
            val f = 1f - k / 13f
            p.color = if (k % 3 == 0) Color.WHITE else 0xFFFFD86B.toInt()
            p.alpha = (f * 190 * alpha).toInt()
            c.drawCircle(x + k * 7 * d, y + sin(t * 3 + k * 0.7f) * 3 * d, (1.2f + 2f * f) * d, p)
        }
        p.alpha = 255
    }

    /** [largeur] : 1 = vers la droite, -1 = vers la gauche, entre les deux = en train de virer. */
    private fun dessinerTraineau(c: Canvas, b: Bitmap, x: Float, y: Float, taille: Float, alpha: Float, largeur: Float, angle: Float) {
        val lw = width * taille
        val lh = lw * b.height / b.width
        m.reset()
        m.postTranslate(-b.width / 2f, -b.height / 2f)
        m.postScale(lw / b.width * largeur, lh / b.height)
        m.postRotate(angle)
        m.postTranslate(x, y)
        p.alpha = (alpha * 255).toInt()
        c.drawBitmap(b, m, p)
        p.alpha = 255
    }

    /** Quelques villes marquées d'une épingle, comme sur la carte du tracker, tout le temps. */
    private fun cadeaux(canvas: Canvas, cx: Float, cy: Float, rayon: Float, sinLat0: Double, cosLat0: Double, lon0r: Double, t: Float) {
        val n = villes.size
        if (n == 0) return
        val pas = maxOf(1, n / 28)
        val haut = 17f * d; val larg = haut * 26f / 37f
        var i = pas / 2
        while (i < n) {
            val (laD, loD) = villes[i]
            i += pas
            val la = laD * PI / 180; val lo = loD * PI / 180
            val cosc = sinLat0 * sin(la) + cosLat0 * cos(la) * cos(lo - lon0r)
            if (cosc <= 0.12) continue
            val sx = cx + rayon * (cos(la) * sin(lo - lon0r)).toFloat()
            val sy = cy - rayon * (cosLat0 * sin(la) - sinLat0 * cos(la) * cos(lo - lon0r)).toFloat()
            val k = (0.7f + 0.3f * cosc.toFloat())
            epingle.alpha = (min(1.0, (cosc - 0.12) * 4).toFloat() * 255).toInt().coerceIn(0, 255)
            epingle.setBounds((sx - larg * k / 2).toInt(), (sy - haut * k).toInt(), (sx + larg * k / 2).toInt(), sy.toInt())
            epingle.draw(canvas)
        }
    }
}
