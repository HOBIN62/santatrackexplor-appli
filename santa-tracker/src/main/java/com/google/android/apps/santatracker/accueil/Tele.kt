package com.google.android.apps.santatracker.accueil

import android.app.Activity
import android.app.Application
import android.app.UiModeManager
import android.content.Context
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.ScrollView

/** SantaTrackExplor : tout ce qui change sur une télévision (Android TV / Google TV). */
object Tele {

    @Volatile private var reponse: Boolean? = null

    /** Vrai sur une télé, et toujours vrai avec le fichier « SantaTrackExplor-TV.apk ». */
    fun estTele(c: Context): Boolean = reponse ?: chercher(c).also { reponse = it }

    private fun chercher(c: Context): Boolean {
        // outils/apk_tele.py dépose ce repère dans le fichier télé : même un boîtier qui se
        // présente comme un téléphone reçoit alors l'accueil télé
        try { c.assets.open("edition_tele").close(); return true } catch (e: java.io.IOException) { }
        val mode = (c.getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager)?.currentModeType
        return mode == Configuration.UI_MODE_TYPE_TELEVISION ||
                c.packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK)
    }

    /** Sur la télé, nos pages prévues pour un téléphone debout passent en largeur. */
    fun suivre(app: Application) {
        if (!estTele(app)) return
        app.registerActivityLifecycleCallbacks(object : Application.ActivityLifecycleCallbacks {
            override fun onActivityCreated(a: Activity, b: Bundle?) {
                val nom = a.javaClass.name
                val aNous = nom.startsWith("com.google.android.apps.santatracker.accueil.") ||
                        nom.startsWith("com.google.android.apps.santatracker.admin.")
                if (aNous && a.requestedOrientation == ActivityInfo.SCREEN_ORIENTATION_PORTRAIT)
                    a.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
            }
            override fun onActivityStarted(a: Activity) {}
            override fun onActivityResumed(a: Activity) {}
            override fun onActivityPaused(a: Activity) {}
            override fun onActivityStopped(a: Activity) {}
            override fun onActivitySaveInstanceState(a: Activity, b: Bundle) {}
            override fun onActivityDestroyed(a: Activity) {}
        })
    }

    /** Télécommande : l'élément choisi grossit et prend un cadre doré. */
    fun telecommande(racine: View) {
        var dernier: View? = null
        var avant: Drawable? = null
        racine.viewTreeObserver.addOnGlobalFocusChangeListener { _, v ->
            dernier?.let { it.foreground = avant; it.animate().scaleX(1f).scaleY(1f).setDuration(120).start() }
            dernier = null
            // les cases du calendrier dessinent déjà leur cadre
            if (v == null || v is EditText || v is ScrollView || v.onFocusChangeListener != null || !v.isClickable) return@addOnGlobalFocusChangeListener
            val d = v.resources.displayMetrics.density
            val rayon = (v as? com.google.android.material.card.MaterialCardView)?.radius ?: minOf(24 * d, v.height / 2f)
            avant = v.foreground
            v.foreground = GradientDrawable().apply { cornerRadius = rayon; setStroke((4 * d).toInt(), 0xFFF5C23A.toInt()); setColor(0) }
            v.animate().scaleX(1.04f).scaleY(1.04f).setDuration(120).start()
            dernier = v
        }
    }

    /** Rend les éléments touchables accessibles aux flèches (nécessaire avant Android 8). */
    fun preparer(v: View) {
        if (v.isClickable && !v.isFocusable) v.isFocusable = true
        if (v is ViewGroup) {
            if (v !is ScrollView) v.clipChildren = false
            for (i in 0 until v.childCount) preparer(v.getChildAt(i))
        }
    }
}
