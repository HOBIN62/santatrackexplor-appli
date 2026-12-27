package com.google.android.apps.santatracker.direct

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.google.android.apps.santatracker.R
import com.google.android.apps.santatracker.accueil.Textes
import com.google.android.apps.santatracker.util.AdminClock
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * SantaTrackExplor : suivi en direct de la tournée sur l'écran de verrouillage.
 * Notification continue mise à jour toutes les 10 secondes (ville, prochaine étape,
 * compte à rebours, cadeaux, progression). S'arrête toute seule à l'atterrissage.
 */
class SuiviDirectService : Service() {

    private val handler = Handler(Looper.getMainLooper())
    private val boucle = object : Runnable {
        override fun run() {
            if (!actualiser()) return
            handler.postDelayed(this, 10_000L)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        AdminClock.init(this)
        creerCanal(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_ARRETER) {
            // hors tournée, ne rien retenir : sinon le suivi ne démarrerait pas tout seul l'an prochain
            if (Tournee.proche(this, AVANCE)) prefs(this).edit().putLong(PREF_ARRETE, AdminClock.takeoffTime()).apply()
            arreter()
            return START_NOT_STICKY
        }
        val n = construire(this, Tournee.etat(this))
        try {
            if (Build.VERSION.SDK_INT >= 34) {
                startForeground(ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
            } else {
                startForeground(ID, n)
            }
        } catch (e: Exception) {
            stopSelf()
            return START_NOT_STICKY
        }
        handler.removeCallbacks(boucle)
        handler.post(boucle)
        return START_STICKY
    }

    override fun onDestroy() {
        handler.removeCallbacks(boucle)
        super.onDestroy()
    }

    /** Met à jour la notification et les widgets. Faux si le service s'est arrêté. */
    private fun actualiser(): Boolean {
        Textes.init(this)
        val etat = Tournee.etat(this)
        WidgetTournee.majTous(this)
        com.google.android.apps.santatracker.accueil.Cartes.verifierNouvelles(this)
        val nm = getSystemService(NotificationManager::class.java)
        if (etat is Tournee.Etat.Apres) {
            arreter()
            nm.notify(ID_FIN, NotificationCompat.Builder(this, CANAL)
                    .setSmallIcon(R.drawable.notification_small)
                    .setContentTitle(Textes.t("Le père Noël est rentré au pôle Nord 🎅"))
                    .setContentText(Textes.t("Joyeux Noël ! Rendez-vous l'année prochaine."))
                    .setContentIntent(ouvrirAppli(this))
                    .setAutoCancel(true)
                    .setOnlyAlertOnce(true)
                    .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                    .build())
            return false
        }
        // relancé par Android longtemps après Noël (ou horloge de l'admin remise à l'heure) : on s'arrête
        if (!Tournee.proche(this, AVANCE)) {
            arreter()
            return false
        }
        nm.notify(ID, construire(this, etat))
        return true
    }

    private fun arreter() {
        handler.removeCallbacks(boucle)
        if (Build.VERSION.SDK_INT >= 24) stopForeground(STOP_FOREGROUND_REMOVE) else @Suppress("DEPRECATION") stopForeground(true)
        stopSelf()
        WidgetTournee.majTous(this)
    }

    companion object {
        const val CANAL = "suivi_direct"
        const val ID = 2412
        const val ID_FIN = com.google.android.apps.santatracker.accueil.NotifTournee.ID_FIN
        /** Le suivi ne tourne qu'à partir de deux heures avant le départ. */
        private const val AVANCE = 2 * 60 * 60 * 1000L
        const val ACTION_ARRETER = "fr.generationcineado.santatrackexplor.ARRETER_SUIVI"
        private const val PREF_ARRETE = "suivi_arrete_pour"

        private fun prefs(c: Context) = c.getSharedPreferences("santatrackexplor_direct", Context.MODE_PRIVATE)

        /** Lancé à la main (menu) : démarre même si on l'avait arrêté. */
        @JvmStatic
        fun demarrer(context: Context) {
            AdminClock.init(context); Textes.init(context)
            if (!Tournee.proche(context, AVANCE)) {
                val etat = Tournee.etat(context)
                val msg = if (etat is Tournee.Etat.Avant)
                    Textes.t("Le suivi en direct démarrera le 24 décembre, au départ du père Noël.")
                else Textes.t("La tournée est terminée. Rendez-vous le 24 décembre !")
                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                return
            }
            prefs(context).edit().remove(PREF_ARRETE).apply()
            lancer(context)
            Toast.makeText(context, Textes.t("Suivi en direct activé sur l'écran de verrouillage"), Toast.LENGTH_SHORT).show()
        }

        /** À l'ouverture de l'appli : démarre tout seul pendant la tournée (sauf si arrêté). */
        @JvmStatic
        fun demarrerSiTournee(context: Context) {
            try {
                AdminClock.init(context)
                if (prefs(context).getLong(PREF_ARRETE, 0L) == AdminClock.takeoffTime()) return
                if (Tournee.proche(context)) lancer(context)
            } catch (e: Exception) {
                // jamais bloquer l'ouverture de l'appli
            }
        }

        private fun lancer(context: Context) {
            try {
                ContextCompat.startForegroundService(context, Intent(context, SuiviDirectService::class.java))
            } catch (e: Exception) {
            }
        }

        fun creerCanal(context: Context) {
            Textes.init(context)
            if (Build.VERSION.SDK_INT >= 26) {
                val canal = NotificationChannel(CANAL, Textes.t("Suivi en direct du père Noël"), NotificationManager.IMPORTANCE_LOW)
                canal.description = Textes.t("Position du père Noël sur l'écran de verrouillage le 24 décembre")
                canal.lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                canal.setShowBadge(false)
                context.getSystemService(NotificationManager::class.java).createNotificationChannel(canal)
            }
        }

        fun ouvrirAppli(context: Context): PendingIntent {
            val i = Intent(context, com.google.android.apps.santatracker.accueil.AccueilActivity::class.java)
                    .putExtra(com.google.android.apps.santatracker.accueil.AccueilActivity.EXTRA_TRACKER, true)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            return PendingIntent.getActivity(context, 24, i,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        }

        private fun heure(ms: Long): String =
                SimpleDateFormat("HH:mm", Locale.FRANCE).format(Date(ms))

        fun construire(context: Context, etat: Tournee.Etat): Notification {
            Textes.init(context)
            val stop = PendingIntent.getService(context, 25,
                    Intent(context, SuiviDirectService::class.java).setAction(ACTION_ARRETER),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            val b = NotificationCompat.Builder(context, CANAL)
                    .setSmallIcon(R.drawable.notification_small)
                    .setOngoing(true)
                    .setOnlyAlertOnce(true)
                    .setSilent(true)
                    .setCategory(NotificationCompat.CATEGORY_PROGRESS)
                    .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                    .setContentIntent(ouvrirAppli(context))
                    .addAction(0, Textes.t("Arrêter le suivi"), stop)

            when (etat) {
                is Tournee.Etat.Avant -> {
                    b.setContentTitle(Textes.t("🎅 Le père Noël se prépare au pôle Nord"))
                            .setContentText(Textes.t("Décollage à {h}", "h" to heure(etat.depart)))
                            .setWhen(AdminClock.toReal(etat.depart))
                            .setUsesChronometer(true)
                            .setShowWhen(true)
                    if (Build.VERSION.SDK_INT >= 24) b.setChronometerCountDown(true)
                }
                is Tournee.Etat.EnCours -> {
                    val titre = if (etat.enVol && etat.prochaine != null)
                        Textes.t("🛷 En route vers {ville}", "ville" to etat.prochaine.ville)
                    else Textes.t("🎅 Le père Noël est à {ville}", "ville" to etat.actuelle.ville)
                    val texte = if (etat.enVol && etat.prochaine != null)
                        Textes.t("Arrivée à {h}", "h" to heure(etat.prochaine.arrivee)) + " · " + Tournee.nomVille(etat.prochaine)
                    else if (etat.prochaine != null)
                        Textes.t("Prochaine étape : {ville}", "ville" to etat.prochaine.ville)
                    else Textes.t("Dernière étape !")
                    val cadeaux = Textes.t("🎁 {n} cadeaux distribués", "n" to Tournee.formatCadeaux(etat.cadeaux))
                    b.setContentTitle(titre)
                            .setContentText(texte)
                            .setSubText(Textes.t("Étape {n} sur {t}", "n" to etat.numero, "t" to etat.total))
                            .setProgress(1000, etat.progression, false)
                            .setStyle(NotificationCompat.BigTextStyle().bigText("$texte\n$cadeaux"))
                    val cible = if (etat.enVol) etat.prochaine?.arrivee else etat.actuelle.depart
                    if (cible != null) {
                        b.setWhen(AdminClock.toReal(cible)).setUsesChronometer(true).setShowWhen(true)
                        if (Build.VERSION.SDK_INT >= 24) b.setChronometerCountDown(true)
                    }
                }
                Tournee.Etat.Apres -> {
                    b.setContentTitle(Textes.t("Le père Noël est rentré au pôle Nord 🎅"))
                            .setContentText(Textes.t("Joyeux Noël !"))
                }
            }
            return b.build()
        }
    }
}
