package com.google.android.apps.santatracker.admin

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.res.ResourcesCompat
import com.google.android.apps.santatracker.BuildConfig
import com.google.android.apps.santatracker.R
import com.google.android.apps.santatracker.accueil.Distant
import com.google.android.apps.santatracker.accueil.FicheJeu
import com.google.android.apps.santatracker.accueil.OuvertureActivity
import com.google.android.apps.santatracker.accueil.PageNuit
import com.google.android.apps.santatracker.accueil.Textes
import com.google.android.apps.santatracker.direct.Tournee
import com.google.android.apps.santatracker.util.AdminClock
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * L'espace admin de SantaTrackExplor (appui long sur le titre de l'accueil, ou menu → Espace admin, puis code PIN).
 * Voir chaque moment de l'année sur ce téléphone, accélérer le temps, tout ouvrir pour tester,
 * recharger les réglages de l'admin du site, changer de langue.
 */
class AdminActivity : Activity() {

    private val h = Handler(Looper.getMainLooper())
    private var etat: TextView? = null
    private var vitesse = 1
    private val boutonsVitesse = ArrayList<TextView>()
    private val tic = object : Runnable { override fun run() { majEtat(); h.postDelayed(this, 1000) } }

    companion object {
        @JvmStatic
        fun open(context: Context) = context.startActivity(Intent(context, AdminActivity::class.java))
        private val ROUGE = 0xFFE53950.toInt(); private val VERT = 0xFF2E9E5A.toInt(); private val BLEU = 0xFF2F7BFF.toInt()
        private val VIOLET = 0xFF8C3DD6.toInt(); private val ORANGE = 0xFFFF8A3D.toInt()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AdminClock.init(this)
        vitesse = maxOf(1, Math.round(AdminClock.speed))
        PageNuit.construire(this, "Espace admin", "")
        demanderPin()
    }

