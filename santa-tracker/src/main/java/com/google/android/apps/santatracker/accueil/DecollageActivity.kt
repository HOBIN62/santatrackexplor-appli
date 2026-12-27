package com.google.android.apps.santatracker.accueil

import android.annotation.SuppressLint
import android.app.Activity
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.view.WindowManager
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat

/**
 * Le décollage du père Noël, une fois par an : 10 secondes en plein écran (on ne peut rien toucher),
 * horloge à volets géante, la lune qui se remplit, la constellation, puis le traîneau qui traverse
 * la pleine lune et fonce vers l'enfant. À la fin, les étoiles dessinent le vrai bouton de l'accueil.
 * La séquence est dans assets/decollage/index.html (son et vibrations pilotés depuis la page).
 */
class DecollageActivity : Activity() {

    companion object {
        const val EXTRA_AVANT = "avant_ms"
        /** Centre et taille du bouton de l'accueil, en pixels écran (rempli par l'accueil). */
        @Volatile var bouton: IntArray? = null
        /** Appelé quand les étoiles ont dessiné le bouton : l'accueil le fait apparaître. */
        @Volatile var surBouton: (() -> Unit)? = null
        @Volatile var enCours = false
    }

    private lateinit var web: WebView
    private val h = android.os.Handler(android.os.Looper.getMainLooper())
    /** Page restée bloquée (vieux WebView, erreur) : on rend l'accueil à l'enfant. */
    private val secours = Runnable { terminer() }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enCours = true
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        if (Build.VERSION.SDK_INT >= 28) {
            window.attributes = window.attributes.apply { layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES }
        }
        web = WebView(this)
        web.setBackgroundColor(Color.TRANSPARENT)
        web.settings.javaScriptEnabled = true
        web.settings.mediaPlaybackRequiresUserGesture = false
        web.settings.allowFileAccess = true
        web.isVerticalScrollBarEnabled = false
        web.isHorizontalScrollBarEnabled = false
        web.addJavascriptInterface(Pont(), "Android")
        val avant = intent.getLongExtra(EXTRA_AVANT, 0L)
        // le départ tombe à 10,5 s dans la séquence ; si l'enfant arrive en retard, on la joue en entier
        val debut = if (avant <= 0L) 0.0 else (10.5 - avant / 1000.0).coerceIn(0.0, 10.0)
        web.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView, url: String) {
                view.evaluateJavascript("window.lancer($debut)", null)
            }
        }
        setContentView(web)
        web.loadUrl("file:///android_asset/decollage/index.html")
    }

    /** Rien ne doit interrompre le spectacle. */
    @Deprecated("Deprecated in Java")
    override fun onBackPressed() { }

    override fun onResume() {
        super.onResume()
        web.onResume()
        web.evaluateJavascript("window.reprise && window.reprise()", null)
        h.removeCallbacks(secours)
        h.postDelayed(secours, 30_000)
    }

    /** Appli quittée pendant le spectacle : l'image et les sons s'arrêtent, et reprennent au retour. */
    override fun onPause() {
        h.removeCallbacks(secours)
        web.evaluateJavascript("window.pause && window.pause()", null)
        web.onPause()
        super.onPause()
    }

    private fun terminer() {
        if (isFinishing) return
        reveler()
        finish()
        overridePendingTransition(0, android.R.anim.fade_out)
    }

    private fun reveler() { val f = surBouton; surBouton = null; f?.invoke() }

    override fun onDestroy() {
        enCours = false
        if (isFinishing) surBouton = null
        try { web.destroy() } catch (e: Exception) { }
        super.onDestroy()
    }

    private inner class Pont {
        @JavascriptInterface
        fun vibrer(ms: Int) {
            try {
                val v = getSystemService(VIBRATOR_SERVICE) as? Vibrator ?: return
                if (Build.VERSION.SDK_INT >= 26) v.vibrate(VibrationEffect.createOneShot(ms.toLong(), if (ms > 200) 255 else 120))
                else @Suppress("DEPRECATION") v.vibrate(ms.toLong())
            } catch (e: Exception) { }
        }

        /** Position du vrai bouton, dans le repère de la page (412 px de large). */
        @JavascriptInterface
        fun positionBouton(): String {
            val b = bouton ?: return ""
            val k = 412f / resources.displayMetrics.widthPixels
            return "{\"x\":${b[0] * k},\"y\":${b[1] * k},\"w\":${b[2] * k},\"h\":${b[3] * k}}"
        }

        @JavascriptInterface
        fun revelerBouton() { runOnUiThread { reveler() } }

        @JavascriptInterface
        fun fin() { runOnUiThread { terminer() } }
    }
}
