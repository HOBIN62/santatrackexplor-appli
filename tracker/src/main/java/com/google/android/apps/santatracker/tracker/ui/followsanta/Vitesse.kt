package com.google.android.apps.santatracker.tracker.ui.followsanta

import com.google.android.apps.santatracker.util.AdminClock

/**
 * SantaTrackExplor : quand l'admin accélère le temps (×10, ×60…), le père Noël avance plus vite.
 * Une animation de caméra de N millisecondes réelles correspond alors à N × vitesse millisecondes
 * de l'horloge du suivi : sans cette conversion, la caméra visait un point déjà dépassé et perdait le traîneau.
 */
internal object Vitesse {
    /** Facteur d'accélération du temps (1 sans aperçu admin). */
    val facteur: Float
        get() = if (AdminClock.active) AdminClock.speed.coerceAtLeast(1f) else 1f

    /** Durée réelle (ms) convertie en durée de l'horloge du suivi. */
    fun simule(reelleMs: Int): Long = (reelleMs * facteur).toLong()

    /** Durée de l'horloge du suivi convertie en durée réelle (ms). */
    fun reelle(simuleeMs: Long): Long = (simuleeMs / facteur).toLong()
}
