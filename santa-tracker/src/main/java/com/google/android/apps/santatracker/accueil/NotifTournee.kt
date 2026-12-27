package com.google.android.apps.santatracker.accueil

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.google.android.apps.santatracker.R
import com.google.android.apps.santatracker.direct.Tournee
import com.google.android.apps.santatracker.util.AdminClock

/** SantaTrackExplor : les deux notifications du 24 : décollage et fin de tournée. */
class NotifTournee : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        Textes.init(context)
        if (intent.action == ACTION_SPECTACLE) {
            // Android peut livrer ce rappel en retard : une fois le père Noël parti, on ne sort plus l'enfant de son jeu
            AdminClock.init(context)
            val etat = Tournee.etat(context)
            if (etat !is Tournee.Etat.Avant || etat.depart - AdminClock.now() > 60_000L) return
            // 11 s avant le départ : si l'enfant est dans l'appli (un jeu, le calendrier…), on le ramène
            // sur l'accueil pour le spectacle du décollage. Android l'ignore si l'appli n'est pas à l'écran.
            try {
                context.startActivity(Intent(context, AccueilActivity::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP))
            } catch (e: Exception) { }
            return
        }
        val decollage = intent.action == ACTION_DECOLLAGE
        canal(context)
        val ouvrir = PendingIntent.getActivity(context, if (decollage) 31 else 32,
                Intent(context, AccueilActivity::class.java)
                        .putExtra(AccueilActivity.EXTRA_TRACKER, decollage)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val n = NotificationCompat.Builder(context, CANAL)
                .setSmallIcon(R.drawable.notification_small)
                .setContentTitle(if (decollage) Textes.t("🛷 Le père Noël a décollé !") else Textes.t("🎄 Le père Noël est rentré au pôle Nord"))
                .setContentText(if (decollage) Textes.t("Touche pour le suivre ville après ville.") else Textes.t("Tous les cadeaux sont livrés. Joyeux Noël !"))
                .setContentIntent(ouvrir)
                .setAutoCancel(true)
                .setOnlyAlertOnce(true)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .build()
        try {
            (context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).notify(if (decollage) 2431 else ID_FIN, n)
        } catch (e: SecurityException) {
        }
    }

    companion object {
        private const val CANAL = "tournee_24"
        /** Le retour au pôle Nord : le même numéro que le suivi en direct, pour ne l'annoncer qu'une fois. */
        const val ID_FIN = 2432
        private const val ACTION_DECOLLAGE = "fr.generationcineado.santatrackexplor.DECOLLAGE"
        private const val ACTION_FIN = "fr.generationcineado.santatrackexplor.FIN_TOURNEE"
        private const val ACTION_SPECTACLE = "fr.generationcineado.santatrackexplor.SPECTACLE"

        private fun canal(c: Context) {
            if (Build.VERSION.SDK_INT >= 26) {
                c.getSystemService(NotificationManager::class.java).createNotificationChannel(
                        NotificationChannel(CANAL, Textes.t("Le 24 décembre"), NotificationManager.IMPORTANCE_HIGH).apply {
                            description = Textes.t("Décollage et retour du père Noël")
                        })
            }
        }

        /** Programme (ou reprogramme) les deux rappels selon l'horloge de l'appli (admin compris). */
        @JvmStatic
        fun programmer(c: Context) {
            Textes.init(c)
            try {
                AdminClock.init(c)
                val e = Tournee.etapes(c)
                if (e.size < 2) return
                val decalage = AdminClock.routeShift()
                val decollage = AdminClock.toReal(e.first().depart + decalage)
                val fin = AdminClock.toReal(e.last().arrivee + decalage)
                val am = c.getSystemService(AlarmManager::class.java) ?: return
                val maintenant = System.currentTimeMillis()
                fun alarme(action: String, quand: Long, code: Int) {
                    val pi = PendingIntent.getBroadcast(c, code, Intent(c, NotifTournee::class.java).setAction(action),
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
                    am.cancel(pi)
                    if (quand > maintenant) am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, quand, pi)
                }
                alarme(ACTION_SPECTACLE, decollage - 11_500, 40)
                alarme(ACTION_DECOLLAGE, decollage, 41)
                alarme(ACTION_FIN, fin, 42)
            } catch (e: Exception) {
            }
        }
    }
}
