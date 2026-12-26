package com.google.android.apps.santatracker.direct

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.FileProvider
import com.google.android.apps.santatracker.accueil.Tele
import com.google.android.apps.santatracker.accueil.Textes
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * SantaTrackExplor : mise à jour intégrée.
 * Lit version.json sur la branche « maj » du dépôt, propose la nouvelle version,
 * la télécharge et lance l'installation (même signature → mise à jour sans perte).
 */
object MiseAJour {

    private const val URL_VERSION =
            "https://raw.githubusercontent.com/HOBIN62/santatrackexplor-appli/maj/version.json"
    private const val PREFS = "santatrackexplor_maj"
    private const val PREF_DERNIERE = "derniere_verif"
    private const val PREF_IGNOREE = "version_ignoree"
    private const val PREF_REPORT = "reportee_le"
    private const val INTERVALLE = 6 * 3600 * 1000L
    /** « Plus tard » : la même version est reproposée au bout de trois jours. */
    private const val REPORT = 3 * 24 * 3600 * 1000L

    /** Une vérification est en cours (évite deux fenêtres en même temps). */
    @Volatile private var enCours = false

    private val principal = Handler(Looper.getMainLooper())

    private class Version(val code: Long, val nom: String, val apk: String, val notes: String, val taille: Long,
                          val sha256: String)

    /** À l'ouverture de l'appli : vérifie au plus toutes les 6 h, sans rien dire s'il n'y a rien. */
    @JvmStatic
    fun verifierAuDemarrage(activite: Activity) {
        Textes.init(activite)
        val p = activite.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        // abs : si l'heure du téléphone a été reculée, on vérifie quand même
        if (Math.abs(System.currentTimeMillis() - p.getLong(PREF_DERNIERE, 0L)) < INTERVALLE) return
        verifier(activite, silencieux = true)
    }

    /** Depuis le menu : vérifie tout de suite et dit toujours le résultat. */
    @JvmStatic
    fun verifierMaintenant(activite: Activity) {
        Textes.init(activite)
        Toast.makeText(activite, Textes.t("Recherche d'une mise à jour…"), Toast.LENGTH_SHORT).show()
        verifier(activite, silencieux = false)
    }

    private fun versionInstallee(context: Context): Long {
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
        return if (Build.VERSION.SDK_INT >= 28) info.longVersionCode else @Suppress("DEPRECATION") info.versionCode.toLong()
    }

    /** Vrai si l'utilisateur a répondu « Plus tard » à cette version il y a moins de trois jours. */
    private fun reportee(activite: Activity, v: Version): Boolean {
        val p = activite.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return p.getLong(PREF_IGNOREE, 0L) == v.code &&
                Math.abs(System.currentTimeMillis() - p.getLong(PREF_REPORT, 0L)) < REPORT
    }

    private fun verifier(activite: Activity, silencieux: Boolean) {
        if (enCours && silencieux) return
        enCours = true
        Thread {
            val v = try {
                val c = URL(URL_VERSION + "?t=" + System.currentTimeMillis() / 60000).openConnection() as HttpURLConnection
                c.connectTimeout = 10_000
                c.readTimeout = 10_000
                c.useCaches = false
                val texte = c.inputStream.bufferedReader().use { it.readText() }
                val j = JSONObject(texte)
                // la télé a son propre fichier, plus léger
                val fin = if (Tele.estTele(activite) && j.has("apk_tele")) "_tele" else ""
                Version(j.getLong("versionCode"), j.optString("versionName"), j.getString("apk$fin"),
                        j.optString("notes_" + Textes.langue).ifBlank { j.optString("notes") }, j.optLong("taille$fin"), j.optString("sha256$fin"))
            } catch (e: Exception) {
                null
            }
            principal.post {
                enCours = false
                if (activite.isFinishing || activite.isDestroyed) return@post
                // sans réponse (pas d'internet), on réessaiera à la prochaine ouverture
                if (v != null) activite.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                        .putLong(PREF_DERNIERE, System.currentTimeMillis()).apply()
                val installee = try { versionInstallee(activite) } catch (e: Exception) { Long.MAX_VALUE }
                when {
                    v == null -> if (!silencieux) Toast.makeText(activite,
                            Textes.t("Impossible de vérifier : pas de connexion ?"), Toast.LENGTH_LONG).show()
                    v.code <= installee -> if (!silencieux) Toast.makeText(activite,
                            Textes.t("Tu as déjà la dernière version 👍"), Toast.LENGTH_LONG).show()
                    silencieux && reportee(activite, v) -> Unit
                    else -> proposer(activite, v)
                }
            }
        }.start()
    }

