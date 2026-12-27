package com.google.android.apps.santatracker.direct

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import android.view.View
import android.widget.RemoteViews
import com.google.android.apps.santatracker.R
import com.google.android.apps.santatracker.accueil.Textes
import com.google.android.apps.santatracker.util.AdminClock
import java.util.Calendar
import java.util.TimeZone

/**
 * SantaTrackExplor : widget d'accueil.
 * Avant le 24 : J-n puis compte à rebours. Pendant la tournée : ville, prochaine étape,
 * cadeaux et progression. Après : « Joyeux Noël ».
 */
class WidgetTournee : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        majTous(context)
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ACTION_MAJ) {
            majTous(context)
            return
        }
        super.onReceive(context, intent)
    }

    override fun onDisabled(context: Context) {
        context.getSystemService(AlarmManager::class.java)?.cancel(alarme(context))
    }

    companion object {
        private const val ACTION_MAJ = "fr.generationcineado.santatrackexplor.MAJ_WIDGET"

        private fun alarme(context: Context): PendingIntent =
                PendingIntent.getBroadcast(context, 26,
                        Intent(context, WidgetTournee::class.java).setAction(ACTION_MAJ),
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

        @JvmStatic
        fun majTous(context: Context) {
            try {
                AdminClock.init(context)
                val manager = AppWidgetManager.getInstance(context)
                val ids = manager.getAppWidgetIds(ComponentName(context, WidgetTournee::class.java))
                if (ids.isEmpty()) return
                val etat = Tournee.etat(context)
                val vues = vues(context, etat)
                manager.updateAppWidget(ids, vues)
                programmer(context, etat)
            } catch (e: Exception) {
                // un widget ne doit jamais faire planter l'appli
            }
        }

        /** Prochaine mise à jour : à la prochaine arrivée ou au prochain départ pendant la tournée, sinon au bon moment. */
        private fun programmer(context: Context, etat: Tournee.Etat) {
            val reel = System.currentTimeMillis()
            val delai = when (etat) {
                is Tournee.Etat.EnCours -> {
                    val prochain = if (etat.enVol) etat.prochaine?.arrivee else etat.actuelle.depart
                    ((prochain?.let { AdminClock.toReal(it) } ?: 0L) - reel + 1000L).coerceIn(5_000L, 2 * 60 * 1000L)
                }
                is Tournee.Etat.Avant -> {
                    val reste = AdminClock.toReal(etat.depart) - reel
                    when {
                        reste <= 60_000L -> 30_000L
                        reste <= 24 * 3600 * 1000L -> minOf(reste, 30 * 60 * 1000L)
                        else -> minOf(30 * 60 * 1000L, reste - 24 * 3600 * 1000L + 1000)
                    }
                }
                else -> 6 * 3600 * 1000L
            }
            val mini = if (etat is Tournee.Etat.EnCours) 5_000L else 30_000L
            context.getSystemService(AlarmManager::class.java)
                    ?.set(AlarmManager.RTC, reel + delai.coerceAtLeast(mini), alarme(context))
        }

        private fun joursAvant(depart: Long): Int {
            val tz = TimeZone.getTimeZone("Europe/Paris")
            val a = Calendar.getInstance(tz).apply { timeInMillis = AdminClock.now() }
            val b = Calendar.getInstance(tz).apply { timeInMillis = depart }
            fun jour(c: Calendar) = c.get(Calendar.YEAR) * 400 + c.get(Calendar.DAY_OF_YEAR)
            var n = 0
            val c = a.clone() as Calendar
            while (jour(c) < jour(b) && n < 400) { c.add(Calendar.DAY_OF_YEAR, 1); n++ }
            return n
        }

        private fun chrono(v: RemoteViews, cibleSimulee: Long) {
            val base = SystemClock.elapsedRealtime() + (AdminClock.toReal(cibleSimulee) - System.currentTimeMillis())
            v.setChronometer(R.id.w_chrono, base, null, true)
            if (Build.VERSION.SDK_INT >= 24) v.setChronometerCountDown(R.id.w_chrono, true)
            v.setViewVisibility(R.id.w_chrono, View.VISIBLE)
        }

        private fun vues(context: Context, etat: Tournee.Etat): RemoteViews {
            Textes.init(context)
            val v = RemoteViews(context.packageName, R.layout.widget_tournee)
            v.setOnClickPendingIntent(R.id.w_racine, SuiviDirectService.ouvrirAppli(context))
            v.setViewVisibility(R.id.w_chrono, View.GONE)
            v.setViewVisibility(R.id.w_progression, View.GONE)
            v.setViewVisibility(R.id.w_bas, View.GONE)
            when (etat) {
                is Tournee.Etat.Avant -> {
                    val jours = joursAvant(etat.depart)
                    v.setTextViewText(R.id.w_etiquette, Textes.t("Tournée du père Noël"))
                    if (jours >= 1) {
                        v.setTextViewText(R.id.w_titre, if (jours == 1) Textes.t("C'est demain !") else Textes.t("J-{n}", "n" to jours))
                        v.setTextViewText(R.id.w_ligne, Textes.t("avant le départ du pôle Nord"))
                    } else {
                        v.setTextViewText(R.id.w_titre, Textes.t("C'est aujourd'hui !"))
                        v.setTextViewText(R.id.w_ligne, Textes.t("avant le décollage"))
                        chrono(v, etat.depart)
                    }
                }
                is Tournee.Etat.EnCours -> {
                    v.setTextViewText(R.id.w_etiquette, Textes.t("En direct · étape {n} sur {t}", "n" to etat.numero, "t" to etat.total))
                    if (etat.enVol && etat.prochaine != null) {
                        v.setTextViewText(R.id.w_titre, "→ ${etat.prochaine.ville}")
                        v.setTextViewText(R.id.w_ligne, Textes.t("avant l'arrivée"))
                        chrono(v, etat.prochaine.arrivee)
                    } else {
                        v.setTextViewText(R.id.w_titre, etat.actuelle.ville)
                        v.setTextViewText(R.id.w_ligne,
                                etat.prochaine?.let { Textes.t("Ensuite : {ville}", "ville" to it.ville) } ?: Textes.t("Dernière étape !"))
                    }
                    v.setViewVisibility(R.id.w_progression, View.VISIBLE)
                    v.setProgressBar(R.id.w_progression, 1000, etat.progression, false)
                    v.setViewVisibility(R.id.w_bas, View.VISIBLE)
                    v.setTextViewText(R.id.w_bas, Textes.t("🎁 {n} cadeaux", "n" to Tournee.formatCadeaux(etat.cadeaux)))
                }
                Tournee.Etat.Apres -> {
                    v.setTextViewText(R.id.w_etiquette, Textes.t("Tournée terminée"))
                    v.setTextViewText(R.id.w_titre, Textes.t("Joyeux Noël !"))
                    v.setTextViewText(R.id.w_ligne, Textes.t("Rendez-vous le 24 décembre prochain"))
                }
            }
            return v
        }
    }
}
