package com.google.android.apps.santatracker.accueil

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.google.android.apps.santatracker.R
import com.google.android.apps.santatracker.direct.Tournee
import com.google.android.apps.santatracker.util.AdminClock
import org.json.JSONArray

/**
 * Les cartes postales du père Noël (Google Santa Tracker 2026, CC BY) : 60 cartes, une par grande
 * ville survolée. Le 24 décembre, chaque carte arrive dans la boîte aux lettres quand le père Noël
 * passe dans sa ville. Données : assets/cartes/cartes.json (outils/cartes.py).
 */
object Cartes {

    class Carte(val id: String, val ville: String, val etape: Int, private val notes: Map<String, String>) {
        val note: String get() = notes[Textes.langue]?.takeIf { it.isNotBlank() } ?: notes["fr"] ?: ""
    }

    @Volatile private var cache: List<Carte>? = null

    fun toutes(c: Context): List<Carte> {
        cache?.let { return it }
        val l = ArrayList<Carte>()
        try {
            val j = JSONArray(c.assets.open("cartes/cartes.json").bufferedReader().use { it.readText() })
            for (i in 0 until j.length()) {
                val o = j.getJSONObject(i)
                val n = o.getJSONObject("notes")
                l.add(Carte(o.getString("id"), o.getString("ville"), o.getInt("etape"),
                        n.keys().asSequence().associateWith { n.getString(it) }))
            }
        } catch (e: Exception) { }
        cache = l
        return l
    }

    fun image(c: Context, id: String, petite: Boolean = false): Bitmap? = try {
        c.assets.open("cartes/$id.webp").use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { if (petite) inSampleSize = 3 })
        }
    } catch (e: Exception) { null }

    private fun annee() = java.util.Calendar.getInstance().apply { timeInMillis = AdminClock.takeoffTime() }.get(java.util.Calendar.YEAR)
    private fun prefs(c: Context) = c.getSharedPreferences("santatrackexplor_cartes", Context.MODE_PRIVATE)

    /** Les cartes déjà arrivées cette année (le père Noël est passé dans leur ville). */
    fun recues(c: Context, maintenant: Long = AdminClock.now()): Set<String> {
        val gardees = prefs(c).getStringSet("recues_${annee()}", emptySet())!!
        val cartes = toutes(c)
        return when (Tournee.etat(c, maintenant)) {
            // installée après la tournée : l'album commence vide, comme le reste de l'année
            Tournee.Etat.Apres -> if (dejaLa(c, annee())) cartes.map { it.id }.toSet() else gardees
            is Tournee.Etat.EnCours -> {
                val e = Tournee.etapes(c)
                val t = maintenant - AdminClock.routeShift()
                gardees + cartes.filter { e.getOrNull(it.etape)?.let { s -> s.arrivee <= t } == true }.map { it.id }
            }
            // Noël est passé et le compte à rebours vise déjà le suivant : l'album reste plein jusqu'en novembre
            else -> if (Avent.saison(maintenant) < annee()) (if (dejaLa(c, Avent.saison(maintenant))) cartes.map { it.id }.toSet() else emptySet()) else gardees
        }
    }

    /** L'appli était-elle déjà installée pendant la tournée de [an] ? Sinon, l'album commence vide. */
    private fun dejaLa(c: Context, an: Int): Boolean = try {
        val fin = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("Europe/Paris")).apply { clear(); set(an, java.util.Calendar.DECEMBER, 25, 12, 0, 0) }
        c.packageManager.getPackageInfo(c.packageName, 0).firstInstallTime <= fin.timeInMillis
    } catch (e: Exception) { true }

    /** À appeler régulièrement pendant la tournée : annonce chaque nouvelle carte par une notification. */
    fun verifierNouvelles(c: Context) {
        if (Tournee.etat(c) !is Tournee.Etat.EnCours) return
        val p = prefs(c)
        val cle = "recues_${annee()}"
        val avant = p.getStringSet(cle, emptySet())!!
        val maintenant = recues(c)
        val nouvelles = toutes(c).filter { it.id in maintenant && it.id !in avant }
        if (nouvelles.isEmpty()) return
        p.edit().putStringSet(cle, HashSet(maintenant)).apply()
        if (avant.isEmpty() && nouvelles.size > 3) return   // on arrive en cours de route : pas de pluie de notifications
        val derniere = nouvelles.last()
        try {
            Textes.init(c)
            if (Build.VERSION.SDK_INT >= 26) {
                c.getSystemService(NotificationManager::class.java).createNotificationChannel(
                        NotificationChannel(CANAL, Textes.t("Cartes postales du père Noël"), NotificationManager.IMPORTANCE_DEFAULT))
            }
            val pi = PendingIntent.getActivity(c, 77, Intent(c, CarteActivity::class.java).putExtra(CarteActivity.EXTRA_ID, derniere.id)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            val b = NotificationCompat.Builder(c, CANAL)
                    .setSmallIcon(R.drawable.notification_small)
                    .setContentTitle("📮 " + Textes.t("Une carte du père Noël !"))
                    .setContentText(Textes.t("Il t'écrit depuis {ville}.", "ville" to derniere.ville))
                    .setContentIntent(pi).setAutoCancel(true)
            image(c, derniere.id, petite = true)?.let { b.setLargeIcon(it).setStyle(NotificationCompat.BigPictureStyle().bigPicture(it).bigLargeIcon(null as Bitmap?)) }
            NotificationManagerCompat.from(c).notify(NOTIF, b.build())
        } catch (e: SecurityException) { } catch (e: Exception) { }
    }

    private const val CANAL = "cartes_postales"
    private const val NOTIF = 4277
}
