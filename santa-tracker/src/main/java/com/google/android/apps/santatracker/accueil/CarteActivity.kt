package com.google.android.apps.santatracker.accueil

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.GestureDetector
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import androidx.core.view.WindowCompat
import com.google.android.apps.santatracker.R
import com.google.android.apps.santatracker.util.AdminClock
import java.io.File
import kotlin.math.abs

/**
 * Une carte postale du père Noël, en grand. On la touche pour la retourner : au dos, le mot
 * du père Noël, le timbre, le cachet de la ville, l'adresse de la mère Noël. On glisse pour
 * passer à la suivante, on peut la partager.
 */
class CarteActivity : AppCompatActivity() {

    companion object { const val EXTRA_ID = "carte" }

    private lateinit var liste: List<Cartes.Carte>
    private var i = 0
    private var dos = false
    private lateinit var vue: CarteVue
    private lateinit var titre: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AdminClock.init(this); Textes.init(this)
        val recues = Cartes.recues(this)
        liste = Cartes.toutes(this).filter { it.id in recues }.ifEmpty { Cartes.toutes(this).take(1) }
        i = liste.indexOfFirst { it.id == intent.getStringExtra(EXTRA_ID) }.coerceAtLeast(0)

        fun dp(v: Int) = PageNuit.dp(this, v)
        val c = PageNuit.construire(this, "", "")
        val lobster = ResourcesCompat.getFont(this, R.font.lobster)
        titre = TextView(this).apply { typeface = lobster; textSize = 30f; setTextColor(Color.WHITE); gravity = Gravity.CENTER }
        c.addView(titre)
        c.addView(TextView(this).apply {
            text = Textes.t("Touche la carte pour la retourner"); textSize = 13f; setTextColor(0xB3FFFFFF.toInt()); gravity = Gravity.CENTER
            setPadding(0, dp(2), 0, dp(14))
        })
        vue = CarteVue(this)
        val ecran = resources.displayMetrics.widthPixels - dp(32)
        c.addView(vue, LinearLayout.LayoutParams(-1, (ecran * 0.7467f).toInt()))
        vue.cameraDistance = 9000 * resources.displayMetrics.density

