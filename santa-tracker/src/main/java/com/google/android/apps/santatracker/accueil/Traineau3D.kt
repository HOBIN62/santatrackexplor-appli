package com.google.android.apps.santatracker.accueil

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import org.json.JSONObject
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Le traîneau en vraie 3D : père Noël, sac, cadeaux et quatre rennes au galop,
 * modèle en triangles (assets/accueil/traineau3d.json, fait par outils/modele-traineau3d.py),
 * dessiné à la main : rotation, lumière, tri des faces, puis rendu sur-échantillonné.
 */
class Traineau3D private constructor(
        private val base: FloatArray,      // 9 floats par triangle (repère du modèle)
        private val couleur: IntArray,     // couleur par triangle
        private val bob: FloatArray,       // phase de balancement (NaN = aucun)
        private val swing: FloatArray,     // pivot x,y,z + phase (NaN = aucun), 4 par triangle
        val longueur: Float
) {
    private val n = couleur.size
    private val monde = FloatArray(n * 9)
    private val ecran = FloatArray(n * 6)
    private val couleurs = IntArray(n * 3)
    private val cles = LongArray(n)
    private val sommets = FloatArray(n * 6)
    private val teintes = IntArray(n * 3)
    private val peinture = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
    private val pTri = Paint()
    private var image: Bitmap? = null
    private var toile: Canvas? = null
    private val cadre = RectF()

    companion object {
        private const val SS = 2f   // sur-échantillonnage (bords lisses)

        fun charger(c: Context): Traineau3D? = try {
            val j = JSONObject(c.assets.open("accueil/traineau3d.json").bufferedReader().use { it.readText() })
            val parts = j.getJSONArray("parts")
            var total = 0
            for (i in 0 until parts.length()) total += parts.getJSONObject(i).getJSONArray("t").length() / 9
            val base = FloatArray(total * 9); val col = IntArray(total)
            val bob = FloatArray(total); val sw = FloatArray(total * 4)
            var k = 0
            for (i in 0 until parts.length()) {
                val p = parts.getJSONObject(i)
                val t = p.getJSONArray("t")
                val cc = Color.parseColor(p.getString("c"))
                val b = if (p.isNull("bob")) Float.NaN else p.getDouble("bob").toFloat()
                val s = if (p.isNull("swing")) null else p.getJSONArray("swing")
                for (q in 0 until t.length() / 9) {
                    for (m in 0 until 9) base[k * 9 + m] = t.getDouble(q * 9 + m).toFloat()
                    col[k] = cc; bob[k] = b
                    for (m in 0 until 4) sw[k * 4 + m] = if (s == null) Float.NaN else s.getDouble(m).toFloat()
                    k++
                }
            }
            Traineau3D(base, col, bob, sw, j.getJSONArray("taille").getDouble(0).toFloat())
        } catch (e: Exception) { null }
    }

    /**
     * Dessine le traîneau centré en ([x], [y]) sur [c].
     * [taillePx] : longueur à l'écran du traîneau et des rennes ; [f] : direction d'avancée (repère écran :
     * x à droite, y en haut, z vers nous) ; [u] : le haut du traîneau.
     */
    fun dessiner(c: Canvas, x: Float, y: Float, taillePx: Float, f: FloatArray, u: FloatArray, t: Float, alpha: Float) {
        val cote = (taillePx * 1.15f * SS).toInt().coerceIn(32, 2400)
        var img = image
        if (img == null || img.width != cote) {
            img?.recycle()
            img = Bitmap.createBitmap(cote, cote, Bitmap.Config.ARGB_8888)
            image = img; toile = Canvas(img)
        } else img.eraseColor(Color.TRANSPARENT)
        val toile = toile!!
        val ech = taillePx * SS / longueur
        val demi = cote / 2f
        // repère : colonnes F, U, F×U
        val sx = f[1] * u[2] - f[2] * u[1]; val sy = f[2] * u[0] - f[0] * u[2]; val sz = f[0] * u[1] - f[1] * u[0]
        val lx = -0.35f; val ly = 0.8f; val lz = 0.5f; val ln = sqrt(lx * lx + ly * ly + lz * lz)
        val distance = 9f
        var vis = 0
        for (i in 0 until n) {
            var visible = true
            val o = i * 9
            val ph = swing[i * 4 + 3]
            val coucou = !ph.isNaN() && ph >= 100f        // le bras qui fait coucou
            val ang = if (ph.isNaN()) 0f else if (coucou) 0.35f * sin(t * 6f) else 0.55f * sin(t * 9f + ph)
            val ca = cos(ang); val sa = sin(ang)
            val bo = if (bob[i].isNaN()) 0f else 0.03f * sin(t * 9f + bob[i])
            for (v in 0 until 3) {
                var mx = base[o + v * 3]; var my = base[o + v * 3 + 1]; val mz = base[o + v * 3 + 2]
                var mz2 = mz
                if (ang != 0f) {
                    val px = swing[i * 4]; val py = swing[i * 4 + 1]; val pz = swing[i * 4 + 2]
                    if (coucou) {
                        val dy = my - py; val dz = mz - pz
                        my = py + dy * ca - dz * sa; mz2 = pz + dy * sa + dz * ca
                    } else {
                        val dx = mx - px; val dy = my - py
                        mx = px + dx * ca - dy * sa; my = py + dx * sa + dy * ca
                    }
                }
                my += bo
                monde[o + v * 3] = f[0] * mx + u[0] * my + sx * mz2
                monde[o + v * 3 + 1] = f[1] * mx + u[1] * my + sy * mz2
                monde[o + v * 3 + 2] = f[2] * mx + u[2] * my + sz * mz2
            }
            // normale (repère écran), faces arrière éliminées
            val ax = monde[o + 3] - monde[o]; val ay = monde[o + 4] - monde[o + 1]; val az = monde[o + 5] - monde[o + 2]
            val bx = monde[o + 6] - monde[o]; val by = monde[o + 7] - monde[o + 1]; val bz = monde[o + 8] - monde[o + 2]
            var nx = ay * bz - az * by; var ny = az * bx - ax * bz; var nz = ax * by - ay * bx
            val nn = sqrt(nx * nx + ny * ny + nz * nz)
            if (nn < 1e-9f || nz <= 0f) visible = false
            if (!visible) continue
            nx /= nn; ny /= nn; nz /= nn
            val diff = ((nx * lx + ny * ly + nz * lz) / ln).coerceAtLeast(0f)
            var spec = nz * nz; spec *= spec; spec *= spec
            val k = 0.58f + 0.42f * diff + 0.12f * spec
            val cc = couleur[i]
            val col = Color.rgb((Color.red(cc) * k).toInt().coerceAtMost(255),
                    (Color.green(cc) * k).toInt().coerceAtMost(255), (Color.blue(cc) * k).toInt().coerceAtMost(255))
            var z = 0f
            for (v in 0 until 3) {
                val wz = monde[o + v * 3 + 2]
                val p = distance / (distance - wz)
                ecran[i * 6 + v * 2] = demi + ech * monde[o + v * 3] * p
                ecran[i * 6 + v * 2 + 1] = demi - ech * monde[o + v * 3 + 1] * p
                couleurs[i * 3 + v] = col
                z += wz
            }
            // clé de tri : profondeur (croissante = du fond vers l'avant) puis numéro du triangle
            val bits = java.lang.Float.floatToIntBits(z)
            val zi = bits xor ((bits shr 31) and 0x7FFFFFFF)
            cles[vis++] = (zi.toLong() shl 32) or i.toLong()
        }
        java.util.Arrays.sort(cles, 0, vis)
        for (q in 0 until vis) {
            val i = (cles[q] and 0xFFFFFFFFL).toInt()
            System.arraycopy(ecran, i * 6, sommets, q * 6, 6)
            System.arraycopy(couleurs, i * 3, teintes, q * 3, 3)
        }
        toile.drawVertices(Canvas.VertexMode.TRIANGLES, vis * 6, sommets, 0, null, 0, teintes, 0, null, 0, 0, pTri)
        peinture.alpha = (alpha * 255).toInt().coerceIn(0, 255)
        cadre.set(x - demi / SS, y - demi / SS, x + demi / SS, y + demi / SS)
        c.drawBitmap(img, null, cadre, peinture)
    }
}
