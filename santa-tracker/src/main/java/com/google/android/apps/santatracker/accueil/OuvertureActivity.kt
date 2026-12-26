package com.google.android.apps.santatracker.accueil

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
import androidx.core.content.res.ResourcesCompat
import com.airbnb.lottie.LottieAnimationView
import com.google.android.apps.santatracker.R

/** SantaTrackExplor : l'ouverture, le père Noël danse deux secondes puis le village s'ouvre. */
class OuvertureActivity : Activity() {

    private val horloge = Handler(Looper.getMainLooper())
    private var parti = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Sur une télé, le bouton « Ouvrir » de l'installateur arrive ici : on va droit à l'accueil télé
        if (Tele.estTele(this)) { suite(); return }
        val d = resources.displayMetrics.density
        val racine = FrameLayout(this)
        racine.setBackgroundColor(0xFF00C6ED.toInt())
        val anim = LottieAnimationView(this)
        racine.addView(anim, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, (300 * d).toInt(), Gravity.CENTER))
        PereNoelAnime.preparer(anim, 0.86f)
        val titre = TextView(this).apply {
            text = "SantaTrackExplor"
            textSize = 38f
            setTextColor(Color.WHITE)
            typeface = ResourcesCompat.getFont(this@OuvertureActivity, R.font.lobster)
            setShadowLayer(8f, 0f, 3f, 0x40000000)
            gravity = Gravity.CENTER
        }
        racine.addView(titre, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM).apply { bottomMargin = (90 * d).toInt() })
        racine.setOnClickListener { suite() }
        setContentView(racine)
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LAYOUT_STABLE or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
        window.statusBarColor = Color.TRANSPARENT
        horloge.postDelayed({ suite() }, 2600)
    }

    private fun suite() {
        if (parti) return
        parti = true
        val accueil = if (Tele.estTele(this)) AccueilTvActivity::class.java else AccueilActivity::class.java
        startActivity(Intent(this, accueil).putExtras(intent?.extras ?: Bundle()))
        @Suppress("DEPRECATION")
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out)
        finish()
    }

    override fun onDestroy() {
        horloge.removeCallbacksAndMessages(null)
        super.onDestroy()
    }
}
