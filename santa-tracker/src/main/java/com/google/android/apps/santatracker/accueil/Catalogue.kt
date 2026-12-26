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

    sealed class Jeu(private val titreFr: String, val carte: String, val couleur: Int, val nouveau: Boolean) {
        var descFr: String = ""
        open val cleJeu: String get() = carte
        /** Titre et description dans la langue du téléphone. */
        val titre: String get() = Textes.titreJeu(cleJeu, titreFr)
        val desc: String get() = Textes.descJeu(cleJeu, descFr)
    }

    /** Jeu du site Google 2026, copié dans l'appli. */
    class Web(titre: String, val scene: String, couleur: Int, val paysage: Boolean, nouveau: Boolean = false,
              carte: String = scene) : Jeu(titre, carte, couleur, nouveau) {
        override val cleJeu: String get() = scene
    }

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
            Web("La soufflerie", "windtunnel", VIOLET, true),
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

    private val descriptions = mapOf(
            "elfexpress" to "Conduis le train des lutins et livre les cadeaux dans toutes les gares.",
            "elfski" to "Dévale la pente enneigée, évite les sapins et saute le plus loin possible.",
            "penguindash" to "Incline le téléphone pour guider le pingouin et ramasse les cadeaux.",
            "presentbounce" to "Place les tremplins pour faire rebondir les cadeaux jusqu'au sac.",
            "presentdrop" to "Lâche les cadeaux au bon moment pour qu'ils tombent dans les cheminées.",
            "snowball" to "Une grande bataille de boules de neige contre les lutins !",
            "snowdodgeball" to "Esquive les boules de neige et vise juste pour gagner.",
            "wrapbattle" to "Emballe les cadeaux en rythme sur la musique des lutins.",
            "buildandbolt" to "Assemble les jouets le plus vite possible à l'atelier.",
            "racer" to "Pilote le traîneau de Rudolphe et attrape tous les cadeaux.",
            "runner" to "Cours avec le renne, saute les obstacles et ne lâche rien.",
            "glider" to "Le lutin descend en parachute : guide-le jusqu'aux cadeaux.",
            "boatload" to "Lance les cadeaux aux bateaux des lutins qui passent.",
            "windtunnel" to "Allume le ventilateur géant et regarde ce qui s'envole !",
            "jamband" to "Monte ton groupe de musique avec les lutins.",
            "codeboogie" to "Programme une danse et apprends les bases du code.",
            "codelab" to "Aide le lutin à avancer en assemblant des blocs de code.",
            "santasearch" to "Retrouve le père Noël et ses amis cachés dans les décors.",
            "speedsketch" to "Dessine vite : le robot des lutins doit deviner ce que c'est.",
            "translations" to "Apprends à dire les mots de Noël dans d'autres langues.",
            "seasonofgiving" to "Décore et colorie pour découvrir les fêtes du monde entier.",
            "elfmaker" to "Crée ton propre lutin : vêtements, cheveux, accessoires…",
            "santaselfie" to "Coupe, colore et décore la barbe du père Noël.",
            "santascanvas" to "Dessine et peins librement sur la toile du père Noël.",
            "snowflake" to "Code ton propre flocon de neige et regarde-le tomber.",
            "snowbox" to "Construis ce que tu veux avec des blocs de neige.",
            "@rocketsleigh" to "Pilote le traîneau-fusée et évite les obstacles dans le ciel.",
            "@penguinswim" to "Nage avec le pingouin entre les glaçons.",
            "@snowballrun" to "Fuis la boule de neige géante qui roule derrière toi !",
            "@dasherdancer" to "Fais danser Dasher le renne en touchant l'écran.",
            "@presenttoss" to "Lance les cadeaux dans les cheminées.",
            "@cityquiz" to "Reconnais les villes du monde sur la photo.",
            "jetpack" to "Le lutin vole avec son jetpack et attrape les cadeaux.",
            "gumball" to "Incline le téléphone pour faire rouler les bonbons dans les tubes."
    )

    init {
        (jouer + android + apprendre).forEach { j ->
            j.descFr = descriptions[if (j is Web) j.scene else j.carte] ?: ""
        }
    }

    fun cheminCarte(j: Jeu): String = "noel/st/v2026/img/card/${j.carte}.json"

    /* ---------- Un jeu débloqué par jour (comme Santa Tracker) ---------- */

    fun cle(j: Jeu): String = if (j is Web) j.scene else j.carte

    /** Ordre d'ouverture : 0 = ouvert dès novembre ; n = ouvert le n décembre. */
    private val ouverture = listOf(
            "elfski" to 0, "penguindash" to 0, "@rocketsleigh" to 0,
            "@snowballrun" to 0, "@presenttoss" to 0, "jetpack" to 0, "gumball" to 0, "codelab" to 0,
            "elfexpress" to 1, "presentbounce" to 2, "elfmaker" to 3, "snowball" to 4,
            "@penguinswim" to 5, "codeboogie" to 6, "presentdrop" to 7, "@dasherdancer" to 8,
            "wrapbattle" to 9, "santaselfie" to 10, "runner" to 11, "@cityquiz" to 12,
            "glider" to 13, "snowflake" to 14, "jamband" to 15,
            "racer" to 16, "santasearch" to 17, "buildandbolt" to 18, "boatload" to 19,
            "snowdodgeball" to 20, "santascanvas" to 21, "windtunnel" to 22, "snowbox" to 23
    )

    /**
     * Les jeux proposés, dans l'ordre où ils s'ouvrent.
     * Laissés de côté : « 1, 2, 3, dessinez ! » (envoie les dessins à Google), « Traductions » (muet sans Internet) et « La saison des fêtes » (page de dons de Google).
     */
    val selection: List<Jeu> by lazy {
        val tous = (jouer + android + apprendre).associateBy { cle(it) }
        ouverture.mapNotNull { (k, _) -> tous[k] }
    }

    fun jour(j: Jeu): Int = ouverture.firstOrNull { it.first == cle(j) }?.second ?: 0

    private fun paris(ms: Long): java.util.Calendar =
            java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("Europe/Paris")).apply { timeInMillis = ms }

    /**
     * Fermé seulement du 1er novembre jusqu'à son jour de décembre ;
     * le reste de l'année, tout ce qui a été débloqué reste jouable.
     */
    fun estOuvert(j: Jeu, maintenant: Long): Boolean {
        Distant.etatJeu(cle(j))?.let { return it == "ouvert" }
        if (Distant.toutOuvert()) return true
        val n = jour(j)
        if (n == 0) return true
        val c = paris(maintenant)
        val mois = c.get(java.util.Calendar.MONTH)
        return when (mois) {
            java.util.Calendar.NOVEMBER -> false
            java.util.Calendar.DECEMBER -> c.get(java.util.Calendar.DAY_OF_MONTH) >= n
            else -> true
        }
    }

    fun texteOuverture(j: Jeu): String = Textes.t("Le {j} déc.", "j" to jour(j))

    /** Le jeu mis en avant aujourd'hui : le dernier débloqué en décembre. */
    fun jeuDuJour(maintenant: Long): Jeu {
        val c = paris(maintenant)
        if (c.get(java.util.Calendar.MONTH) == java.util.Calendar.DECEMBER) {
            val d = c.get(java.util.Calendar.DAY_OF_MONTH)
            selection.lastOrNull { jour(it) in 1..d }?.let { return it }
        }
        return selection.first()
    }

    /** Vrai si le jeu s'ouvre aujourd'hui même. */
    fun nouveauAujourdhui(j: Jeu, maintenant: Long): Boolean {
        val c = paris(maintenant)
        return c.get(java.util.Calendar.MONTH) == java.util.Calendar.DECEMBER &&
                c.get(java.util.Calendar.DAY_OF_MONTH) == jour(j)
    }
}
