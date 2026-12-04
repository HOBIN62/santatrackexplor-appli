package com.google.android.apps.santatracker.accueil

import android.graphics.Matrix
import com.airbnb.lottie.LottieAnimationView
import com.airbnb.lottie.LottieDrawable

/**
 * SantaTrackExplor : le père Noël et la mère Noël de Google qui dansent (animation du site 2026),
 * agrandis pour remplir la vue : dans le fichier d'origine ils sont tout petits au milieu.
 */
object PereNoelAnime {

    private const val CHEMIN = "noel/st/v2026/img/interlude/loader.json"

    /** [largeur] = part de la largeur de la vue occupée par les deux personnages. */
    fun preparer(v: LottieAnimationView, largeur: Float = 0.8f) {
        v.scaleType = android.widget.ImageView.ScaleType.MATRIX
        v.setAnimation(CHEMIN)
        v.repeatCount = LottieDrawable.INFINITE
        val cadrer = Runnable {
            val d = v.drawable ?: return@Runnable
            val iw = d.intrinsicWidth.toFloat(); val ih = d.intrinsicHeight.toFloat()
            if (iw <= 0f || ih <= 0f || v.width == 0 || v.height == 0) return@Runnable
            // les deux personnages occupent environ 18 % de la largeur et 25 % de la hauteur, au centre
            val s = minOf(v.width * largeur / (iw * 0.18f), v.height * 0.92f / (ih * 0.25f))
            val m = Matrix()
            m.postScale(s, s)
            m.postTranslate(v.width / 2f - s * iw * 0.5f, v.height / 2f - s * ih * 0.5f)
            v.imageMatrix = m
        }
        v.addLottieOnCompositionLoadedListener { v.post(cadrer) }
        v.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> v.post(cadrer) }
        v.playAnimation()
    }
}
