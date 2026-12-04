package com.google.android.apps.santatracker.accueil

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.WindowManager
import android.webkit.JavascriptInterface
import android.webkit.ServiceWorkerClient
import android.webkit.ServiceWorkerController
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.webkit.WebViewAssetLoader
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL

/**
 * SantaTrackExplor : fait tourner un jeu du village Google 2026, copié dans l'appli
 * (assets/noel). Les pages sont servies comme un vrai site (https://appassets.androidplatform.net/)
 * pour que les modules JavaScript fonctionnent. Seuls /api/ et /data/ (réglages de l'admin)
 * sont demandés au site noel.generationcineado.fr quand Internet est là.
 */
class JeuNoelActivity : Activity() {

    private lateinit var web: WebView

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val scene = intent.getStringExtra(EXTRA_SCENE) ?: run { finish(); return }
        requestedOrientation = if (intent.getBooleanExtra(EXTRA_PAYSAGE, false))
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        else ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        val chargeur = chargeur(this)
        if (Build.VERSION.SDK_INT >= 24) {
            try {
                ServiceWorkerController.getInstance().setServiceWorkerClient(object : ServiceWorkerClient() {
                    override fun shouldInterceptRequest(request: WebResourceRequest): WebResourceResponse? =
                            chargeur.shouldInterceptRequest(request.url)
                })
            } catch (e: Exception) {
            }
        }

        web = WebView(this)
        web.setBackgroundColor(0xFF00C6ED.toInt())
        web.overScrollMode = View.OVER_SCROLL_NEVER
        with(web.settings) {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            mediaPlaybackRequiresUserGesture = false
            allowFileAccess = false
            setSupportZoom(false)
            textZoom = 100
            useWideViewPort = true
            loadWithOverviewMode = true
        }
        web.webChromeClient = WebChromeClient()
        web.webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? =
                    chargeur.shouldInterceptRequest(request.url)

            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean =
                    !request.url.host.equals(DOMAINE, true) || versAccueil(request.url.path)

