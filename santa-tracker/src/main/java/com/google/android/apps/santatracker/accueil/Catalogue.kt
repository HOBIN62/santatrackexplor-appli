package com.google.android.apps.santatracker.accueil

import androidx.annotation.ColorRes
import androidx.annotation.StringRes
import com.google.android.apps.santatracker.R

/** SantaTrackExplor : liste des jeux de l'accueil (dessins et jeux de Google). */
object Catalogue {

    /** Couleurs du village Google. */
    const val CIEL = 0xFF00C6ED.toInt()
    const val VIOLET = 0xFF8C3DD6.toInt()
    const val ROSE = 0xFFFF4C8B.toInt()
    const val VERT = 0xFF30B443.toInt()
    const val ORANGE = 0xFFFFA21F.toInt()
    const val BLEU = 0xFF3D6BFF.toInt()
    const val TURQUOISE = 0xFF12B8A6.toInt()
    const val JAUNE = 0xFFFFCD2E.toInt()
    const val NUIT = 0xFF253A8C.toInt()

    sealed class Jeu(val titre: String, val carte: String, val couleur: Int, val nouveau: Boolean)

    /** Jeu du site Google 2026, copié dans l'appli. */
    class Web(titre: String, val scene: String, couleur: Int, val paysage: Boolean, nouveau: Boolean = false,
              carte: String = scene) : Jeu(titre, carte, couleur, nouveau)

    /** Jeu Android de Google (module de l'appli). */
    class Natif(@StringRes val titreRes: Int, titre: String, carte: String, couleur: Int,
                @StringRes val module: Int, @ColorRes val fondSplash: Int, val paysage: Boolean,
                val classe: String) : Jeu(titre, carte, couleur, false)

    val jouer: List<Jeu> = listOf(
            Web("Elf Express", "elfexpress", NUIT, true, nouveau = true, carte = "_generic"),
            Web("La descente en skis du lutin", "elfski", CIEL, false),
            Web("La promenade du pingouin", "penguindash", BLEU, false),
            Web("Le cadeau rebondissant", "presentbounce", TURQUOISE, true),
            Web("Le lâcher de cadeaux", "presentdrop", VIOLET, true),
            Web("Tempête de boules de neige", "snowball", CIEL, false),
            Web("Dodgeball de neige", "snowdodgeball", ROSE, true),
            Web("Concours d'emballage", "wrapbattle", NUIT, false),
            Web("La fabrique à toute vitesse", "buildandbolt", JAUNE, true),
            Web("La course de Rudolphe", "racer", VERT, true),
            Web("La course du renne", "runner", ORANGE, true),
            Web("Le lutin en parachute", "glider", CIEL, true),
            Web("Le lance-cadeaux", "boatload", BLEU, true),
            Web("La soufflerie", "windtunnel", VIOLET, false),
            Web("Le groupe des lutins", "jamband", ROSE, true)
    )

    val android: List<Jeu> = listOf(
            Natif(R.string.rocket, "Le traîneau-fusée", "@rocketsleigh", NUIT, R.string.feature_rocket_sleigh,
                    R.color.rocket_sleigh_splash_screen_background, true,
                    "com.google.android.apps.santatracker.rocketsleigh.RocketSleighActivity"),
            Natif(R.string.swimming, "La nage du pingouin", "@penguinswim", CIEL, R.string.feature_penguin_swim,
                    R.color.penguin_swim_splash_screen_background, false,
                    "com.google.android.apps.santatracker.doodles.penguinswim.PenguinSwimActivity"),
            Natif(R.string.running, "La course des boules de neige", "@snowballrun", BLEU, R.string.feature_snowball_run,
                    R.color.penguin_swim_splash_screen_background, false,
                    "com.google.android.apps.santatracker.doodles.snowballrun.SnowballRunActivity"),
            Natif(R.string.dancer, "Dasher le danseur", "@dasherdancer", JAUNE, R.string.feature_dasher_dancer,
                    R.color.dasher_dancer_splash_screen_background, false,
                    "com.google.android.apps.santatracker.dasherdancer.DasherDancerActivity"),
            Natif(R.string.present_throw, "Le lancer de cadeaux", "@presenttoss", VERT, R.string.feature_present_toss,
                    R.color.present_throw_splash_screen_background, false,
                    "com.google.android.apps.santatracker.doodles.presenttoss.PresentTossActivity"),
            Natif(R.string.cityquiz, "Le quiz des villes", "@cityquiz", TURQUOISE, R.string.feature_city_quiz,
                    R.color.city_quiz_splash_screen_background, true,
                    "com.google.android.apps.santatracker.cityquiz.CityQuizActivity"),
            Natif(R.string.jetpack, "Le lutin à réaction", "jetpack", VIOLET, R.string.feature_jetpack,
                    R.color.elf_jetpack_splash_screen_background, true,
                    "com.google.android.apps.jetpack.JetpackActivity"),
            Natif(R.string.gumball, "Le flipper à bonbons", "gumball", ORANGE, R.string.feature_gumball,
                    R.color.gumball_tilt_splash_screen_background, true,
                    "com.google.android.apps.gumball.GumballActivity")
    )

    val apprendre: List<Jeu> = listOf(
            Web("La danse du code", "codeboogie", JAUNE, false),
            Web("L'atelier de programmation", "codelab", BLEU, false),
            Web("Où est le père Noël ?", "santasearch", TURQUOISE, false),
            Web("1, 2, 3, dessinez !", "speedsketch", VERT, false),
            Web("Traductions", "translations", ORANGE, false),
            Web("La saison des fêtes", "seasonofgiving", VERT, false),
            Web("Créateur de lutin", "elfmaker", CIEL, false),
            Web("Le selfie du père Noël", "santaselfie", ROSE, false),
            Web("La toile du père Noël", "santascanvas", NUIT, false),
            Web("Codez un flocon de neige", "snowflake", VIOLET, false),
            Web("Bac à neige", "snowbox", BLEU, false)
    )

    fun cheminCarte(j: Jeu): String = "noel/st/v2026/img/card/${j.carte}.json"
}
