package com.google.android.apps.santatracker.accueil

import android.annotation.SuppressLint
import android.app.Activity
import android.app.Dialog
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import com.airbnb.lottie.LottieAnimationView
import com.airbnb.lottie.LottieDrawable
import com.google.android.apps.santatracker.R
import com.google.android.apps.santatracker.games.SplashActivity
import com.google.android.apps.santatracker.util.AdminClock

/** SantaTrackExplor : la fiche d'un jeu (avant de jouer) et le lancement du jeu. Partagé par tous les écrans. */
object FicheJeu {

    /** Ouvre la fiche si le jeu est débloqué, sinon dit quand il s'ouvre. */
    fun ouvrir(a: Activity, jeu: Catalogue.Jeu) {
        if (!Catalogue.estOuvert(jeu, AdminClock.now())) {
            val jour = Catalogue.jour(jeu)
            Toast.makeText(a, if (jour > 0) Textes.t("Patience ! Cette case s'ouvre le {j} décembre.", "j" to jour)
                    else Textes.t("Ce jeu n'est pas disponible"), Toast.LENGTH_LONG).show()
            return
        }
        val dlg = Dialog(a)
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE)
        val v = LayoutInflater.from(a).inflate(R.layout.ste_intro_jeu, null)
        dlg.setContentView(v)
        dlg.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            setWindowAnimations(android.R.style.Animation_Dialog)
        }
        val carte = v.findViewById<View>(R.id.intro_carte)
        carte.clipToOutline = true
        v.findViewById<View>(R.id.intro_fond).setBackgroundColor(jeu.couleur)
        v.findViewById<TextView>(R.id.intro_titre).text = jeu.titre
        v.findViewById<TextView>(R.id.intro_texte).text = jeu.desc
        v.findViewById<TextView>(R.id.intro_info).text = when {
            jeu is Catalogue.Natif -> Textes.t("Jeu Android · se joue sans Internet")
            jeu is Catalogue.Web && jeu.paysage -> Textes.t("Tourne ton téléphone pour jouer · sans Internet")
            else -> Textes.t("Se joue sans Internet")
        }
        val anim = v.findViewById<LottieAnimationView>(R.id.intro_anim)
        afficher(a, jeu, anim, v.findViewById(R.id.intro_image), boucle = true)
        v.findViewById<TextView>(R.id.intro_retour).apply { text = Textes.t("Retour"); setOnClickListener { dlg.dismiss() } }
        v.setOnClickListener { dlg.dismiss() }
        carte.setOnClickListener { }
        val jouer = v.findViewById<TextView>(R.id.intro_jouer)
        jouer.text = Textes.t("Jouer")
        appui(jouer)
        jouer.setOnClickListener { dlg.dismiss(); lancer(a, jeu) }
        dlg.show()
    }

    /** Le dessin d'un jeu : sa carte animée de Google (ou l'image d'Elf Express, qui n'en a pas). */
    fun afficher(a: Activity, jeu: Catalogue.Jeu, anim: LottieAnimationView, image: ImageView, boucle: Boolean) {
        if (jeu is Catalogue.Web && jeu.scene == "elfexpress") {
            anim.visibility = View.GONE
            image.visibility = View.VISIBLE
            try { a.assets.open("noel/st/v2026/img/scenes/elfexpress_2x.png").use { image.setImageBitmap(BitmapFactory.decodeStream(it)) } } catch (e: Exception) {}
        } else {
            image.visibility = View.GONE
            anim.visibility = View.VISIBLE
            anim.setAnimation(Catalogue.cheminCarte(jeu))
            anim.repeatMode = LottieDrawable.REVERSE
            anim.repeatCount = if (boucle) LottieDrawable.INFINITE else 1
            anim.playAnimation()
        }
    }

    fun lancer(a: Activity, jeu: Catalogue.Jeu) {
        when (jeu) {
            is Catalogue.Web -> JeuNoelActivity.ouvrir(a, jeu.scene, jeu.paysage)
            is Catalogue.Natif -> try {
                a.startActivity(SplashActivity.getIntent(a, -1,
                        jeu.titreRes, jeu.module, jeu.fondSplash, jeu.paysage, null, null, a.packageName, jeu.classe)
                        .putExtra(SplashActivity.EXTRA_DESSIN, Catalogue.cheminCarte(jeu)))
            } catch (e: Exception) {
                Toast.makeText(a, Textes.t("Ce jeu n'est pas disponible"), Toast.LENGTH_SHORT).show()
            }
        }
    }

    /** Petit enfoncement au toucher. */
    @SuppressLint("ClickableViewAccessibility")
    fun appui(v: View) {
        v.setOnTouchListener { vue, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> vue.animate().scaleX(.95f).scaleY(.95f).setDuration(90).start()
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                    vue.animate().scaleX(1f).scaleY(1f).setDuration(140).start()
            }
            false
        }
    }
}
