package com.google.android.apps.santatracker.accueil

import android.content.Context
import com.google.android.apps.santatracker.util.AdminClock
import java.util.Calendar
import java.util.TimeZone

/**
 * Le calendrier de l'avent : quelle saison on vit, quelles portes l'enfant a ouvertes.
 * Une saison va de novembre à octobre : en novembre, toutes les portes se referment pour le Noël suivant.
 */
object Avent {
    private const val PREFS = "santatrackexplor_accueil"
    /** Avant la version 6.2.77, les cases vues étaient gardées sans année : elles comptent pour Noël 2026. */
    private const val ANCIENNE_CLE = "cases_vues"
    private const val PREMIERE_SAISON = 2026

    private fun paris(ms: Long): Calendar = Calendar.getInstance(TimeZone.getTimeZone("Europe/Paris")).apply { timeInMillis = ms }

    /** L'année du Noël auquel appartient cette date. */
    fun saison(ms: Long = AdminClock.now()): Int {
        val c = paris(ms)
        return if (c.get(Calendar.MONTH) >= Calendar.NOVEMBER) c.get(Calendar.YEAR) else c.get(Calendar.YEAR) - 1
    }

    /** Le jour de décembre (1 à 31), 0 en novembre, 32 le reste de l'année (Noël est passé). */
    fun jour(ms: Long): Int {
        val c = paris(ms)
        return when (c.get(Calendar.MONTH)) {
            Calendar.DECEMBER -> c.get(Calendar.DAY_OF_MONTH)
            Calendar.NOVEMBER -> 0
            else -> 32
        }
    }

    private fun prefs(c: Context) = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** Les portes ouvertes par l'enfant cette saison. */
    fun ouvertes(c: Context, ms: Long = AdminClock.now()): Set<String> {
        val s = saison(ms)
        return prefs(c).getStringSet("cases_vues_$s", null)
                ?: (if (s == PREMIERE_SAISON) prefs(c).getStringSet(ANCIENNE_CLE, null) else null)
                ?: emptySet()
    }

    fun marquerOuverte(c: Context, jour: Int, ms: Long = AdminClock.now()) {
        prefs(c).edit().putStringSet("cases_vues_${saison(ms)}", HashSet(ouvertes(c, ms)).apply { add(jour.toString()) }).apply()
    }

    /** Espace admin : toutes les portes se referment. */
    fun toutRefermer(c: Context) {
        val e = prefs(c).edit()
        prefs(c).all.keys.filter { it.startsWith(ANCIENNE_CLE) }.forEach { e.remove(it) }
        e.apply()
    }

    /** La porte d'aujourd'hui si elle attend encore d'être ouverte, sinon null. */
    fun porteDuJour(c: Context, ms: Long = AdminClock.now()): Int? {
        val j = jour(ms)
        return if (j in 1..24 && Distant.caseOuverte(j, ms) && j.toString() !in ouvertes(c, ms)) j else null
    }

    /** Le jeu caché derrière la porte d'aujourd'hui ne se montre nulle part avant l'ouverture. */
    fun encoreCache(c: Context, jeu: Catalogue.Jeu, ms: Long = AdminClock.now()): Boolean {
        val j = porteDuJour(c, ms) ?: return false
        return Catalogue.jour(jeu) == j
    }
}
