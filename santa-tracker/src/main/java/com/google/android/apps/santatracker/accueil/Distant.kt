package com.google.android.apps.santatracker.accueil

import android.content.Context
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Ce que l'admin du site (noel.generationcineado.fr/admin) envoie à l'appli :
 * un message aux familles, des cases du calendrier modifiées, des jeux ou des cases ouverts/fermés.
 * Lu au démarrage, gardé en mémoire et sur le téléphone (pour marcher sans Internet).
 */
object Distant {
    const val URL_CONFIG = "https://noel.generationcineado.fr/api/appli.php"
    private const val PREFS = "santatrackexplor_distant"
    @Volatile private var config: JSONObject = JSONObject()
    @Volatile private var charge = false
    @Volatile var derniereMaj = 0L; private set
    /** Réglage de test de l'admin de l'appli : tout est ouvert sur ce téléphone. */
    @Volatile var testLocal = false

    fun init(c: Context) {
        if (charge) return
        val p = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        config = try { JSONObject(p.getString("config", "{}")!!) } catch (e: Exception) { JSONObject() }
        derniereMaj = p.getLong("quand", 0L)
        testLocal = c.getSharedPreferences("santatrackexplor_accueil", Context.MODE_PRIVATE).getBoolean("test_tout_ouvert", false)
        charge = true
    }

    /** Recharge depuis le site (en tâche de fond) ; [fini] est appelé sur le fil principal si ça a changé. */
    fun actualiser(c: Context, fini: ((Boolean) -> Unit)? = null) {
        init(c)
        val app = c.applicationContext
        Thread {
            var ok = false
            try {
                val cx = URL(URL_CONFIG + "?t=" + System.currentTimeMillis() / 60000).openConnection() as HttpURLConnection
                cx.connectTimeout = 6000; cx.readTimeout = 6000
                cx.setRequestProperty("Accept", "application/json")
                if (cx.responseCode == 200) {
                    val texte = cx.inputStream.bufferedReader().use { it.readText() }
                    val j = JSONObject(texte)
                    config = j
                    derniereMaj = System.currentTimeMillis()
                    app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                            .putString("config", texte).putLong("quand", derniereMaj).apply()
                    ok = true
                }
                cx.disconnect()
            } catch (e: Exception) { }
            if (fini != null) android.os.Handler(android.os.Looper.getMainLooper()).post { fini(ok) }
        }.start()
    }

    /** Le message aux familles affiché sur l'accueil (null = aucun). */
    fun message(): String? {
        val m = config.optJSONObject("message") ?: return null
        if (!m.optBoolean("actif", false)) return null
        val parLangue = m.optJSONObject("textes")?.optString(Textes.langue, "")
        val t = if (!parLangue.isNullOrBlank()) parLangue else m.optString("texte", "")
        return t.takeIf { it.isNotBlank() }
    }

    /** Une case du calendrier remplacée depuis l'admin du site. */
    fun caseCalendrier(jour: Int): JSONObject? {
        val o = config.optJSONObject("calendrier")?.optJSONObject(jour.toString()) ?: return null
        return if (o.optString("type").isNotBlank()) o else null
    }

    /** « ouvert », « ferme » ou null (= selon la date). */
    fun etatJeu(cle: String): String? = config.optJSONObject("jeux")?.optString(cle, "")?.takeIf { it == "ouvert" || it == "ferme" }
    fun etatCase(jour: Int): String? = config.optJSONObject("cases")?.optString(jour.toString(), "")?.takeIf { it == "ouvert" || it == "ferme" }
    fun toutOuvert(): Boolean = testLocal || config.optBoolean("tout_ouvrir", false)

    /** Une case du calendrier est-elle ouverte ? (site, test, sinon : à partir de son jour de décembre) */
    fun caseOuverte(jour: Int, maintenant: Long): Boolean {
        etatCase(jour)?.let { return it == "ouvert" }
        if (toutOuvert()) return true
        val c = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("Europe/Paris")).apply { timeInMillis = maintenant }
        return when (c.get(java.util.Calendar.MONTH)) {
            java.util.Calendar.DECEMBER -> c.get(java.util.Calendar.DAY_OF_MONTH) >= jour
            java.util.Calendar.NOVEMBER -> false
            else -> true
        }
    }
}