        val geste = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onDown(e: MotionEvent) = true
            override fun onSingleTapUp(e: MotionEvent): Boolean { retourner(); return true }
            override fun onFling(e1: MotionEvent?, e2: MotionEvent, vx: Float, vy: Float): Boolean {
                if (abs(vx) > abs(vy) && abs(vx) > 600) { aller(if (vx < 0) 1 else -1); return true }
                return false
            }
        })
        vue.setOnTouchListener { _, e -> geste.onTouchEvent(e) }

        val boutons = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        fun rond(t: String, desc: String, a: () -> Unit) = TextView(this).apply {
            text = t; textSize = 20f; setTextColor(Color.WHITE); gravity = Gravity.CENTER; contentDescription = desc
            setBackgroundResource(R.drawable.ste_rond_verre); setOnClickListener { a() }; FicheJeu.appui(this)
        }
        boutons.addView(rond("‹", Textes.t("Carte précédente")) { aller(-1) }, LinearLayout.LayoutParams(dp(52), dp(52)))
        boutons.addView(PN.bouton(this, Textes.t("Retourner"), 0xFFE53935.toInt()) { retourner() },
                LinearLayout.LayoutParams(-2, -2).apply { marginStart = dp(14); marginEnd = dp(14) })
        boutons.addView(rond("›", Textes.t("Carte suivante")) { aller(1) }, LinearLayout.LayoutParams(dp(52), dp(52)))
        c.addView(boutons, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(22) })
        c.addView(PN.bouton(this, "📤  " + Textes.t("Partager la carte"), 0x33FFFFFF) { partager() },
                LinearLayout.LayoutParams(-2, -2).apply { gravity = Gravity.CENTER_HORIZONTAL; topMargin = dp(14) })
        montrer()
    }

    private fun montrer() {
        val carte = liste[i]
        titre.text = carte.ville
        val suivante = Cartes.toutes(this).let { t -> t.getOrNull(t.indexOfFirst { it.id == carte.id } + 1) }
        vue.afficher(carte, suivante?.ville, dos)
    }

    private fun retourner() {
        vue.animate().rotationY(90f).setDuration(170).withEndAction {
            dos = !dos; montrer()
            vue.rotationY = -90f
            vue.animate().rotationY(0f).setDuration(170).start()
        }.start()
    }

    private fun aller(sens: Int) {
        if (liste.size < 2) return
        val w = vue.width.toFloat()
        vue.animate().translationX(-sens * w).alpha(0f).setDuration(160).withEndAction {
            i = (i + sens + liste.size) % liste.size; dos = false; montrer()
            vue.translationX = sens * w
            vue.animate().translationX(0f).alpha(1f).setDuration(200).start()
        }.start()
    }

    private fun partager() {
        try {
            val b = Bitmap.createBitmap(vue.width, vue.height, Bitmap.Config.ARGB_8888)
            vue.draw(Canvas(b))
            val dossier = File(cacheDir, "maj").apply { mkdirs() }
            val f = File(dossier, "carte-pere-noel.png")
            f.outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
            val uri = FileProvider.getUriForFile(this, "$packageName.maj", f)
            startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("image/png")
                    .putExtra(Intent.EXTRA_STREAM, uri)
                    .putExtra(Intent.EXTRA_TEXT, Textes.t("Une carte postale du père Noël, depuis {ville} ! 🎅", "ville" to liste[i].ville))
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), Textes.t("Partager la carte")))
        } catch (e: Exception) {
            android.widget.Toast.makeText(this, Textes.t("Impossible de partager la carte"), android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    /** Le recto (l'image) ou le verso (le mot du père Noël) d'une carte. */
    class CarteVue(val a: AppCompatActivity) : View(a) {
        private val d = resources.displayMetrics.density
        private val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        private val txt = android.text.TextPaint(Paint.ANTI_ALIAS_FLAG)
        private var image: Bitmap? = null
        private var carte: Cartes.Carte? = null
        private var suivante: String? = null
        private var dos = false
        private val timbre = try { a.assets.open("cartes/timbre.png").use { BitmapFactory.decodeStream(it) } } catch (e: Exception) { null }
        private val cachet = try { a.assets.open("cartes/postcard_postmark.png").use { BitmapFactory.decodeStream(it) } } catch (e: Exception) { null }
        private val lobster: Typeface? = ResourcesCompat.getFont(a, R.font.lobster)
        private val r = RectF(); private val src = Rect(); private val chemin = Path()

        fun afficher(c: Cartes.Carte, suiv: String?, verso: Boolean) {
            if (carte?.id != c.id) image = Cartes.image(a, c.id)
            carte = c; suivante = suiv; dos = verso
            contentDescription = if (verso) c.note else c.ville
            invalidate()
        }

        override fun onDraw(cv: Canvas) {
            val w = width.toFloat(); val h = height.toFloat()
            val rad = 10 * d
            r.set(0f, 0f, w, h)
            chemin.reset(); chemin.addRoundRect(r, rad, rad, Path.Direction.CW)
            p.color = 0x55000000; cv.drawRoundRect(2 * d, 5 * d, w, h, rad, rad, p)
            cv.save(); cv.clipPath(chemin)
            val img = image
            if (!dos) {
                if (img != null) cv.drawBitmap(img, null, r, p) else { p.color = 0xFF0B1D47.toInt(); cv.drawRect(r, p) }
            } else verso(cv, w, h, img)
            cv.restore()
        }

        private fun verso(cv: Canvas, w: Float, h: Float, img: Bitmap?) {
            val c = carte ?: return
            p.color = 0xFFFBF5E6.toInt(); cv.drawRect(0f, 0f, w, h, p)
            // trait de séparation
            p.color = 0x553E2723; p.strokeWidth = 1.2f * d
            cv.drawLine(w * 0.53f, h * 0.08f, w * 0.53f, h * 0.92f, p)
            // le mot du père Noël (moitié gauche)
            val marge = w * 0.05f; val largeur = (w * 0.53f - marge * 1.6f).toInt()
            var taille = 13.5f * d
            val texte = c.note + (suivante?.let { "\n\n" + Textes.t("Prochaine étape : {ville} !", "ville" to it) } ?: "")
            txt.color = 0xFF3E2723.toInt(); txt.typeface = Typeface.create(Typeface.SERIF, Typeface.ITALIC)
            var mise: android.text.StaticLayout
            while (true) {
                txt.textSize = taille
                mise = android.text.StaticLayout.Builder.obtain(texte, 0, texte.length, txt, largeur).setLineSpacing(0f, 1.12f).build()
                if (mise.height <= h * 0.68f || taille < 7 * d) break
                taille -= 0.5f * d
            }
            cv.save(); cv.translate(marge, h * 0.08f); mise.draw(cv); cv.restore()
            txt.typeface = lobster; txt.textSize = 20 * d; txt.color = 0xFFC62828.toInt()
            cv.drawText(Textes.t("Le père Noël"), marge, h * 0.9f, txt)
            // timbre (avec un morceau de la carte dedans)
            val tw = w * 0.15f; val th = tw * 1.2f
            val tx = w - tw - w * 0.04f; val ty = h * 0.06f
            timbre?.let { r.set(tx, ty, tx + tw, ty + th); cv.drawBitmap(it, null, r, p) }
            if (img != null) {
                src.set((img.width * 0.0f).toInt(), (img.height * 0.08f).toInt(), (img.width * 0.3f).toInt(), (img.height * 0.44f).toInt())
                r.set(tx + tw * 0.17f, ty + th * 0.15f, tx + tw * 0.83f, ty + th * 0.85f)
                cv.drawBitmap(img, src, r, p)
            }
            // cachet de la ville par-dessus le timbre
            cachet?.let {
                val cw = w * 0.36f; val ch = cw * it.height / it.width
                val cx = tx + tw * 0.35f - cw; val cy = ty + th * 0.55f
                p.alpha = 190; r.set(cx, cy, cx + cw, cy + ch); cv.drawBitmap(it, null, r, p); p.alpha = 255
                // la ville et la date au centre du rond
                val rx = cx + cw * 0.708f; val ry = cy + ch * 0.503f
                txt.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD); txt.color = 0xCC3E2723.toInt()
                txt.textAlign = Paint.Align.CENTER
                txt.textSize = ch * 0.12f
                val nom = c.ville.uppercase()
                while (txt.measureText(nom) > cw * 0.42f && txt.textSize > 5 * d) txt.textSize -= 0.5f * d
                cv.drawText(nom, rx, ry - ch * 0.02f, txt)
                txt.textSize = ch * 0.1f
                cv.drawText(Textes.t("24 décembre").uppercase(), rx, ry + ch * 0.12f, txt)
                txt.textAlign = Paint.Align.LEFT
            }
            // adresse de la mère Noël
            txt.typeface = Typeface.create(Typeface.SERIF, Typeface.ITALIC); txt.color = 0xFF3E2723.toInt(); txt.textSize = 14 * d
            val ax = w * 0.58f
            val lignes = listOf(Textes.t("Mère Noël"), Textes.t("123 rue des Lutins"), Textes.t("Pôle Nord, 88888"))
            lignes.forEachIndexed { k, l ->
                val y = h * (0.6f + k * 0.12f)
                p.color = 0x443E2723; cv.drawLine(ax, y + 5 * d, w * 0.95f, y + 5 * d, p)
                cv.drawText(l, ax + 4 * d, y, txt)
            }
        }
    }
}
