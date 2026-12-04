package com.google.android.apps.santatracker.accueil

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Le traîneau en vraie 3D : père Noël, sac, cadeau et quatre rennes au galop.
 * Modèle lisse (assets/accueil/traineau3d.bin, fait par outils/modele-traineau3d.py) :
 * positions + normales par sommet, éclairage doux interpolé (pas de facettes), rendu sur-échantillonné.
 */
class Traineau3D private constructor(
        private val base: FloatArray,      // 9 floats par triangle
        private val normB: FloatArray,     // 9 floats par triangle (normales par sommet)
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
    private var dernierRendu = -1f

    companion object {
        private const val SS = 2f   // sur-échantillonnage : bords bien lisses

        fun charger(c: Context): Traineau3D? = try {
            val octets = c.assets.open("accueil/traineau3d.bin").use { it.readBytes() }
            val b = ByteBuffer.wrap(octets).order(ByteOrder.LITTLE_ENDIAN)
            b.position(4)
            val longueur = b.float
            val nParts = b.int
            // premier passage : nombre de triangles
            var total = 0
            val debut = b.position()
            repeat(nParts) {
                b.position(b.position() + 24)
                val nt = b.int
                total += nt
                b.position(b.position() + nt * 18 * 4)
            }
            b.position(debut)
            val pos = FloatArray(total * 9); val nor = FloatArray(total * 9)
            val col = IntArray(total); val bo = FloatArray(total); val sw = FloatArray(total * 4)
            var k = 0
            repeat(nParts) {
                val cc = b.int
                val ph = b.float
                val s0 = b.float; val s1 = b.float; val s2 = b.float; val s3 = b.float
                val nt = b.int
                val fb = b.asFloatBuffer()
                fb.get(pos, k * 9, nt * 9)
                fb.get(nor, k * 9, nt * 9)
                b.position(b.position() + nt * 18 * 4)
                for (q in 0 until nt) {
                    col[k + q] = cc; bo[k + q] = ph
                    sw[(k + q) * 4] = s0; sw[(k + q) * 4 + 1] = s1; sw[(k + q) * 4 + 2] = s2; sw[(k + q) * 4 + 3] = s3
                }
                k += nt
            }
            Traineau3D(pos, nor, col, bo, sw, longueur)
        } catch (e: Exception) { null }
    }

    /**
     * Dessine le traîneau centré en ([x], [y]) sur [c].
     * [taillePx] : longueur à l'écran ; [f] : direction d'avancée (repère écran : x à droite, y en haut,
     * z vers nous) ; [u] : le haut du traîneau. L'image 3D est recalculée 30 fois par seconde,
     * sa position suit chaque image.
     */
    fun dessiner(c: Canvas, x: Float, y: Float, taillePx: Float, f: FloatArray, u: FloatArray, t: Float, alpha: Float) {
        val cote = (taillePx * 1.15f * SS).toInt().coerceIn(32, 2400)
        var img = image
        val nouvelle = img == null || img.width != cote
        if (nouvelle) {
            img?.recycle()
            img = Bitmap.createBitmap(cote, cote, Bitmap.Config.ARGB_8888)
            image = img; toile = Canvas(img)
        }
        if (nouvelle || t - dernierRendu >= 1f / 30f || t < dernierRendu) {
            dernierRendu = t
            img!!.eraseColor(Color.TRANSPARENT)
            rendre(toile!!, cote, taillePx, f, u, t)
        }
        peinture.alpha = (alpha * 255).toInt().coerceIn(0, 255)
        val demi = cote / 2f / SS
        cadre.set(x - demi, y - demi, x + demi, y + demi)
        c.drawBitmap(img!!, null, cadre, peinture)
    }

    private fun rendre(toile: Canvas, cote: Int, taillePx: Float, f: FloatArray, u: FloatArray, t: Float) {
        val ech = taillePx * SS / longueur
        val demi = cote / 2f
        val sx = f[1] * u[2] - f[2] * u[1]; val sy = f[2] * u[0] - f[0] * u[2]; val sz = f[0] * u[1] - f[1] * u[0]
        var lx = -0.35f; var ly = 0.8f; var lz = 0.5f
        val ln = sqrt(lx * lx + ly * ly + lz * lz); lx /= ln; ly /= ln; lz /= ln
        val distance = 9f
        var vis = 0
        for (i in 0 until n) {
            val o = i * 9
            val ph = swing[i * 4 + 3]
            val coucou = !ph.isNaN() && ph >= 100f
            val ang = if (ph.isNaN()) 0f else if (coucou) 0.35f * sin(t * 6f) else 0.55f * sin(t * 9f + ph)
            val ca = cos(ang); val sa = sin(ang)
            val bo = if (bob[i].isNaN()) 0f else 0.03f * sin(t * 9f + bob[i])
            val px = swing[i * 4]; val py = swing[i * 4 + 1]; val pz = swing[i * 4 + 2]
            for (v in 0 until 3) {
                var mx = base[o + v * 3]; var my = base[o + v * 3 + 1]; var mz = base[o + v * 3 + 2]
                if (ang != 0f) {
                    if (coucou) {
                        val dy = my - py; val dz = mz - pz
                        my = py + dy * ca - dz * sa; mz = pz + dy * sa + dz * ca
                    } else {
                        val dx = mx - px; val dy = my - py
                        mx = px + dx * ca - dy * sa; my = py + dx * sa + dy * ca
                    }
                }
                my += bo
                monde[o + v * 3] = f[0] * mx + u[0] * my + sx * mz
                monde[o + v * 3 + 1] = f[1] * mx + u[1] * my + sy * mz
                monde[o + v * 3 + 2] = f[2] * mx + u[2] * my + sz * mz
            }
            // faces arrière éliminées
            val ax = monde[o + 3] - monde[o]; val ay = monde[o + 4] - monde[o + 1]
            val bx = monde[o + 6] - monde[o]; val by = monde[o + 7] - monde[o + 1]
            if (ax * by - ay * bx <= 0f) continue
            val cc = couleur[i]
            val cr = Color.red(cc); val cg = Color.green(cc); val cb = Color.blue(cc)
            var z = 0f
            for (v in 0 until 3) {
                // normale du sommet, tournée comme le modèle
                var nx = normB[o + v * 3]; var ny = normB[o + v * 3 + 1]; var nz = normB[o + v * 3 + 2]
                if (ang != 0f) {
                    if (coucou) { val a1 = ny * ca - nz * sa; nz = ny * sa + nz * ca; ny = a1 }
                    else { val a1 = nx * ca - ny * sa; ny = nx * sa + ny * ca; nx = a1 }
                }
                val wx = f[0] * nx + u[0] * ny + sx * nz
                val wy = f[1] * nx + u[1] * ny + sy * nz
                val wz = f[2] * nx + u[2] * ny + sz * nz
                // lumière douce, enveloppante, et un léger reflet face à nous
                // ombrage « à la Google » : deux tons doux (clair / ombre), comme les dessins du tracker
                val d = wx * lx + wy * ly + wz * lz
                var e = ((d + 0.05f) / 0.3f).coerceIn(0f, 1f); e = e * e * (3f - 2f * e)
                val k = 0.84f + 0.16f * e + 0.05f * d.coerceAtLeast(0f)
                couleurs[i * 3 + v] = Color.rgb((cr * k).toInt().coerceAtMost(255),
                        (cg * k).toInt().coerceAtMost(255), (cb * k).toInt().coerceAtMost(255))
                val pzv = monde[o + v * 3 + 2]
                val p = distance / (distance - pzv)
                ecran[i * 6 + v * 2] = demi + ech * monde[o + v * 3] * p
                ecran[i * 6 + v * 2 + 1] = demi - ech * monde[o + v * 3 + 1] * p
                z += pzv
            }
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
    }
}
