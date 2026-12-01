package com.google.android.apps.santatracker.accueil

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import androidx.core.content.res.ResourcesCompat
import com.airbnb.lottie.LottieAnimationView
import com.airbnb.lottie.LottieDrawable
import com.google.android.apps.santatracker.R
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

/**
 * SantaTrackExplor : le village, dessiné par l'appli.
 * Un chemin enneigé descend de l'atelier du père Noël ; chaque maison est un jeu et son
 * personnage (dessin animé de Google) attend devant la porte.
 */
class VillageView(context: Context, private val surJeu: (Catalogue.Jeu) -> Unit) : FrameLayout(context) {

    private sealed class Element(var y: Float = 0f, var h: Float = 0f)
    private class Panneau(val texte: String) : Element()
    private class Maison(val jeu: Catalogue.Jeu, val gauche: Boolean, val graine: Int) : Element() {
        val corps = RectF()
        val zone = RectF()
        var anim: LottieAnimationView? = null
        var etiquette: StaticLayout? = null
    }

    private val d = resources.displayMetrics.density
    private val lobster: Typeface? = ResourcesCompat.getFont(context, R.font.lobster)
    private val elements = ArrayList<Element>()
    private val maisons = ArrayList<Maison>()

    /** Hauteur du ciel et de l'atelier en haut. */
    val hautEntete = 660 * d
    private val hautMaison = 262 * d
    private val hautPanneau = 128 * d
    private val hautFin = 330 * d

    /** Vrai le 24 décembre pendant la tournée : le traîneau n'est plus garé. */
    var traineauParti = false
        set(v) { if (field != v) { field = v; invalidate() } }

    private val traineau: Bitmap? = BitmapFactory.decodeResource(resources, R.drawable.g_traineau)