    private fun proposer(activite: Activity, v: Version) {
        val taille = if (v.taille > 0) " (${v.taille / (1024 * 1024)} ${Textes.t("Mo")})" else ""
        val message = buildString {
            append(Textes.t("La version {v} est disponible{t}.", "v" to v.nom, "t" to taille))
            if (v.notes.isNotBlank()) append("\n\n").append(v.notes)
        }
        AlertDialog.Builder(activite)
                .setTitle(Textes.t("🎁 Nouvelle version"))
                .setMessage(message)
                .setPositiveButton(Textes.t("Mettre à jour")) { _, _ -> installer(activite, v) }
                .setNegativeButton(Textes.t("Plus tard")) { _, _ ->
                    activite.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                            .putLong(PREF_IGNOREE, v.code)
                            .putLong(PREF_REPORT, System.currentTimeMillis()).apply()
                }
                .show()
    }

    private fun installer(activite: Activity, v: Version) {
        if (Build.VERSION.SDK_INT >= 26 && !activite.packageManager.canRequestPackageInstalls()) {
            AlertDialog.Builder(activite)
                    .setTitle(Textes.t("Une autorisation est nécessaire"))
                    .setMessage(Textes.t("Android doit autoriser SantaTrackExplor à installer ses mises à jour.") + "\n\n" +
                            Textes.t("Active « Autoriser cette source » sur l'écran suivant, puis reviens et appuie à nouveau sur « Rechercher une mise à jour » dans le menu."))
                    .setPositiveButton(Textes.t("Ouvrir les réglages")) { _, _ ->
                        try {
                            activite.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                    Uri.parse("package:" + activite.packageName)))
                        } catch (e: Exception) {
                        }
                    }
                    .setNegativeButton(Textes.t("Annuler"), null)
                    .show()
            return
        }

        val barre = ProgressBar(activite, null, android.R.attr.progressBarStyleHorizontal).apply { max = 100 }
        val texte = TextView(activite).apply { text = Textes.t("Téléchargement… {n} %", "n" to 0) }
        val boite = LinearLayout(activite).apply {
            orientation = LinearLayout.VERTICAL
            val m = (20 * resources.displayMetrics.density).toInt()
            setPadding(m, m, m, m / 2)
            addView(texte)
            addView(barre)
        }
        var annule = false
        var abime = false
        val dialogue = AlertDialog.Builder(activite)
                .setTitle(Textes.t("Mise à jour {v}", "v" to v.nom))
                .setView(boite)
                .setCancelable(false)
                .setNegativeButton(Textes.t("Annuler")) { _, _ -> annule = true }
                .show()

        Thread {
            val dossier = File(activite.cacheDir, "maj").apply { mkdirs() }
            val fichier = File(dossier, "SantaTrackExplor.apk")
            val ok = try {
                val url = URL(v.apk)
                val c = url.openConnection() as HttpURLConnection
                c.instanceFollowRedirects = true
                c.connectTimeout = 15_000
                c.readTimeout = 30_000
                val empreinte = MessageDigest.getInstance("SHA-256")
                val total = c.contentLengthLong.takeIf { it > 0 } ?: v.taille
                c.inputStream.use { entree ->
                    fichier.outputStream().use { sortie ->
                        val tampon = ByteArray(64 * 1024)
                        var lu = 0L
                        var dernier = -1
                        while (!annule) {
                            val n = entree.read(tampon)
                            if (n < 0) break
                            sortie.write(tampon, 0, n)
                            empreinte.update(tampon, 0, n)
                            lu += n
                            if (total > 0) {
                                val pc = (lu * 100 / total).toInt()
                                if (pc != dernier) {
                                    dernier = pc
                                    principal.post {
                                        barre.progress = pc
                                        texte.text = Textes.t("Téléchargement… {n} %", "n" to pc)
                                    }
                                }
                            }
                        }
                    }
                }
                // le fichier reçu doit être exactement celui qui a été annoncé
                val recu = empreinte.digest().joinToString("") { "%02x".format(it) }
                abime = !annule && v.sha256.isNotBlank() && !recu.equals(v.sha256.trim(), ignoreCase = true)
                if (abime) fichier.delete()
                !annule && !abime
            } catch (e: Exception) {
                false
            }
            principal.post {
                try { dialogue.dismiss() } catch (e: Exception) {}
                if (annule) return@post
                if (!ok) {
                    Toast.makeText(activite, if (abime) Textes.t("Le fichier reçu n'est pas le bon : rien n'a été installé. Réessaie plus tard.")
                            else Textes.t("Le téléchargement a échoué. Réessaie plus tard."), Toast.LENGTH_LONG).show()
                    return@post
                }
                lancerInstallation(activite, fichier)
            }
        }.start()
    }

    private fun lancerInstallation(activite: Activity, fichier: File) {
        try {
            val uri = FileProvider.getUriForFile(activite, activite.packageName + ".maj", fichier)
            val i = Intent(Intent.ACTION_VIEW)
                    .setDataAndType(uri, "application/vnd.android.package-archive")
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            activite.startActivity(i)
        } catch (e: Exception) {
            Toast.makeText(activite, Textes.t("Impossible de lancer l'installation : {e}", "e" to (e.message ?: "")), Toast.LENGTH_LONG).show()
        }
    }
}
