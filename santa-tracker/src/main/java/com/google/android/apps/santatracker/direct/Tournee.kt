package com.google.android.apps.santatracker.direct

import android.content.Context
import com.google.android.apps.santatracker.R
import com.google.android.apps.santatracker.util.AdminClock
import org.json.JSONObject

/**
 * SantaTrackExplor : état de la tournée à un instant donné (pour la notification en direct
 * et le widget). Lit l'itinéraire de l'appli et recale ses horaires sur l'année en cours.
 */
object Tournee {

    class Etape(val ville: String, val pays: String, val arrivee: Long, val depart: Long, val cadeaux: Long,
                val lat: Double = 0.0, val lng: Double = 0.0)

    sealed class Etat {
        /** Avant le départ. [depart] = heure (simulée) du décollage. */
        class Avant(val depart: Long) : Etat()

        /**
         * Pendant la tournée.
         * [actuelle] = ville où il est posé (ou qu'il vient de quitter si [enVol]).
         */
        class EnCours(
                val actuelle: Etape,
                val prochaine: Etape?,
                val enVol: Boolean,
                val cadeaux: Long,
                val numero: Int,
                val total: Int,
                /** 0..1000 */
                val progression: Int
        ) : Etat()

        /** Tournée terminée. */
        object Apres : Etat()
    }

    @Volatile private var cache: List<Etape>? = null

    fun etapes(context: Context): List<Etape> {
        cache?.let { return it }
        val liste = ArrayList<Etape>()
        try {
            val texte = context.resources.openRawResource(R.raw.santa_route)
                    .bufferedReader(Charsets.UTF_8).use { it.readText() }
            val dest = JSONObject(texte).getJSONArray("destinations")
            for (i in 0 until dest.length()) {
                val d = dest.getJSONObject(i)
                liste.add(Etape(
                        d.optString("city"),
                        d.optString("region"),
                        d.optLong("arrival"),
                        d.optLong("departure"),
                        d.optLong("presentsDelivered"),
                        d.optJSONObject("location")?.optDouble("lat") ?: 0.0,
                        d.optJSONObject("location")?.optDouble("lng") ?: 0.0))
            }
        } catch (e: Exception) {
            // itinéraire illisible : liste vide
        }
        cache = liste
        return liste
    }

    /** Heure de décollage (simulée), même sans itinéraire. */
    fun decollage(): Long = AdminClock.takeoffTime()

    fun etat(context: Context, maintenant: Long = AdminClock.now()): Etat {
        val e = etapes(context)
        if (e.size < 2) return Etat.Avant(decollage())
        val decalage = AdminClock.routeShift()
        val t = maintenant - decalage
        val premier = e.first()
        val dernier = e.last()
        if (t < premier.depart) return Etat.Avant(premier.depart + decalage)
        // SantaTrackExplor : dès l'arrivée au pôle Nord, la tournée est finie (plus de bouton ni de carte)
        if (t >= dernier.arrivee) return Etat.Apres

        // Dernière étape atteinte
        var i = 0
        for (k in 1 until e.size) {
            if (e[k].arrivee <= t) i = k else break
        }
        val ici = e[i]
        val suivante = e.getOrNull(i + 1)
        val enVol = i == 0 || t >= ici.depart
        val cadeaux = if (enVol && suivante != null) {
            val duree = (suivante.arrivee - ici.depart).coerceAtLeast(1)
            val f = ((t - ici.depart).toDouble() / duree).coerceIn(0.0, 1.0)
            ici.cadeaux + ((suivante.cadeaux - ici.cadeaux) * f).toLong()
        } else ici.cadeaux
        val debut = premier.depart
        val fin = dernier.arrivee
        val prog = (((t - debut).toDouble() / (fin - debut).coerceAtLeast(1)) * 1000).toInt().coerceIn(0, 1000)
        fun recale(x: Etape) = Etape(x.ville, x.pays, x.arrivee + decalage, x.depart + decalage, x.cadeaux, x.lat, x.lng)
        return Etat.EnCours(recale(ici), suivante?.let { recale(it) }, enVol, cadeaux, i, e.size - 1, prog)
    }

    /** Vrai si la tournée est en cours ou commence dans moins de [avantMs]. */
    fun proche(context: Context, avantMs: Long = 60 * 60 * 1000L): Boolean =
            when (val s = etat(context)) {
                is Etat.EnCours -> true
                is Etat.Avant -> s.depart - AdminClock.now() <= avantMs
                else -> false
            }

    fun nomVille(e: Etape): String = if (e.pays.isNotEmpty() && e.pays != e.ville) "${e.ville}, ${e.pays}" else e.ville

    fun formatCadeaux(n: Long): String = String.format(java.util.Locale(com.google.android.apps.santatracker.accueil.Textes.langue), "%,d", n).replace(' ', ' ').replace(' ', ' ')
}
