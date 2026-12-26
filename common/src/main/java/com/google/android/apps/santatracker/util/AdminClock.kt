package com.google.android.apps.santatracker.util

import android.content.Context
import android.content.SharedPreferences
import java.util.Calendar
import java.util.TimeZone

/**
 * SantaTrackExplor : horloge de l'appli.
 *
 * - Calcule les dates de la tournée de l'année en cours (24 déc. 11 h → 25 déc. 12 h, heure de Paris).
 * - Permet à l'espace admin de simuler une autre heure et d'accélérer le temps.
 *   heure simulée = cible + (heure réelle − ancre) × vitesse
 */
object AdminClock {

    private const val PREFS = "santatrackexplor_admin"
    private const val KEY_ACTIVE = "active"
    private const val KEY_ANCHOR = "anchor"
    private const val KEY_TARGET = "target"
    private const val KEY_SPEED = "speed"

    /** Départ de l'itinéraire Google d'origine (24/12/2017 10:00 UTC). */
    const val ORIGINAL_TAKEOFF_MS = 1798106400000L  // décollage de l'itinéraire 2026 : 24 déc. 11h (Paris)
    /** Durée de la tournée : 25 heures. */
    const val TOUR_DURATION_MS = 25L * 3600 * 1000

    private var prefs: SharedPreferences? = null

    @Volatile var active = false
        private set
    @Volatile private var anchor = 0L
    @Volatile private var target = 0L
    @Volatile var speed = 1f
        private set

    @JvmStatic
    fun init(context: Context) {
        prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        load()
    }

    private fun load() {
        val p = prefs ?: return
        active = p.getBoolean(KEY_ACTIVE, false)
        anchor = p.getLong(KEY_ANCHOR, 0L)
        target = p.getLong(KEY_TARGET, 0L)
        speed = p.getFloat(KEY_SPEED, 1f).takeIf { it > 0f } ?: 1f
    }

    /** Heure réelle du téléphone. */
    @JvmStatic
    fun realNow(): Long = System.currentTimeMillis()

    /** Heure utilisée par toute l'appli (simulée si l'admin l'a demandé). */
    @JvmStatic
    fun now(): Long = transform(realNow())

    @JvmStatic
    fun transform(real: Long): Long =
            if (active) target + ((real - anchor) * speed.toDouble()).toLong() else real

    /** Inverse de [transform] : heure réelle correspondant à une heure simulée. */
    @JvmStatic
    fun toReal(simulated: Long): Long =
            if (active) anchor + ((simulated - target) / speed.toDouble()).toLong() else simulated

    @JvmStatic
    fun set(targetTime: Long, newSpeed: Float) {
        prefs?.edit()
                ?.putBoolean(KEY_ACTIVE, true)
                ?.putLong(KEY_ANCHOR, realNow())
                ?.putLong(KEY_TARGET, targetTime)
                ?.putFloat(KEY_SPEED, if (newSpeed > 0f) newSpeed else 1f)
                ?.commit()
        load()
    }

    @JvmStatic
    fun clear() {
        prefs?.edit()?.putBoolean(KEY_ACTIVE, false)?.commit()
        load()
    }

    /**
     * Départ de la tournée (24 décembre 11 h, heure de Paris) de l'année à afficher :
     * l'année en cours, ou la suivante si la tournée de cette année est terminée.
     */
    @JvmStatic
    fun takeoffTime(): Long {
        val real = now()  // heure simulée si l'admin en a réglé une, sinon l'heure réelle
        val cal = Calendar.getInstance(TimeZone.getTimeZone("Europe/Paris"))
        cal.timeInMillis = real
        var year = cal.get(Calendar.YEAR)
        if (real > takeoffOfYear(year) + TOUR_DURATION_MS + 6 * 3600 * 1000L) {
            year += 1
        }
        return takeoffOfYear(year)
    }

    @JvmStatic
    fun landingTime(): Long = takeoffTime() + TOUR_DURATION_MS

    /** Décalage à ajouter aux horaires de l'itinéraire (calé sur le décollage 2026). */
    @JvmStatic
    fun routeShift(): Long = takeoffTime() - ORIGINAL_TAKEOFF_MS

    private fun takeoffOfYear(year: Int): Long {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("Europe/Paris"))
        cal.clear()
        cal.set(year, Calendar.DECEMBER, 24, 11, 0, 0)
        return cal.timeInMillis
    }
}
