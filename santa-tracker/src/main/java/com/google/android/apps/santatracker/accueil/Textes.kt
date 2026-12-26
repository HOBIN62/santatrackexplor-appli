package com.google.android.apps.santatracker.accueil

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

/**
 * Les textes de SantaTrackExplor dans la langue du téléphone :
 * français, anglais, espagnol, allemand ou italien (assets/textes/<langue>.json,
 * générés par outils/textes/generer.py). Le français sert de référence et de clé.
 */
object Textes {
    val LANGUES = listOf("fr", "en", "es", "de", "it")
    @Volatile private var charge = false
    var langue = "fr"; private set
    private var ui: JSONObject = JSONObject()
    private var jeux: JSONObject = JSONObject()
    private var histoires: JSONArray = JSONArray()
    private var calendrier: JSONArray = JSONArray()
    /** Le deuxième contenu, une année sur deux (jour → case) : les enfants ne retrouvent pas les mêmes surprises. */
    private var calendrierB: JSONObject = JSONObject()
    private var lettre: JSONObject = JSONObject()
    private var histoiresFr: JSONArray = JSONArray()

    fun init(c: Context) {
        if (charge) return
        synchronized(this) {
            if (charge) return
            val choisie = c.getSharedPreferences("santatrackexplor_accueil", Context.MODE_PRIVATE).getString("langue", null)
            val l = choisie ?: Locale.getDefault().language
            langue = if (l in LANGUES) l else if (choisie == null && l != "fr") "en" else "fr"
            val fr = lire(c, "fr")
            val j = if (langue == "fr") fr else (lire(c, langue) ?: fr)
            if (j != null) {
                ui = j.optJSONObject("ui") ?: JSONObject()
                jeux = j.optJSONObject("jeux") ?: JSONObject()
                histoires = j.optJSONArray("histoires") ?: JSONArray()
                calendrier = j.optJSONArray("calendrier") ?: JSONArray()
                calendrierB = j.optJSONObject("calendrier_b") ?: JSONObject()
                lettre = j.optJSONObject("lettre") ?: JSONObject()
            }
            histoiresFr = fr?.optJSONArray("histoires") ?: JSONArray()
            charge = true
        }
    }

    /** Change la langue (null = celle du téléphone) ; l'appli redémarre ensuite. */
    fun choisir(c: Context, l: String?) {
        c.getSharedPreferences("santatrackexplor_accueil", Context.MODE_PRIVATE).edit().apply {
            if (l == null) remove("langue") else putString("langue", l)
        }.commit()
        charge = false
    }

    private fun lire(c: Context, l: String): JSONObject? = try {
        JSONObject(c.assets.open("textes/$l.json").bufferedReader().use { it.readText() })
    } catch (e: Exception) { null }

    /** Traduit un texte de l'interface (clé = le texte français). Les {x} sont remplacés par les valeurs données. */
    fun t(fr: String, vararg valeurs: Pair<String, Any>): String {
        var s = ui.optString(fr, fr)
        for ((k, v) in valeurs) s = s.replace("{$k}", v.toString())
        return s
    }

    fun titreJeu(cle: String, defaut: String) = jeux.optJSONObject(cle)?.optString("titre", defaut) ?: defaut
    fun descJeu(cle: String, defaut: String) = jeux.optJSONObject(cle)?.optString("desc", defaut) ?: defaut

    class HistoireTexte(val titre: String, val resume: String, val texte: String)
    fun histoire(i: Int): HistoireTexte {
        val o = histoires.optJSONObject(i) ?: histoiresFr.optJSONObject(i) ?: JSONObject()
        return HistoireTexte(o.optString("titre"), o.optString("resume"), o.optString("texte"))
    }
    val nbHistoires get() = histoires.length().coerceAtLeast(histoiresFr.length())

    /** La surprise d'une case du calendrier (1 à 24) ; l'admin du site peut la remplacer. */
    fun caseCalendrier(jour: Int): JSONObject = Distant.caseCalendrier(jour)
            ?: (if (Avent.saison() % 2 == 1) calendrierB.optJSONObject(jour.toString()) else null)
            ?: (calendrier.optJSONObject(jour - 1) ?: JSONObject())

    fun lettre(): JSONObject = lettre
}