    // Peintures
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val trait = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
    private val texte = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = lobster; color = 0xFF1B1F3B.toInt() }
    private val petit = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.DEFAULT_BOLD; color = 0xFF1B1F3B.toInt() }
    private val chemin = Path()
    private val tmp = Path()
    private val r = RectF()

    private val detecteur = GestureDetector(context, object : GestureDetector.SimpleOnGestureListener() {
        override fun onDown(e: MotionEvent) = true
        override fun onSingleTapUp(e: MotionEvent): Boolean {
            val m = maisons.firstOrNull { it.zone.contains(e.x, e.y) } ?: return false
            m.anim?.playAnimation()
            surJeu(m.jeu)
            return true
        }
    })

    init {
        setWillNotDraw(false)
        clipChildren = false
    }

    fun remplir(sections: List<Pair<String, List<Catalogue.Jeu>>>) {
        elements.clear(); maisons.clear(); removeAllViews()
        var k = 0
        for ((titre, jeux) in sections) {
            elements.add(Panneau(titre))
            for (j in jeux) {
                val m = Maison(j, k % 2 == 0, k * 7919 + 13)
                elements.add(m); maisons.add(m); k++
                if (!(j is Catalogue.Web && j.scene == "elfexpress")) {
                    val a = LottieAnimationView(context)
                    a.setAnimation(Catalogue.cheminCarte(j))
                    a.repeatMode = LottieDrawable.REVERSE
                    a.repeatCount = 1
                    a.isClickable = false
                    a.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                    addView(a)
                    m.anim = a
                }
            }
        }
        requestLayout()
    }

    /** Joue l'animation des personnages visibles entre haut et bas (en pixels de la vue). */
    fun animerVisibles(haut: Int, bas: Int) {
        var delai = 0L
        for (m in maisons) {
            val a = m.anim ?: continue
            if (m.y + m.h > haut && m.y < bas && !a.isAnimating) {
                a.postDelayed({ a.playAnimation() }, delai); delai += 160
            }
        }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = MeasureSpec.getSize(widthMeasureSpec).toFloat()
        var y = hautEntete
        for (e in elements) {
            e.y = y
            e.h = if (e is Panneau) hautPanneau else hautMaison
            y += e.h
        }
        val total = (y + hautFin).toInt()
        // taille des personnages
        val lp = (min(w * 0.36f, 170 * d)).toInt()
        for (m in maisons) m.anim?.measure(MeasureSpec.makeMeasureSpec(lp, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec((lp * 0.78f).toInt(), MeasureSpec.EXACTLY))
        for (i in 0 until childCount) {
            val c = getChildAt(i)
            if (c !is LottieAnimationView) measureChild(c, widthMeasureSpec, MeasureSpec.makeMeasureSpec(total, MeasureSpec.AT_MOST))
        }
        setMeasuredDimension(w.toInt(), total)
        calculer(w)
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        // les vues ajoutées par l'activité (titre, compte à rebours, liens) gardent leur placement
        for (i in 0 until childCount) {
            val c = getChildAt(i)
            if (c is LottieAnimationView) continue
            val lp = c.layoutParams as LayoutParams
            val x = lp.leftMargin
            val g = if (lp.gravity == -1) 0 else lp.gravity
            val yy = if ((g and android.view.Gravity.VERTICAL_GRAVITY_MASK) == android.view.Gravity.BOTTOM)
                (bottom - top) - lp.bottomMargin - c.measuredHeight else lp.topMargin
            val xx = if ((g and android.view.Gravity.HORIZONTAL_GRAVITY_MASK) == android.view.Gravity.CENTER_HORIZONTAL)
                ((right - left) - c.measuredWidth) / 2 else x
            c.layout(xx, yy, xx + c.measuredWidth, yy + c.measuredHeight)
        }
        for (m in maisons) {
            val a = m.anim ?: continue
            val aw = a.measuredWidth; val ah = a.measuredHeight
            val cx = if (m.gauche) m.corps.right - aw * 0.10f else m.corps.left + aw * 0.10f
            val bas = m.corps.bottom + 6 * d
            a.layout((cx - aw / 2).toInt(), (bas - ah).toInt(), (cx + aw / 2).toInt(), bas.toInt())
        }
    }

    /** Place les maisons, leurs zones de toucher et le chemin. */
    private fun calculer(w: Float) {
        val lm = min(w * 0.42f, 210 * d)
        val hm = lm * 0.78f
        texte.textSize = 17 * d
        for (m in maisons) {
            val cx = if (m.gauche) w * 0.27f else w * 0.73f
            val base = m.y + m.h * 0.58f
            m.corps.set(cx - lm / 2, base - hm, cx + lm / 2, base)
            m.etiquette = StaticLayout.Builder.obtain(m.jeu.titre, 0, m.jeu.titre.length, texte, (w * 0.46f).toInt())
                    .setAlignment(Layout.Alignment.ALIGN_CENTER).setMaxLines(2).build()
            val l = m.etiquette!!
            val lw = (w * 0.46f)
            val cxl = if (m.gauche) max(cx, lw / 2 + 10 * d) else min(cx, w - lw / 2 - 10 * d)
            m.zone.set(min(m.corps.left, cxl - lw / 2) - 8 * d, m.corps.top - 50 * d,
                    max(m.corps.right, cxl - lw / 2 + lw) + 8 * d, base + 30 * d + l.height)
            // personnage : la zone s'étend vers le chemin
            if (m.gauche) m.zone.right = max(m.zone.right, m.corps.right + w * 0.2f)
            else m.zone.left = min(m.zone.left, m.corps.left - w * 0.2f)
        }
        // chemin : de la porte de l'atelier, il serpente du côté opposé aux maisons
        val pts = ArrayList<Pair<Float, Float>>()
        pts.add(w * 0.5f to hautEntete - 40 * d)
        for (e in elements) {
            val x = when (e) {
                is Panneau -> w * 0.5f
                is Maison -> if (e.gauche) w * 0.72f else w * 0.28f
            }
            pts.add(x to e.y + e.h * 0.62f)
        }
        val fin = (elements.lastOrNull()?.let { it.y + it.h } ?: hautEntete) + hautFin * 0.45f
        pts.add(w * 0.5f to fin)
        chemin.reset()
        chemin.moveTo(pts[0].first, pts[0].second)
        for (i in 1 until pts.size) {
            val (x0, y0) = pts[i - 1]; val (x1, y1) = pts[i]
            val my = (y0 + y1) / 2
            chemin.cubicTo(x0, my, x1, my, x1, y1)
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean = detecteur.onTouchEvent(event) || super.onTouchEvent(event)

    /* =================== Dessin =================== */

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        dessinerCiel(canvas, w)
        // neige du sol
        p.shader = null
        p.color = 0xFFF6FAFF.toInt()
        canvas.drawRect(0f, hautEntete - 120 * d, w, h, p)
        ondulations(canvas, w)
        dessinerAtelier(canvas, w)
        // chemin
        trait.shader = null
        trait.color = 0xFFC9DCEE.toInt(); trait.strokeWidth = 74 * d; canvas.drawPath(chemin, trait)
        trait.color = 0xFFE4EEF8.toInt(); trait.strokeWidth = 60 * d; canvas.drawPath(chemin, trait)
        trait.color = 0xFFD3E3F2.toInt(); trait.strokeWidth = 3 * d
        trait.pathEffect = android.graphics.DashPathEffect(floatArrayOf(2 * d, 22 * d), 0f)
        canvas.drawPath(chemin, trait)
        trait.pathEffect = null

        for (e in elements) {
            if (canvas.quickReject(0f, e.y - 80 * d, w, e.y + e.h + 40 * d)) continue
            when (e) {
                is Panneau -> dessinerPanneau(canvas, w, e)
                is Maison -> {
                    decorer(canvas, w, e)
                    dessinerMaison(canvas, e)
                }
            }
        }
        dessinerFin(canvas, w, h)
    }

    private fun dessinerCiel(c: Canvas, w: Float) {
        val horizon = hautEntete - 150 * d
        p.shader = LinearGradient(0f, 0f, 0f, horizon, intArrayOf(0xFF16307A.toInt(), 0xFF2F63C9.toInt(), 0xFF8EC3F3.toInt()),
                floatArrayOf(0f, .55f, 1f), Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, w, horizon + 40 * d, p)
        p.shader = null
        // étoiles
        val rnd = Random(24)
        p.color = Color.WHITE
        repeat(60) {
            val x = rnd.nextFloat() * w; val y = rnd.nextFloat() * horizon * 0.7f
            p.alpha = 90 + rnd.nextInt(165)
            c.drawCircle(x, y, (0.8f + rnd.nextFloat() * 1.6f) * d, p)
        }
        p.alpha = 255
        // lune
        p.color = 0xFFFFF4C9.toInt(); c.drawCircle(w * 0.82f, 120 * d, 30 * d, p)
        p.color = 0x33FFF4C9; c.drawCircle(w * 0.82f, 120 * d, 46 * d, p)
        // montagnes
        montagne(c, w, horizon, 0xFFBCD4EF.toInt(), floatArrayOf(-.1f, .18f, .36f, .58f, .8f, 1.1f), floatArrayOf(0f, 120f, 40f, 140f, 60f, 0f))
        montagne(c, w, horizon + 30 * d, 0xFFD9E8F8.toInt(), floatArrayOf(-.1f, .1f, .3f, .5f, .74f, .95f, 1.1f), floatArrayOf(0f, 70f, 20f, 95f, 30f, 80f, 0f))
    }

    private fun montagne(c: Canvas, w: Float, base: Float, coul: Int, xs: FloatArray, hs: FloatArray) {
        tmp.reset(); tmp.moveTo(-10f, base + 60 * d)
        for (i in xs.indices) tmp.lineTo(xs[i] * w, base - hs[i] * d)
        tmp.lineTo(w + 10, base + 60 * d); tmp.close()
        p.color = coul; c.drawPath(tmp, p)
        // neige au sommet
        p.color = Color.WHITE
        for (i in 1 until xs.size - 1) {
            if (hs[i] < hs[i - 1] || hs[i] < hs[i + 1]) continue
            val x = xs[i] * w; val y = base - hs[i] * d
            tmp.reset(); tmp.moveTo(x, y)
            tmp.lineTo(x - 22 * d, y + 26 * d); tmp.lineTo(x - 8 * d, y + 20 * d); tmp.lineTo(x, y + 28 * d)
            tmp.lineTo(x + 9 * d, y + 20 * d); tmp.lineTo(x + 22 * d, y + 26 * d); tmp.close()
            c.drawPath(tmp, p)
        }
    }

    private fun ondulations(c: Canvas, w: Float) {
        // bord de neige ondulé sous l'horizon
        val y = hautEntete - 120 * d
        tmp.reset(); tmp.moveTo(0f, y + 20 * d)
        var x = 0f; var i = 0
        while (x <= w + 60 * d) {
            tmp.quadTo(x + 30 * d, y + (if (i % 2 == 0) -6 else 10) * d, x + 60 * d, y + 4 * d)
            x += 60 * d; i++
        }
        tmp.lineTo(w, y + 60 * d); tmp.lineTo(0f, y + 60 * d); tmp.close()
        p.color = 0xFFF6FAFF.toInt(); c.drawPath(tmp, p)
    }

    /** L'atelier du père Noël, en haut du chemin. */
    private fun dessinerAtelier(c: Canvas, w: Float) {
        val cx = w * 0.5f
        val base = hautEntete - 40 * d
        val lw = min(w * 0.62f, 300 * d)
        val hw = lw * 0.55f
        // ombre
        p.color = 0xFFDCE8F4.toInt(); r.set(cx - lw * 0.62f, base - 10 * d, cx + lw * 0.62f, base + 16 * d); c.drawOval(r, p)
        // murs
        p.color = 0xFFD7363E.toInt(); r.set(cx - lw / 2, base - hw, cx + lw / 2, base); c.drawRoundRect(r, 8 * d, 8 * d, p)
        p.color = 0xFFB72A32.toInt(); r.set(cx - lw / 2, base - 14 * d, cx + lw / 2, base); c.drawRect(r, p)
        // toit
        val toitH = hw * 0.62f
        tmp.reset(); tmp.moveTo(cx - lw / 2 - 18 * d, base - hw + 4 * d); tmp.lineTo(cx, base - hw - toitH); tmp.lineTo(cx + lw / 2 + 18 * d, base - hw + 4 * d); tmp.close()
        p.color = 0xFF7A3B2A.toInt(); c.drawPath(tmp, p)
        neigeToit(c, cx, base - hw - toitH, lw + 36 * d, toitH, 0)
        // étoile dorée
        etoile(c, cx, base - hw - toitH - 16 * d, 18 * d, 0xFFFFCD2E.toInt())
        // porte et couronne
        p.color = 0xFF6B3A1E.toInt(); r.set(cx - 30 * d, base - 74 * d, cx + 30 * d, base); c.drawRoundRect(r, 30 * d, 30 * d, p)
        r.set(cx - 30 * d, base - 44 * d, cx + 30 * d, base); c.drawRect(r, p)
        p.color = 0xFFFFCD2E.toInt(); c.drawCircle(cx + 18 * d, base - 36 * d, 3.5f * d, p)
        trait.color = 0xFF2E9E5A.toInt(); trait.strokeWidth = 7 * d; c.drawCircle(cx, base - 54 * d, 12 * d, trait)
        p.color = 0xFFE53950.toInt(); c.drawCircle(cx, base - 42 * d, 4 * d, p)
        // fenêtres
        fenetre(c, cx - lw * 0.32f, base - hw * 0.6f, 34 * d)
        fenetre(c, cx + lw * 0.32f, base - hw * 0.6f, 34 * d)
        // enseigne
        val enseigne = "Atelier du père Noël"
        texte.textSize = 16 * d
        val tw = texte.measureText(enseigne) + 26 * d
        val ey = base - hw - 8 * d
        p.color = 0xFFB5763A.toInt(); r.set(cx - tw / 2, ey - 30 * d, cx + tw / 2, ey); c.drawRoundRect(r, 8 * d, 8 * d, p)
        texte.color = Color.WHITE
        c.drawText(enseigne, cx - texte.measureText(enseigne) / 2, ey - 9 * d, texte)
        texte.color = 0xFF1B1F3B.toInt()
        // sucre d'orge du pôle Nord
        poteau(c, cx - lw / 2 - 34 * d, base, 110 * d)
        // traîneau de Google garé (il part le 24 !)
        val t = traineau
        if (t != null && !traineauParti) {
            val tw2 = min(w * 0.3f, 150 * d); val th = tw2 * t.height / t.width
            r.set(cx + lw / 2 + 4 * d, base - th + 6 * d, cx + lw / 2 + 4 * d + tw2, base + 6 * d)
            if (r.right > w - 4 * d) r.offset(w - 4 * d - r.right, 0f)
            c.drawBitmap(t, null, r, p)
        }
    }

    private fun poteau(c: Canvas, x: Float, base: Float, haut: Float) {
        p.color = Color.WHITE; r.set(x - 7 * d, base - haut, x + 7 * d, base); c.drawRoundRect(r, 7 * d, 7 * d, p)
        c.save(); c.clipRect(r)
        p.color = 0xFFE53950.toInt(); trait.color = 0xFFE53950.toInt(); trait.strokeWidth = 6 * d
        var y = base - haut
        while (y < base + 20 * d) { c.drawLine(x - 10 * d, y + 12 * d, x + 10 * d, y, trait); y += 18 * d }
        c.restore()
        p.color = 0xFFFFCD2E.toInt(); c.drawCircle(x, base - haut, 9 * d, p)
    }

    private fun etoile(c: Canvas, cx: Float, cy: Float, rr: Float, coul: Int) {
        tmp.reset()
        for (i in 0 until 10) {
            val a = -Math.PI / 2 + i * Math.PI / 5
            val rad = if (i % 2 == 0) rr else rr * 0.45f
            val x = cx + (rad * Math.cos(a)).toFloat(); val y = cy + (rad * Math.sin(a)).toFloat()
            if (i == 0) tmp.moveTo(x, y) else tmp.lineTo(x, y)
        }
        tmp.close(); p.color = coul; c.drawPath(tmp, p)
    }

    private fun fenetre(c: Canvas, cx: Float, cy: Float, t: Float) {
        p.color = 0x55FFE7A0; c.drawCircle(cx, cy, t * 0.95f, p)
        p.color = 0xFFFFE08A.toInt(); r.set(cx - t / 2, cy - t / 2, cx + t / 2, cy + t / 2); c.drawRoundRect(r, 5 * d, 5 * d, p)
        trait.color = 0xFF8A5530.toInt(); trait.strokeWidth = 3 * d
        c.drawRoundRect(r, 5 * d, 5 * d, trait)
        c.drawLine(cx, cy - t / 2, cx, cy + t / 2, trait); c.drawLine(cx - t / 2, cy, cx + t / 2, cy, trait)
    }

    /** Neige sur un toit triangulaire : un chapeau en haut et un bourrelet au bord. */
    private fun neigeToit(c: Canvas, cx: Float, sommet: Float, larg: Float, haut: Float, graine: Int) {
        p.color = Color.WHITE
        val f = 0.40f
        val yb = sommet + haut * f
        val dx = larg / 2 * f
        tmp.reset(); tmp.moveTo(cx, sommet - 3 * d); tmp.lineTo(cx + dx + 2 * d, yb)
        val n = 4
        for (i in 1..n) {
            val x0 = cx + dx - (2 * dx) * (i - 1) / n
            val x1 = cx + dx - (2 * dx) * i / n
            tmp.quadTo((x0 + x1) / 2, yb + (if ((i + graine) % 2 == 0) 9 else 5) * d, x1, yb)
        }
        tmp.lineTo(cx - dx - 2 * d, yb); tmp.close()
        c.drawPath(tmp, p)
        // bourrelet de neige au bord du toit, avec des gouttes
        val yBord = sommet + haut
        r.set(cx - larg / 2, yBord - 7 * d, cx + larg / 2, yBord + 3 * d)
        c.drawRoundRect(r, 5 * d, 5 * d, p)
        val rnd = Random(graine)
        var x = cx - larg / 2 + 12 * d
        while (x < cx + larg / 2 - 10 * d) {
            r.set(x - 3.5f * d, yBord, x + 3.5f * d, yBord + (5 + rnd.nextInt(7)) * d)
            c.drawRoundRect(r, 3.5f * d, 3.5f * d, p)
            x += 16 * d + rnd.nextInt(10) * d
        }
    }

    /** Une maison de jeu : chaque maison a sa couleur, son toit et ses détails. */
    private fun dessinerMaison(c: Canvas, m: Maison) {
        val b = m.corps
        val rnd = Random(m.graine)
        val lw = b.width(); val hw = b.height()
        val cx = b.centerX()
        val coul = m.jeu.couleur
        val sombre = assombrir(coul, 0.78f)
        // ombre au sol
        p.color = 0xFFDCE8F4.toInt(); r.set(b.left - 18 * d, b.bottom - 10 * d, b.right + 18 * d, b.bottom + 14 * d); c.drawOval(r, p)
        // cheminée et fumée
        val chx = if (rnd.nextBoolean()) b.left + lw * 0.22f else b.right - lw * 0.22f
        p.color = 0xFFA0523A.toInt(); r.set(chx - 10 * d, b.top - hw * 0.62f, chx + 10 * d, b.top); c.drawRect(r, p)
        p.color = Color.WHITE; r.set(chx - 13 * d, b.top - hw * 0.66f, chx + 13 * d, b.top - hw * 0.58f); c.drawRoundRect(r, 4 * d, 4 * d, p)
        p.color = 0xCCFFFFFF.toInt()
        c.drawCircle(chx + 6 * d, b.top - hw * 0.76f, 7 * d, p)
        c.drawCircle(chx + 14 * d, b.top - hw * 0.88f, 9 * d, p)
        c.drawCircle(chx + 24 * d, b.top - hw * 1.02f, 11 * d, p)
        // murs
        p.color = coul; c.drawRoundRect(b, 8 * d, 8 * d, p)
        p.color = sombre; r.set(b.left, b.bottom - 10 * d, b.right, b.bottom); c.drawRect(r, p)
        // planches / motif selon la maison
        when (rnd.nextInt(3)) {
            0 -> { trait.color = 0x22000000; trait.strokeWidth = 2 * d; var y = b.top + 14 * d; while (y < b.bottom - 12 * d) { c.drawLine(b.left + 4 * d, y, b.right - 4 * d, y, trait); y += 14 * d } }
            1 -> { p.color = 0x22FFFFFF; var x = b.left + 10 * d; while (x < b.right - 6 * d) { r.set(x, b.top + 6 * d, x + 8 * d, b.bottom - 12 * d); c.drawRoundRect(r, 4 * d, 4 * d, p); x += 22 * d } }
            else -> {}
        }
        // toit (couleur qui change)
        val toits = intArrayOf(0xFF7A3B2A.toInt(), 0xFF2E5AA8.toInt(), 0xFF2E7D4F.toInt(), 0xFF8C2F55.toInt(), 0xFF4B3B8C.toInt())
        val toitH = hw * 0.58f
        tmp.reset(); tmp.moveTo(b.left - 14 * d, b.top + 6 * d); tmp.lineTo(cx, b.top - toitH); tmp.lineTo(b.right + 14 * d, b.top + 6 * d); tmp.close()
        p.color = toits[rnd.nextInt(toits.size)]; c.drawPath(tmp, p)
        neigeToit(c, cx, b.top - toitH, lw + 28 * d, toitH + 6 * d, m.graine)
        // guirlande lumineuse sous le toit
        val couleursL = intArrayOf(0xFFFF3B3B.toInt(), 0xFFFFCD2E.toInt(), 0xFF32C46B.toInt(), 0xFF3D9BFF.toInt())
        var i = 0; var x = b.left + 8 * d
        while (x < b.right - 4 * d) { p.color = couleursL[i % 4]; c.drawCircle(x, b.top + 8 * d + (if (i % 2 == 0) 3 * d else 0f), 3.2f * d, p); x += 14 * d; i++ }
        // porte (côté chemin) et fenêtre
        val porteX = if (m.gauche) b.left + lw * 0.68f else b.left + lw * 0.32f
        val fenX = if (m.gauche) b.left + lw * 0.27f else b.left + lw * 0.73f
        p.color = 0xFF6B3A1E.toInt(); r.set(porteX - 18 * d, b.bottom - 50 * d, porteX + 18 * d, b.bottom - 4 * d)
        c.drawRoundRect(r, 18 * d, 18 * d, p); r.top += 20 * d; c.drawRect(r, p)
        p.color = 0xFFFFCD2E.toInt(); c.drawCircle(porteX + (if (m.gauche) -10 else 10) * d, b.bottom - 26 * d, 2.8f * d, p)
        fenetre(c, fenX, b.bottom - hw * 0.52f, min(30 * d, lw * 0.2f))
        // badge sur le toit
        val badge = when {
            m.jeu.nouveau -> "NOUVEAU"
            m.jeu is Catalogue.Natif -> "ANDROID"
            else -> null
        }
        if (badge != null) {
            petit.textSize = 10.5f * d
            val bw = petit.measureText(badge) + 16 * d
            val by = b.top - toitH * 0.45f
            p.color = 0xFFFFD54A.toInt(); r.set(cx - bw / 2, by - 11 * d, cx + bw / 2, by + 11 * d); c.drawRoundRect(r, 11 * d, 11 * d, p)
            c.drawText(badge, cx - petit.measureText(badge) / 2, by + 4 * d, petit)
        }
        // étiquette avec le nom du jeu
        val l = m.etiquette ?: return
        val w = width.toFloat()
        val lwTxt = (0 until l.lineCount).maxOf { l.getLineWidth(it) }
        val cxl = if (m.gauche) max(cx, w * 0.23f + 10 * d) else min(cx, w * 0.77f - 10 * d)
        val ty = b.bottom + 22 * d
        r.set(cxl - lwTxt / 2 - 14 * d, ty - 6 * d, cxl + lwTxt / 2 + 14 * d, ty + l.height + 6 * d)
        p.color = 0x22000000; r.offset(0f, 3 * d); c.drawRoundRect(r, 16 * d, 16 * d, p); r.offset(0f, -3 * d)
        p.color = Color.WHITE; c.drawRoundRect(r, 16 * d, 16 * d, p)
        c.save(); c.translate(cxl - w * 0.23f, ty)
        texte.textSize = 17 * d
        texte.color = 0xFF1B1F3B.toInt()
        l.draw(c)
        c.restore()
    }

    /** Sapins, lampadaires et bonshommes de neige autour d'une maison. */
    private fun decorer(c: Canvas, w: Float, m: Maison) {
        val rnd = Random(m.graine + 5)
        val xCote = if (m.gauche) w * 0.94f else w * 0.06f
        sapin(c, xCote, m.y + m.h * 0.42f, 34 * d + rnd.nextFloat() * 14 * d)
        sapin(c, if (m.gauche) w * 0.04f else w * 0.96f, m.y + m.h * 0.92f, 26 * d + rnd.nextFloat() * 10 * d)
        if (rnd.nextInt(3) == 0) bonhomme(c, if (m.gauche) w * 0.9f else w * 0.1f, m.y + m.h * 0.86f)
        else sapin(c, if (m.gauche) w * 0.86f else w * 0.14f, m.y + m.h * 0.86f, 24 * d)
        lampadaire(c, if (m.gauche) w * 0.53f else w * 0.47f, m.y + m.h * 0.30f)
    }

    private fun sapin(c: Canvas, x: Float, base: Float, t: Float) {
        p.color = 0xFFDCE8F4.toInt(); r.set(x - t * 0.7f, base - 5 * d, x + t * 0.7f, base + 6 * d); c.drawOval(r, p)
        p.color = 0xFF7A4A2A.toInt(); r.set(x - t * 0.09f, base - t * 0.35f, x + t * 0.09f, base); c.drawRect(r, p)
        val verts = intArrayOf(0xFF1F7A4A.toInt(), 0xFF26905A.toInt(), 0xFF2FA86A.toInt())
        for (i in 0 until 3) {
            val haut = base - t * (0.3f + i * 0.42f)
            val larg = t * (0.75f - i * 0.18f)
            tmp.reset(); tmp.moveTo(x, haut - t * 0.62f); tmp.lineTo(x + larg, haut); tmp.lineTo(x - larg, haut); tmp.close()
            p.color = verts[i]; c.drawPath(tmp, p)
            // neige sur la pointe
            tmp.reset(); tmp.moveTo(x, haut - t * 0.62f); tmp.lineTo(x + larg * 0.34f, haut - t * 0.4f); tmp.lineTo(x - larg * 0.34f, haut - t * 0.4f); tmp.close()
            p.color = Color.WHITE; c.drawPath(tmp, p)
        }
    }

    private fun bonhomme(c: Canvas, x: Float, base: Float) {
        p.color = 0xFFDCE8F4.toInt(); r.set(x - 26 * d, base - 5 * d, x + 26 * d, base + 6 * d); c.drawOval(r, p)
        p.color = Color.WHITE
        c.drawCircle(x, base - 18 * d, 19 * d, p); c.drawCircle(x, base - 48 * d, 14 * d, p)
        trait.color = 0xFFC9DCEE.toInt(); trait.strokeWidth = 1.5f * d
        c.drawCircle(x, base - 18 * d, 19 * d, trait); c.drawCircle(x, base - 48 * d, 14 * d, trait)
        p.color = 0xFF1B1F3B.toInt(); c.drawCircle(x - 5 * d, base - 51 * d, 2 * d, p); c.drawCircle(x + 5 * d, base - 51 * d, 2 * d, p)
        p.color = 0xFFFF8A3D.toInt(); tmp.reset(); tmp.moveTo(x, base - 47 * d); tmp.lineTo(x + 12 * d, base - 45 * d); tmp.lineTo(x, base - 43 * d); tmp.close(); c.drawPath(tmp, p)
        p.color = 0xFFE53950.toInt(); r.set(x - 15 * d, base - 38 * d, x + 15 * d, base - 32 * d); c.drawRoundRect(r, 3 * d, 3 * d, p)
        p.color = 0xFF1B1F3B.toInt(); r.set(x - 11 * d, base - 74 * d, x + 11 * d, base - 60 * d); c.drawRect(r, p)
        r.set(x - 16 * d, base - 62 * d, x + 16 * d, base - 58 * d); c.drawRect(r, p)
    }

    private fun lampadaire(c: Canvas, x: Float, base: Float) {
        p.color = 0x33FFE08A; c.drawCircle(x, base - 62 * d, 22 * d, p)
        p.color = 0xFF2C3150.toInt(); r.set(x - 2.5f * d, base - 60 * d, x + 2.5f * d, base); c.drawRect(r, p)
        r.set(x - 7 * d, base - 4 * d, x + 7 * d, base); c.drawRoundRect(r, 2 * d, 2 * d, p)
        p.color = 0xFFFFE08A.toInt(); r.set(x - 7 * d, base - 72 * d, x + 7 * d, base - 56 * d); c.drawRoundRect(r, 3 * d, 3 * d, p)
        p.color = 0xFF2C3150.toInt(); r.set(x - 9 * d, base - 76 * d, x + 9 * d, base - 71 * d); c.drawRoundRect(r, 2 * d, 2 * d, p)
    }

    /** Panneau en bois au milieu du chemin pour chaque partie du village. */
    private fun dessinerPanneau(c: Canvas, w: Float, e: Panneau) {
        val cx = w * 0.5f
        val base = e.y + e.h * 0.78f
        texte.textSize = 24 * d
        val tw = texte.measureText(e.texte) + 40 * d
        p.color = 0xFFDCE8F4.toInt(); r.set(cx - 30 * d, base - 5 * d, cx + 30 * d, base + 7 * d); c.drawOval(r, p)
        p.color = 0xFF8A5530.toInt(); r.set(cx - 5 * d, base - 80 * d, cx + 5 * d, base); c.drawRect(r, p)
        val top = base - 104 * d
        p.color = 0x22000000; r.set(cx - tw / 2, top + 4 * d, cx + tw / 2, top + 54 * d); c.drawRoundRect(r, 12 * d, 12 * d, p)
        p.color = 0xFFB5763A.toInt(); r.set(cx - tw / 2, top, cx + tw / 2, top + 50 * d); c.drawRoundRect(r, 12 * d, 12 * d, p)
        p.color = Color.WHITE; r.set(cx - tw / 2 + 8 * d, top - 5 * d, cx + tw / 2 - 8 * d, top + 6 * d); c.drawRoundRect(r, 6 * d, 6 * d, p)
        texte.color = Color.WHITE
        c.drawText(e.texte, cx - texte.measureText(e.texte) / 2, top + 34 * d, texte)
        texte.color = 0xFF1B1F3B.toInt()
    }

    /** En bas : le lac gelé. */
    private fun dessinerFin(c: Canvas, w: Float, h: Float) {
        val y = h - hautFin
        p.color = 0xFFBFE3F7.toInt(); r.set(w * 0.06f, y + hautFin * 0.30f, w * 0.94f, h - 24 * d); c.drawOval(r, p)
        p.color = 0xFFD8F0FC.toInt(); r.inset(14 * d, 12 * d); c.drawOval(r, p)
        trait.color = Color.WHITE; trait.strokeWidth = 3 * d
        c.drawLine(w * 0.3f, y + hautFin * 0.5f, w * 0.42f, y + hautFin * 0.46f, trait)
        c.drawLine(w * 0.58f, y + hautFin * 0.72f, w * 0.72f, y + hautFin * 0.66f, trait)
        sapin(c, w * 0.07f, y + hautFin * 0.42f, 34 * d)
        sapin(c, w * 0.93f, y + hautFin * 0.5f, 30 * d)
    }

    private fun assombrir(c: Int, f: Float): Int =
            Color.rgb((Color.red(c) * f).toInt(), (Color.green(c) * f).toInt(), (Color.blue(c) * f).toInt())
}
