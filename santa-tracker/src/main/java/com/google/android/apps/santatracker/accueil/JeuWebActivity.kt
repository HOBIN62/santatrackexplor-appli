package com.google.android.apps.santatracker.accueil

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.view.View
import android.view.WindowManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient

/**
 * SantaTrackExplor : écran qui fait tourner un jeu maison (HTML dans assets/jeux/).
 * Le jeu parle à l'appli par l'objet JavaScript « STE » (record, vibration, quitter).
 */
class JeuWebActivity : Activity() {

    private lateinit var web: WebView

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val id = intent.getStringExtra(EXTRA_JEU) ?: run { finish(); return }

        web = WebView(this)
        web.setBackgroundColor(0xFFF4F6FB.toInt())
        web.overScrollMode = View.OVER_SCROLL_NEVER
        web.isVerticalScrollBarEnabled = false
        web.isHorizontalScrollBarEnabled = false
        with(web.settings) {
            javaScriptEnabled = true
            domStorageEnabled = true
            mediaPlaybackRequiresUserGesture = false
            allowFileAccess = true
            setSupportZoom(false)
            builtInZoomControls = false
            displayZoomControls = false
            textZoom = 100
        }
        web.webViewClient = WebViewClient()
        web.webChromeClient = WebChromeClient()
        web.addJavascriptInterface(Pont(), "STE")
        setContentView(web)
        plein()
        // On charge le jeu une fois l'écran mis en place (sinon la page croit que l'écran est minuscule)
        val url = "file:///android_asset/jeux/$id/index.html"
        web.viewTreeObserver.addOnGlobalLayoutListener(object : android.view.ViewTreeObserver.OnGlobalLayoutListener {
            override fun onGlobalLayout() {
                if (web.height <= 0) return
                web.viewTreeObserver.removeOnGlobalLayoutListener(this)
                web.postDelayed({ web.loadUrl(url) }, 120)
            }
        })
    }

    private fun plein() {
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility = (View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) plein()
    }

    override fun onPause() {
        super.onPause()
        if (::web.isInitialized) web.onPause()
    }

    override fun onResume() {
        super.onResume()
        if (::web.isInitialized) web.onResume()
    }

    override fun onDestroy() {
        if (::web.isInitialized) {
            web.removeJavascriptInterface("STE")
            web.destroy()
        }
        super.onDestroy()
    }

    inner class Pont {
        @JavascriptInterface
        fun score(jeu: String, score: Int) {
            Records.enregistrer(this@JeuWebActivity, jeu, score)
        }

        @JavascriptInterface
        fun quitter() {
            runOnUiThread { finish() }
        }

        @JavascriptInterface
        fun vibrer(ms: Int) {
            try {
                val v = getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
                if (Build.VERSION.SDK_INT >= 26) {
                    v.vibrate(VibrationEffect.createOneShot(ms.toLong().coerceIn(5, 400), VibrationEffect.DEFAULT_AMPLITUDE))
                } else {
                    @Suppress("DEPRECATION") v.vibrate(ms.toLong().coerceIn(5, 400))
                }
            } catch (e: Exception) {
            }
        }
    }

    companion object {
        private const val EXTRA_JEU = "jeu"

        fun ouvrir(context: Context, jeu: String) {
            context.startActivity(Intent(context, JeuWebActivity::class.java).putExtra(EXTRA_JEU, jeu))
        }
    }
}

/** Meilleurs scores des jeux maison. */
object Records {
    private const val PREFS = "santatrackexplor_jeux"

    fun lire(context: Context, jeu: String): Int =
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt("record_$jeu", 0)

    fun enregistrer(context: Context, jeu: String, score: Int) {
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (score > p.getInt("record_$jeu", 0)) p.edit().putInt("record_$jeu", score).apply()
    }
}
