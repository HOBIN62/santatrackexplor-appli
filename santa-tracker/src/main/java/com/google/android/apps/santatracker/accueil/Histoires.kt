package com.google.android.apps.santatracker.accueil

/**
 * Les histoires du soir du pôle Nord (textes originaux SantaTrackExplor).
 * Les textes sont dans assets/textes/<langue>.json ; ici, seulement la couleur et le dessin de chaque histoire.
 */
object Histoires {

    class Histoire(val titre: String, val resume: String, val couleur: Int, val carte: String, val texte: String)

    private val apparence = listOf(
            0xFF2F7BFF.toInt() to "snowflake",
            0xFF2E9E5A.toInt() to "@dasherdancer",
            0xFFE53950.toInt() to "santaselfie",
            0xFF12B8A6.toInt() to "penguindash",
            0xFFFF8A3D.toInt() to "glider",
            0xFF8C3DD6.toInt() to "jamband")

    val toutes: List<Histoire>
        get() = (0 until Textes.nbHistoires).map { i ->
            val t = Textes.histoire(i)
            val (c, carte) = apparence[i % apparence.size]
            Histoire(t.titre, t.resume, c, carte, t.texte)
        }
}