            override fun onPageFinished(view: WebView, url: String) {
                // Le site change de page sans recharger : on surveille l'adresse
                view.evaluateJavascript(
                        "(function(){if(window.__ste)return;window.__ste=1;var p=location.pathname;" +
                                "setInterval(function(){if(location.pathname!==p){p=location.pathname;STE.route(p);}},300);" +
                                // on cache les boutons du site (maison, son, compte à rebours) : l'appli a les siens
                                "function f(r){r.querySelectorAll('*').forEach(function(e){var s=e.shadowRoot;if(!s)return;" +
                                "var pd=s.getElementById&&s.getElementById('padder');if(pd&&!s.__ste){var st=document.createElement('style');" +
                                "st.textContent='#padder santa-countdown{display:none!important}" +
                                "#padder santa-button:not([aria-label=Pause]){display:none!important}';s.appendChild(st);s.__ste=1;}f(s);});}" +
                                "setInterval(function(){try{f(document)}catch(e){}},400);})()",
                        null)
            }
        }
        web.addJavascriptInterface(Pont(), "STE")
        val cadre = android.widget.FrameLayout(this)
        cadre.addView(web)
        val d = resources.displayMetrics.density
        val retour = android.widget.TextView(this).apply {
            text = "✕"; textSize = 22f; setTextColor(0xFFE53950.toInt()); gravity = android.view.Gravity.CENTER
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            setBackgroundResource(com.google.android.apps.santatracker.R.drawable.ste_rond_blanc_ombre)
            elevation = 6 * d
            contentDescription = Textes.t("Retour au village")
            setOnClickListener { finish() }
        }
        cadre.addView(retour, android.widget.FrameLayout.LayoutParams((48 * d).toInt(), (48 * d).toInt(),
                android.view.Gravity.TOP or android.view.Gravity.END).apply {
            rightMargin = (12 * d).toInt(); topMargin = (8 * d).toInt()
        })
        setContentView(cadre)
        plein()
        // On attend que l'écran soit dans le bon sens (paysage/portrait) avant de charger le jeu,
        // sinon il demande de tourner le téléphone alors que c'est déjà fait.
        val paysage = intent.getBooleanExtra(EXTRA_PAYSAGE, false)
        val url = "https://$DOMAINE/$scene.html"
        var charge = false
        fun charger() { if (!charge) { charge = true; web.loadUrl(url) } }
        web.viewTreeObserver.addOnGlobalLayoutListener(object : android.view.ViewTreeObserver.OnGlobalLayoutListener {
            override fun onGlobalLayout() {
                if (web.width <= 0 || web.height <= 0) return
                if ((web.width > web.height) == paysage) {
                    web.viewTreeObserver.removeOnGlobalLayoutListener(this)
                    web.postDelayed({ charger() }, 150)
                }
            }
        })
        web.postDelayed({ charger() }, 2500)
    }

    /** Retour au village (bouton maison du jeu) = on revient à l'accueil de l'appli. */
    private fun versAccueil(chemin: String?): Boolean {
        val p = (chemin ?: "/").trimStart('/')
        if (p.isEmpty() || p == "index.html" || p == "village.html" || p == "modvil.html") {
            finish(); return true
        }
        if (p == "tracker.html") {
            startActivity(Intent(this, AccueilActivity::class.java)
                    .putExtra(AccueilActivity.EXTRA_TRACKER, true)
                    .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP))
            finish(); return true
        }
        return false
    }

    private fun plein() {
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility = (View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_FULLSCREEN
                or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) plein()
    }

    override fun onPause() {
        super.onPause()
        if (::web.isInitialized) { web.onPause(); web.evaluateJavascript("document.dispatchEvent(new Event('visibilitychange'))", null) }
    }

    override fun onResume() {
        super.onResume()
        if (::web.isInitialized) web.onResume()
    }

    override fun onDestroy() {
        if (::web.isInitialized) {
            web.removeJavascriptInterface("STE")
            web.loadUrl("about:blank")
            web.destroy()
        }
        super.onDestroy()
    }

    inner class Pont {
        @JavascriptInterface
        fun route(chemin: String) {
            runOnUiThread { versAccueil(chemin) }
        }
    }

    companion object {
        const val DOMAINE = "appassets.androidplatform.net"
        private const val SITE = "https://noel.generationcineado.fr/"
        private const val EXTRA_SCENE = "scene"
        private const val EXTRA_PAYSAGE = "paysage"

        fun ouvrir(context: Context, scene: String, paysage: Boolean) {
            context.startActivity(Intent(context, JeuNoelActivity::class.java)
                    .putExtra(EXTRA_SCENE, scene).putExtra(EXTRA_PAYSAGE, paysage))
        }

        private val TYPES = mapOf(
                "html" to "text/html", "js" to "application/javascript", "mjs" to "application/javascript",
                "css" to "text/css", "json" to "application/json", "svg" to "image/svg+xml",
                "png" to "image/png", "jpg" to "image/jpeg", "jpeg" to "image/jpeg", "gif" to "image/gif",
                "webp" to "image/webp", "ico" to "image/x-icon", "mp3" to "audio/mpeg", "ogg" to "audio/ogg",
                "wav" to "audio/wav", "mp4" to "video/mp4", "webm" to "video/webm", "glb" to "model/gltf-binary",
                "gltf" to "model/gltf+json", "obj" to "text/plain", "mtl" to "text/plain", "txt" to "text/plain",
                "wasm" to "application/wasm", "woff" to "font/woff", "woff2" to "font/woff2", "ttf" to "font/ttf"
        )

        private fun type(chemin: String): String =
                TYPES[chemin.substringAfterLast('.', "").lowercase()] ?: "application/octet-stream"

        fun chargeur(context: Context): WebViewAssetLoader {
            val assets = context.applicationContext.assets
            return WebViewAssetLoader.Builder()
                    .setDomain(DOMAINE)
                    .addPathHandler("/", WebViewAssetLoader.PathHandler { chemin ->
                        var p = Uri.decode(chemin).trimStart('/')
                        if (p.isEmpty()) p = "index.html"
                        if (p.startsWith("api/") || p.startsWith("data/")) return@PathHandler distant(p)
                        val flux: InputStream = try {
                            assets.open("noel/$p")
                        } catch (e: Exception) {
                            try { assets.open("noel/$p/index.html").also { p = "$p/index.html" } } catch (e2: Exception) {
                                return@PathHandler WebResourceResponse("text/plain", "utf-8", 404, "Not Found",
                                        mapOf("Access-Control-Allow-Origin" to "*"), "".byteInputStream())
                            }
                        }
                        val t = type(p)
                        WebResourceResponse(t, if (t.startsWith("text/") || t.endsWith("javascript") || t.endsWith("json")) "utf-8" else null,
                                200, "OK", mapOf("Access-Control-Allow-Origin" to "*", "Cache-Control" to "max-age=3600"), flux)
                    })
                    .build()
        }

        /** Réglages de l'admin (heure, préparatifs…) lus sur le site, s'il répond vite. */
        private fun distant(chemin: String): WebResourceResponse {
            return try {
                val c = URL(SITE + chemin).openConnection() as HttpURLConnection
                c.connectTimeout = 3500
                c.readTimeout = 3500
                c.useCaches = false
                val code = c.responseCode
                val flux = if (code in 200..299) c.inputStream else c.errorStream ?: "".byteInputStream()
                WebResourceResponse(c.contentType?.substringBefore(';') ?: "application/json", "utf-8", code,
                        if (code in 200..299) "OK" else "Erreur", mapOf("Access-Control-Allow-Origin" to "*"), flux)
            } catch (e: Exception) {
                WebResourceResponse("application/json", "utf-8", 503, "Hors ligne",
                        mapOf("Access-Control-Allow-Origin" to "*"), "{}".byteInputStream())
            }
        }
    }
}
