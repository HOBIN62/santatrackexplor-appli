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
import com.google.android.apps.santatracker.util.AdminClock
import java.util.Calendar

/**
 * Le rappel du calendrier, éteint tant qu'un parent ne l'a pas activé : du 1er au 24 décembre, à 17 h,
 * une notification si la porte du jour n'a pas été ouverte. Elle ne dévoile jamais la surprise.
 */
class RappelAvent : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        // téléphone redémarré ou appli mise à jour : Android a oublié l'alarme, on la remet
        if (intent.action == ACTION && actif(context)) try { annoncer(context) } catch (e: Exception) { }
        programmer(context)
        // le décollage et le retour du 24 aussi (la télé n'a pas ces notifications)
        if (!Tele.estTele(context)) NotifTournee.programmer(context)
    }

    private fun annoncer(c: Context) {
        AdminClock.init(c); Textes.init(c); Distant.init(c)
        val j = Avent.porteDuJour(c) ?: return
        val nm = c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) nm.createNotificationChannel(
                NotificationChannel(CANAL, Textes.t("Rappel du calendrier"), NotificationManager.IMPORTANCE_DEFAULT))
        val ouvrir = PendingIntent.getActivity(c, 51, Intent(c, CalendrierActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        nm.notify(NOTIF, NotificationCompat.Builder(c, CANAL)
                .setSmallIcon(R.drawable.notification_small)
                .setContentTitle("🎁 " + Textes.t("Ta case du {j} t'attend !", "j" to j))
                .setContentText(Textes.t("Touche pour ouvrir ta porte et découvrir la surprise."))
                .setContentIntent(ouvrir).setAutoCancel(true).build())
    }

    companion object {
        private const val ACTION = "fr.generationcineado.santatrackexplor.RAPPEL_AVENT"
        private const val CANAL = "rappel_avent"
        private const val NOTIF = 2433
        private const val HEURE = 17

        private fun prefs(c: Context) = c.getSharedPreferences("santatrackexplor_accueil", Context.MODE_PRIVATE)
        fun actif(c: Context) = prefs(c).getBoolean("rappel_avent", false)

        fun activer(c: Context, oui: Boolean) {
            prefs(c).edit().putBoolean("rappel_avent", oui).apply()
            programmer(c)
        }

        /** La porte vient d'être ouverte : le rappel affiché n'a plus de raison d'être. */
        fun effacer(c: Context) {
            try { (c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).cancel(NOTIF) } catch (e: Exception) { }
        }

        /** Le prochain rappel après [maintenant] : 17 h, un jour entre le 1er et le 24 décembre. */
        fun prochain(maintenant: Long): Long {
            val k = Calendar.getInstance().apply {
                timeInMillis = maintenant
                set(Calendar.HOUR_OF_DAY, HEURE); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
            }
            if (k.timeInMillis <= maintenant) k.add(Calendar.DAY_OF_MONTH, 1)
            if (k.get(Calendar.MONTH) != Calendar.DECEMBER || k.get(Calendar.DAY_OF_MONTH) > 24) {
                if (k.get(Calendar.MONTH) == Calendar.DECEMBER) k.add(Calendar.YEAR, 1)
                k.set(k.get(Calendar.YEAR), Calendar.DECEMBER, 1)
            }
            return k.timeInMillis
        }

        fun programmer(c: Context) {
            try {
                val am = c.getSystemService(Context.ALARM_SERVICE) as AlarmManager
                val pi = PendingIntent.getBroadcast(c, 50, Intent(c, RappelAvent::class.java).setAction(ACTION),
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
                am.cancel(pi)
                if (actif(c)) am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, prochain(System.currentTimeMillis()), pi)
            } catch (e: Exception) { }
        }
    }
}