    private fun demanderPin() {
        val pin = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
            hint = "Code PIN"; gravity = Gravity.CENTER
        }
        AlertDialog.Builder(this).setTitle("Espace admin").setView(pin).setCancelable(false)
                .setPositiveButton("Entrer") { _, _ ->
                    if (BuildConfig.ADMIN_PIN == pin.text.toString().trim()) construire()
                    else { Toast.makeText(this, "Code incorrect", Toast.LENGTH_SHORT).show(); finish() }
                }
                .setNegativeButton("Annuler") { _, _ -> finish() }
                .show()
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun carte(c: LinearLayout, titre: String): LinearLayout {
        val k = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply { cornerRadius = dp(22).toFloat(); setColor(0x1FFFFFFF) }
            setPadding(dp(16), dp(14), dp(16), dp(16))
        }
        k.addView(TextView(this).apply {
            text = titre; typeface = ResourcesCompat.getFont(this@AdminActivity, R.font.lobster); textSize = 21f; setTextColor(Color.WHITE)
            setPadding(0, 0, 0, dp(8))
        })
        c.addView(k, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(14) })
        return k
    }

    private fun bouton(texte: String, couleur: Int, action: () -> Unit) = TextView(this).apply {
        text = texte; textSize = 15f; setTextColor(Color.WHITE); gravity = Gravity.CENTER
        setTypeface(typeface, Typeface.BOLD)
        setPadding(dp(12), dp(12), dp(12), dp(12))
        background = GradientDrawable().apply { cornerRadius = dp(16).toFloat(); setColor(couleur) }
        setOnClickListener { action() }
        FicheJeu.appui(this)
    }

    /** Deux boutons par ligne. */
    private fun grille(k: LinearLayout, items: List<Triple<String, Int, () -> Unit>>) {
        items.chunked(2).forEach { paire ->
            val l = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            paire.forEachIndexed { i, (t, c, a) ->
                l.addView(bouton(t, c, a), LinearLayout.LayoutParams(0, -2, 1f).apply { if (i > 0) marginStart = dp(8) })
            }
            if (paire.size == 1) l.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f).apply { marginStart = dp(8) })
            k.addView(l, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
        }
    }

    private fun note(k: LinearLayout, t: String) = k.addView(TextView(this).apply {
        text = t; textSize = 12.5f; setTextColor(0xB3FFFFFF.toInt()); setPadding(0, dp(8), 0, 0)
    })

    private fun interrupteur(k: LinearLayout, titre: String, actif: Boolean, change: (Boolean) -> Unit) {
        var on = actif
        val l = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(0, dp(6), 0, dp(6)) }
        l.addView(TextView(this).apply { text = titre; textSize = 15.5f; setTextColor(Color.WHITE) }, LinearLayout.LayoutParams(0, -2, 1f))
        val pastille = TextView(this).apply { textSize = 13f; setTextColor(Color.WHITE); gravity = Gravity.CENTER; setTypeface(typeface, Typeface.BOLD) }
        fun maj() {
            pastille.text = if (on) "OUI" else "NON"
            pastille.background = GradientDrawable().apply { cornerRadius = dp(14).toFloat(); setColor(if (on) VERT else 0x40FFFFFF) }
        }
        maj()
        l.addView(pastille, LinearLayout.LayoutParams(dp(64), dp(32)))
        l.setOnClickListener { on = !on; maj(); change(on) }
        k.addView(l)
    }

    private fun construire() {
        val c = PageNuit.construire(this, "Espace admin", "Réglages de ce téléphone")

        // État
        val k0 = carte(c, "État")
        etat = TextView(this).apply { textSize = 14f; setTextColor(0xE6FFFFFF.toInt()); setLineSpacing(0f, 1.3f) }
        k0.addView(etat)

        // Voir un moment
        val k1 = carte(c, "Voir un moment")
        grille(k1, listOf(
                Triple("Aujourd'hui\n(heure réelle)", BLEU, { AdminClock.clear(); redemarrer("Heure réelle rétablie") }),
                Triple("Le 24, 1 h\navant le départ", VIOLET, { aller(AdminClock.takeoffTime() - 3600000L) }),
                Triple("Décollage\n(le spectacle)", ROUGE, { revoirBouton(); aller(AdminClock.takeoffTime() - 20000L) }),
                Triple("Pendant\nla tournée", ORANGE, { aller(AdminClock.takeoffTime() + AdminClock.TOUR_DURATION_MS / 2) }),
                Triple("Fin de\nla tournée", VERT, { aller(AdminClock.landingTime() - 120000L) }),
                Triple("Après Noël\n(À l'année prochaine)", BLEU, { aller(AdminClock.landingTime() + 3600000L) })))
        grille(k1, listOf(
                Triple("1er décembre", 0x40FFFFFF, { aller(jourDecembre(1)) }),
                Triple("15 décembre", 0x40FFFFFF, { aller(jourDecembre(15)) })))
        note(k1, "L'heure simulée ne change que ce téléphone. L'appli redémarre pour tout relire.")

        // Vitesse
        val k2 = carte(c, "Vitesse du temps")
        val l = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        boutonsVitesse.clear()
        listOf(1, 10, 60, 300).forEachIndexed { i, v ->
            val b = bouton("×$v", 0x40FFFFFF) { vitesse = v; majVitesse(); Toast.makeText(this, "Vitesse ×$v pour le prochain moment choisi", Toast.LENGTH_SHORT).show() }
            b.tag = v; boutonsVitesse.add(b)
            l.addView(b, LinearLayout.LayoutParams(0, -2, 1f).apply { if (i > 0) marginStart = dp(8) })
        }
        k2.addView(l); majVitesse()

        // Tester
        val k3 = carte(c, "Tester")
        val prefs = getSharedPreferences("santatrackexplor_accueil", MODE_PRIVATE)
        interrupteur(k3, "Tout ouvrir sur ce téléphone\n(jeux et cases du calendrier)", prefs.getBoolean("test_tout_ouvert", false)) { on ->
            prefs.edit().putBoolean("test_tout_ouvert", on).apply(); Distant.testLocal = on
        }
        grille(k3, listOf(
                Triple("Revoir le spectacle\ndu décollage", ROUGE, { revoirBouton(); Toast.makeText(this, "Le spectacle se rejouera à la prochaine ouverture du 24", Toast.LENGTH_SHORT).show() }),
                Triple("Refermer les cases\ndéjà vues", VERT, { com.google.android.apps.santatracker.accueil.Avent.toutRefermer(this); Toast.makeText(this, "Toutes les portes sont refermées", Toast.LENGTH_SHORT).show() }),
                Triple("Effacer la lettre\net la liste", VIOLET, { getSharedPreferences("pole_nord", MODE_PRIVATE).edit().clear().apply(); Toast.makeText(this, "Lettre et liste effacées", Toast.LENGTH_SHORT).show() })))

        // Site
        val k4 = carte(c, "Admin du site")
        note(k4, "Le message aux familles, le contenu du calendrier et l'ouverture des jeux se règlent dans l'admin du site, rubrique « Appli Android ». Les téléphones les reçoivent au lancement de l'appli.")
        grille(k4, listOf(
                Triple("Recharger\nles réglages", BLEU, {
                    Toast.makeText(this, "Chargement…", Toast.LENGTH_SHORT).show()
                    Distant.actualiser(this) { ok -> Toast.makeText(this, if (ok) "Réglages du site reçus" else "Site injoignable (Internet ?)", Toast.LENGTH_LONG).show(); majEtat() }
                }),
                Triple("Ouvrir l'admin\ndu site", ORANGE, {
                    try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://noel.generationcineado.fr/admin/#appli"))) } catch (e: Exception) { }
                })))

        // Langue
        val k5 = carte(c, "Langue de l'appli")
        val noms = listOf(null to "Celle du téléphone", "fr" to "Français", "en" to "English", "es" to "Español", "de" to "Deutsch", "it" to "Italiano")
        grille(k5, noms.map { (code, nom) ->
            val choisie = prefs.getString("langue", null)
            Triple(if (code == choisie) "✓ $nom" else nom, if (code == choisie) VERT else 0x40FFFFFF, {
                Textes.choisir(this, code); redemarrer(nom)
            })
        })

        note(c, "SantaTrackExplor ${versionNom()} · itinéraire officiel Google inclus dans l'appli.")
        h.removeCallbacks(tic); h.post(tic)
    }

    private fun majVitesse() = boutonsVitesse.forEach {
        (it.background as? GradientDrawable)?.setColor(if (it.tag == vitesse) ROUGE else 0x40FFFFFF)
    }

    private fun revoirBouton() = getSharedPreferences("santatrackexplor_accueil", MODE_PRIVATE).edit().remove("bouton_revele").remove("decollage_vu").apply()

    private fun jourDecembre(j: Int): Long {
        val cal = java.util.Calendar.getInstance(TimeZone.getTimeZone("Europe/Paris")).apply {
            timeInMillis = AdminClock.takeoffTime()
            set(java.util.Calendar.DAY_OF_MONTH, j); set(java.util.Calendar.HOUR_OF_DAY, 10); set(java.util.Calendar.MINUTE, 0)
        }
        return cal.timeInMillis
    }

    private fun aller(cible: Long) {
        AdminClock.set(cible, vitesse.toFloat())
        redemarrer("Heure simulée : " + format(cible) + if (vitesse > 1) " (×$vitesse)" else "")
    }

    private fun redemarrer(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
        // SantaTrackExplor : sur la télé, on revient à l'accueil télé
        val tele = (getSystemService(Context.UI_MODE_SERVICE) as? android.app.UiModeManager)?.currentModeType ==
                android.content.res.Configuration.UI_MODE_TYPE_TELEVISION
        val i = Intent(this, if (tele) com.google.android.apps.santatracker.accueil.AccueilTvActivity::class.java else OuvertureActivity::class.java)
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        startActivity(i)
        h.postDelayed({ finishAffinity(); Runtime.getRuntime().exit(0) }, 600)
    }

    private fun majEtat() {
        val e = etat ?: return
        val sb = StringBuilder()
        sb.append("Heure réelle : ").append(format(AdminClock.realNow())).append('\n')
        if (AdminClock.active) sb.append("Heure simulée : ").append(format(AdminClock.now())).append(" (×").append(Math.round(AdminClock.speed)).append(")\n")
        else sb.append("Heure simulée : non\n")
        sb.append("Moment : ").append(when (Tournee.etat(this)) {
            is Tournee.Etat.Avant -> "avant la tournée"
            is Tournee.Etat.EnCours -> "tournée en cours"
            else -> "tournée terminée"
        }).append('\n')
        sb.append("Décollage : ").append(format(AdminClock.takeoffTime())).append('\n')
        sb.append("Réglages du site : ").append(if (Distant.derniereMaj > 0) "reçus le " + format(Distant.derniereMaj) else "jamais reçus").append('\n')
        sb.append("Message aux familles : ").append(if (Distant.message() != null) "affiché" else "aucun").append('\n')
        sb.append("Langue : ").append(Textes.langue)
        e.text = sb.toString()
    }

    override fun onDestroy() { h.removeCallbacks(tic); super.onDestroy() }

    private fun versionNom(): String = try { packageManager.getPackageInfo(packageName, 0).versionName ?: "" } catch (e: Exception) { "" }

    private fun format(t: Long): String {
        val f = SimpleDateFormat("EEE d MMM HH:mm:ss", Locale.FRANCE)
        f.timeZone = TimeZone.getTimeZone("Europe/Paris")
        return f.format(Date(t))
    }
}
