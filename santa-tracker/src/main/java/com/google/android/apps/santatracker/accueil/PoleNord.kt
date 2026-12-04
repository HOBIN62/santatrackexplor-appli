package com.google.android.apps.santatracker.accueil

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.media.MediaPlayer
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.text.InputType
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.WindowManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.MediaController
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import android.widget.VideoView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.res.ResourcesCompat
import com.airbnb.lottie.LottieAnimationView
import com.airbnb.lottie.LottieDrawable
import com.google.android.apps.santatracker.R
import org.json.JSONArray
import java.util.Locale

/* ============================================================
 *  Outils communs aux pages du pôle Nord
 * ============================================================ */
internal object PN {
    fun dp(a: Context, v: Int) = (v * a.resources.displayMetrics.density).toInt()
    fun prefs(a: Context) = a.getSharedPreferences("pole_nord", Context.MODE_PRIVATE)
    fun lobster(a: Context): Typeface? = ResourcesCompat.getFont(a, R.font.lobster)

    /** Une tuile colorée avec une carte animée de Google, comme sur l'accueil. */
    fun tuile(a: Activity, parent: LinearLayout, titre: String, texte: String, couleur: Int, carte: String?, haut: Int = 118,
              action: () -> Unit): View {
        val v = LayoutInflater.from(a).inflate(R.layout.ste_tuile, parent, false)
        (v as com.google.android.material.card.MaterialCardView).setCardBackgroundColor(couleur)
        v.findViewById<TextView>(R.id.tuile_titre).text = titre
        v.findViewById<TextView>(R.id.tuile_texte).apply { text = texte; maxWidth = dp(a, 190) }
        v.findViewById<TextView>(R.id.tuile_texte).setShadowLayer(6f, 0f, 1f, 0x80000000.toInt())
        if (carte != null) {
            val an = v.findViewById<LottieAnimationView>(R.id.tuile_anim)
            an.setAnimation("noel/st/v2026/img/card/$carte.json")
            an.repeatMode = LottieDrawable.REVERSE; an.repeatCount = LottieDrawable.INFINITE; an.playAnimation()
        }
        v.layoutParams = LinearLayout.LayoutParams(-1, dp(a, haut)).apply { bottomMargin = dp(a, 12) }
        v.setOnClickListener { action() }
        FicheJeu.appui(v)
        parent.addView(v)
        return v
    }

    fun bouton(a: Context, texte: String, couleur: Int = 0xFFFF1F5A.toInt(), action: () -> Unit) = TextView(a).apply {
        text = texte; typeface = lobster(a); textSize = 21f; setTextColor(Color.WHITE); gravity = Gravity.CENTER
        setPadding(dp(a, 24), dp(a, 10), dp(a, 24), dp(a, 12))
        background = GradientDrawable().apply { cornerRadius = dp(a, 30).toFloat(); setColor(couleur) }
        elevation = dp(a, 4).toFloat()
        setOnClickListener { action() }
        FicheJeu.appui(this)
    }

    fun papier(a: Context) = GradientDrawable().apply { cornerRadius = dp(a, 20).toFloat(); setColor(0xFFFFF8E8.toInt()) }
}

/* ============================================================
 *  Le coin du pôle Nord
 * ============================================================ */
class PoleNordActivity : AppCompatActivity() {
    override fun onResume() {
        super.onResume()
        val c = PageNuit.construire(this, "Le pôle Nord", "Le coin du père Noël")
        val a = this
        PN.tuile(a, c, "Écrire au père Noël", if (PN.prefs(a).getString("reponse", null) != null) "Il t'a répondu !" else "Il te répondra",
                0xFFE53950.toInt(), "santaselfie") { startActivity(Intent(a, LettreActivity::class.java)) }
        val n = JSONArray(PN.prefs(a).getString("liste", "[]")).length()
        PN.tuile(a, c, "Ma liste de cadeaux", if (n == 0) "Note tes idées" else "$n idée" + (if (n > 1) "s" else ""),
                0xFF2E9E5A.toInt(), "presentbounce") { startActivity(Intent(a, ListeActivity::class.java)) }
        PN.tuile(a, c, "Histoires du soir", "${Histoires.toutes.size} histoires à lire ou à écouter",
                0xFF2F7BFF.toInt(), "snowflake") { startActivity(Intent(a, HistoiresActivity::class.java)) }
        PN.tuile(a, c, "Musiques de Noël", "Les airs du village",
                0xFF8C3DD6.toInt(), "jamband") { startActivity(Intent(a, MusiquesActivity::class.java)) }
    }
}

/* ============================================================
 *  La lettre au père Noël, et sa réponse
 * ============================================================ */
class LettreActivity : AppCompatActivity() {
    private val h = Handler(Looper.getMainLooper())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        afficher()
    }

    private fun afficher() {
        val a = this
        val p = PN.prefs(a)
        val c = PageNuit.construire(a, "Ma lettre", "Écris au père Noël, il te répondra")
        val reponse = p.getString("reponse", null)
        if (reponse != null) {
            c.addView(carteReponse(reponse))
            c.addView(PN.bouton(a, "Écrire une nouvelle lettre", 0x33FFFFFF) {
                p.edit().remove("reponse").remove("lettre").apply(); afficher()
            }, LinearLayout.LayoutParams(-2, -2).apply { gravity = Gravity.CENTER_HORIZONTAL; topMargin = PN.dp(a, 16) })
            return
        }
        val feuille = LinearLayout(a).apply {
            orientation = LinearLayout.VERTICAL; background = PN.papier(a)
            setPadding(PN.dp(a, 20), PN.dp(a, 18), PN.dp(a, 20), PN.dp(a, 18)); elevation = PN.dp(a, 6).toFloat()
        }
        feuille.addView(TextView(a).apply { text = "Cher père Noël,"; typeface = PN.lobster(a); textSize = 26f; setTextColor(0xFFC62828.toInt()) })
        val texte = EditText(a).apply {
            hint = "Raconte-lui ton année, ce qui te ferait plaisir…"
            setText(p.getString("brouillon", ""))
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            minLines = 7; gravity = Gravity.TOP; textSize = 17f; setTextColor(0xFF3E2723.toInt()); setHintTextColor(0x803E2723.toInt())
            background = null
        }
        feuille.addView(texte, LinearLayout.LayoutParams(-1, -2))
        feuille.addView(TextView(a).apply { text = "Signé :"; textSize = 15f; setTextColor(0xFF6D4C41.toInt()); setPadding(0, PN.dp(a, 8), 0, 0) })
        val prenom = EditText(a).apply {
            hint = "Ton prénom"; setText(p.getString("prenom", "")); textSize = 20f; typeface = PN.lobster(a)
            setTextColor(0xFF3E2723.toInt()); setHintTextColor(0x803E2723.toInt()); isSingleLine = true
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS
        }
        feuille.addView(prenom)
        c.addView(feuille)
        c.addView(PN.bouton(a, "Envoyer au pôle Nord ✉️") {
            val corps = texte.text.toString().trim()
            if (corps.length < 3) { Toast.makeText(a, "Écris d'abord quelques mots au père Noël !", Toast.LENGTH_SHORT).show(); return@bouton }
            val nom = prenom.text.toString().trim()
            p.edit().putString("prenom", nom).putString("lettre", corps).remove("brouillon").apply()
            // la lettre s'envole…
            feuille.animate().translationY(-PN.dp(a, 600).toFloat()).rotation(-12f).scaleX(0.3f).scaleY(0.3f).alpha(0f)
                    .setDuration(1100).withEndAction { attente(c, nom, corps) }.start()
        }, LinearLayout.LayoutParams(-2, -2).apply { gravity = Gravity.CENTER_HORIZONTAL; topMargin = PN.dp(a, 18) })
        texte.addTextChangedListener(object : android.text.TextWatcher {
            override fun afterTextChanged(s: android.text.Editable?) { p.edit().putString("brouillon", s.toString()).apply() }
            override fun beforeTextChanged(s: CharSequence?, st: Int, co: Int, af: Int) {}
            override fun onTextChanged(s: CharSequence?, st: Int, be: Int, co: Int) {}
        })
    }

    /** Le père Noël danse pendant qu'il écrit sa réponse. */
    private fun attente(c: LinearLayout, nom: String, corps: String) {
        val a = this
        while (c.childCount > 2) c.removeViewAt(2)
        val anim = LottieAnimationView(a).apply {
            setAnimation("noel/st/v2026/img/interlude/loader.json"); repeatCount = LottieDrawable.INFINITE; playAnimation()
        }
        c.addView(anim, LinearLayout.LayoutParams(-1, PN.dp(a, 260)))
        c.addView(TextView(a).apply {
            text = "Ta lettre est arrivée au pôle Nord !\nLe père Noël est en train de te répondre…"
            textSize = 17f; setTextColor(Color.WHITE); gravity = Gravity.CENTER
        })
        val rep = reponse(nom, corps)
        h.postDelayed({
            PN.prefs(a).edit().putString("reponse", rep).apply()
            if (!isFinishing) afficher()
        }, 5200)
    }

    private fun carteReponse(texte: String): View {
        val a = this
        val f = LinearLayout(a).apply {
            orientation = LinearLayout.VERTICAL; background = PN.papier(a)
            setPadding(PN.dp(a, 22), PN.dp(a, 20), PN.dp(a, 22), PN.dp(a, 20)); elevation = PN.dp(a, 6).toFloat()
        }
        f.addView(TextView(a).apply { text = "Réponse du père Noël"; typeface = PN.lobster(a); textSize = 24f; setTextColor(0xFFC62828.toInt()) })
        f.addView(TextView(a).apply {
            text = texte; textSize = 17f; setTextColor(0xFF3E2723.toInt()); setLineSpacing(0f, 1.25f)
            setPadding(0, PN.dp(a, 10), 0, PN.dp(a, 10))
        })
        f.addView(TextView(a).apply {
            text = "Le père Noël 🎅"; typeface = PN.lobster(a); textSize = 24f; setTextColor(0xFFC62828.toInt()); gravity = Gravity.END
        })
        return f
    }

    private fun reponse(nom: String, corps: String): String {
        val qui = if (nom.isNotEmpty()) nom else "mon enfant"
        val liste = JSONArray(PN.prefs(this).getString("liste", "[]"))
        val idees = (0 until liste.length()).map { liste.getJSONObject(it).getString("t") }.take(3)
        val bas = corps.lowercase(Locale.FRENCH)
        val sb = StringBuilder()
        sb.append("Cher $qui,\n\n")
        sb.append(listOf(
                "Ta lettre est bien arrivée au pôle Nord ! Un pingouin facteur me l'a apportée ce matin, encore toute froide de son voyage.",
                "Quelle joie de recevoir ta lettre ! Les lutins l'ont lue avec moi au coin du feu, et Rudolph a même fait briller son nez.",
                "Ta lettre vient d'atterrir sur mon bureau, entre une tasse de chocolat chaud et une pile de dessins d'enfants du monde entier.").random())
        sb.append("\n\n")
        when {
            "sage" in bas -> sb.append("Tu me dis que tu as été sage : les lutins qui surveillent le grand livre me l'ont confirmé, ils ont souri en voyant ton nom. ")
            "frère" in bas || "soeur" in bas || "sœur" in bas -> sb.append("J'ai vu que tu pensais aussi à ta famille, et ça, c'est le plus beau des cadeaux. ")
            "maman" in bas || "papa" in bas -> sb.append("Ça m'a fait chaud au cœur de te lire parler de ta famille. ")
            else -> sb.append("J'ai lu chacun de tes mots avec beaucoup d'attention. ")
        }
        if (idees.isNotEmpty()) {
            sb.append("J'ai aussi jeté un œil à ta liste : ")
            sb.append(idees.joinToString(", ") { "« $it »" })
            sb.append(". Mes lutins sont déjà au travail dans l'atelier, mais chut, c'est une surprise !")
        } else {
            sb.append("Mes lutins travaillent jour et nuit dans l'atelier pour que tout soit prêt à temps.")
        }
        sb.append("\n\n")
        sb.append(listOf(
                "Le soir du 24 décembre, n'oublie pas d'aller te coucher tôt : je ne passe que quand les enfants dorment !",
                "Le 24 décembre au soir, guette le ciel : si tu vois une étoile qui file un peu trop vite, c'est peut-être mon traîneau.",
                "Pour le 24 au soir, un petit verre de lait et une carotte pour les rennes me feraient très plaisir.").random())
        sb.append("\n\nJe t'embrasse très fort, avec mes rennes et tous les lutins.")
        return sb.toString()
    }

    override fun onDestroy() { h.removeCallbacksAndMessages(null); super.onDestroy() }
}

/* ============================================================
 *  La liste de cadeaux
 * ============================================================ */
class ListeActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState); afficher() }

    private fun lire() = JSONArray(PN.prefs(this).getString("liste", "[]"))
    private fun ecrire(j: JSONArray) = PN.prefs(this).edit().putString("liste", j.toString()).apply()

    private fun afficher() {
        val a = this
        val c = PageNuit.construire(a, "Ma liste", "Tes idées de cadeaux pour le père Noël")
        val ajout = LinearLayout(a).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; background = PN.papier(a)
            setPadding(PN.dp(a, 14), PN.dp(a, 4), PN.dp(a, 6), PN.dp(a, 4))
        }
        val champ = EditText(a).apply {
            hint = "Une idée de cadeau…"; textSize = 17f; background = null; isSingleLine = true
            setTextColor(0xFF3E2723.toInt()); setHintTextColor(0x803E2723.toInt())
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
        }
        ajout.addView(champ, LinearLayout.LayoutParams(0, -2, 1f))
        val plus = TextView(a).apply {
            text = "+"; textSize = 28f; setTextColor(Color.WHITE); gravity = Gravity.CENTER
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(0xFF2E9E5A.toInt()) }
        }
        ajout.addView(plus, LinearLayout.LayoutParams(PN.dp(a, 46), PN.dp(a, 46)))
        c.addView(ajout)
        val ajouter = {
            val t = champ.text.toString().trim()
            if (t.isNotEmpty()) { val j = lire(); j.put(org.json.JSONObject().put("t", t).put("ok", false)); ecrire(j); afficher() }
        }
        plus.setOnClickListener { ajouter() }
        champ.setOnEditorActionListener { _, _, _ -> ajouter(); true }

        val j = lire()
        if (j.length() == 0) {
            c.addView(TextView(a).apply {
                text = "Ta liste est vide. Ajoute ta première idée !"; textSize = 16f; setTextColor(0xCCFFFFFF.toInt())
                gravity = Gravity.CENTER; setPadding(0, PN.dp(a, 30), 0, 0)
            })
        }
        val couleurs = intArrayOf(0xFFE53950.toInt(), 0xFF2E9E5A.toInt(), 0xFF2F7BFF.toInt(), 0xFFFF8A3D.toInt(), 0xFF8C3DD6.toInt())
        for (i in 0 until j.length()) {
            val o = j.getJSONObject(i)
            val ligne = LinearLayout(a).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                setPadding(PN.dp(a, 12), PN.dp(a, 10), PN.dp(a, 8), PN.dp(a, 10))
                background = GradientDrawable().apply { cornerRadius = PN.dp(a, 18).toFloat(); setColor(0x1FFFFFFF) }
            }
            ligne.addView(TextView(a).apply {
                text = if (o.optBoolean("ok")) "✓" else "🎁"; textSize = 18f; gravity = Gravity.CENTER; setTextColor(Color.WHITE)
                background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(couleurs[i % couleurs.size]) }
            }, LinearLayout.LayoutParams(PN.dp(a, 40), PN.dp(a, 40)))
            ligne.addView(TextView(a).apply {
                text = o.getString("t"); textSize = 17f; setTextColor(Color.WHITE); setPadding(PN.dp(a, 12), 0, 0, 0)
                if (o.optBoolean("ok")) { paintFlags = paintFlags or android.graphics.Paint.STRIKE_THRU_TEXT_FLAG; alpha = 0.6f }
            }, LinearLayout.LayoutParams(0, -2, 1f))
            val suppr = TextView(a).apply { text = "✕"; textSize = 18f; setTextColor(0x99FFFFFF.toInt()); setPadding(PN.dp(a, 12), 0, PN.dp(a, 8), 0) }
            ligne.addView(suppr)
            ligne.setOnClickListener { val jj = lire(); jj.getJSONObject(i).put("ok", !o.optBoolean("ok")); ecrire(jj); afficher() }
            suppr.setOnClickListener { val jj = lire(); jj.remove(i); ecrire(jj); afficher() }
            c.addView(ligne, LinearLayout.LayoutParams(-1, -2).apply { topMargin = PN.dp(a, 10) })
        }
    }
}

/* ============================================================
 *  Les histoires du soir
 * ============================================================ */
class HistoiresActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val c = PageNuit.construire(this, "Histoires du soir", "À lire ensemble, ou à écouter")
        Histoires.toutes.forEachIndexed { i, h ->
            PN.tuile(this, c, h.titre, h.resume, h.couleur, h.carte, 128) {
                startActivity(Intent(this, HistoireActivity::class.java).putExtra("n", i))
            }
        }
    }
}

class HistoireActivity : AppCompatActivity(), TextToSpeech.OnInitListener {
    private var tts: TextToSpeech? = null
    private var pret = false
    private var lecture = false
    private lateinit var ecouter: TextView
    private lateinit var h: Histoires.Histoire

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        h = Histoires.toutes[intent.getIntExtra("n", 0).coerceIn(0, Histoires.toutes.size - 1)]
        val c = PageNuit.construire(this, h.titre, "")
        ecouter = PN.bouton(this, "🔊  Écouter l'histoire", 0x33FFFFFF) { basculer() }
        c.addView(ecouter, LinearLayout.LayoutParams(-2, -2).apply { gravity = Gravity.CENTER_HORIZONTAL; bottomMargin = PN.dp(this@HistoireActivity, 18) })
        c.addView(TextView(this).apply {
            text = h.texte; textSize = 19f; setTextColor(0xF2FFFFFF.toInt()); setLineSpacing(0f, 1.35f)
            typeface = Typeface.SERIF
            setPadding(PN.dp(this@HistoireActivity, 6), 0, PN.dp(this@HistoireActivity, 6), PN.dp(this@HistoireActivity, 20))
        })
        c.addView(TextView(this).apply { text = "✨ Fin ✨"; typeface = PN.lobster(this@HistoireActivity); textSize = 26f; setTextColor(0xFFFFE08A.toInt()); gravity = Gravity.CENTER })
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        tts = TextToSpeech(this, this)
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val r = tts?.setLanguage(Locale.FRANCE) ?: TextToSpeech.LANG_NOT_SUPPORTED
            pret = r != TextToSpeech.LANG_MISSING_DATA && r != TextToSpeech.LANG_NOT_SUPPORTED
            tts?.setSpeechRate(0.92f); tts?.setPitch(0.95f)
        }
    }

    private fun basculer() {
        if (!pret) { Toast.makeText(this, "La lecture à voix haute n'est pas disponible sur ce téléphone.", Toast.LENGTH_LONG).show(); return }
        if (lecture) { tts?.stop(); lecture = false; ecouter.text = "🔊  Écouter l'histoire"; return }
        lecture = true; ecouter.text = "⏸  Arrêter"
        val morceaux = (h.titre + ".\n\n" + h.texte).split("\n\n")
        morceaux.forEachIndexed { i, m -> tts?.speak(m, if (i == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD, null, "h$i") }
    }

    override fun onPause() { tts?.stop(); lecture = false; if (::ecouter.isInitialized) ecouter.text = "🔊  Écouter l'histoire"; super.onPause() }
    override fun onDestroy() { tts?.shutdown(); super.onDestroy() }
}

/* ============================================================
 *  Les musiques de Noël du village
 * ============================================================ */
class MusiquesActivity : AppCompatActivity() {
    private val morceaux = listOf(
            Triple("Le salon du village", "Doux, pour se détendre", "13662_e6c0afaf321aaabf55f4f835eddd1cb3_music_village_lounge_r5"),
            Triple("Le village d'autrefois", "Un air rétro tout joyeux", "14970_2bf8534831808d84df842ef106fd30a6_village_retro_music_r1"),
            Triple("La fabrique des lutins", "Ça s'active à l'atelier !", "14858_1410dcdf90601f23172295a901ed0c51_buildandbolt_music_r6"),
            Triple("Soirée au coin du feu", "Tout calme", "13622_ef4150253f4a07622dc8cb79b83d10b4_music_game_lounge_r6"),
            Triple("La boîte à neige", "Des flocons qui dansent", "14779_1a5908255de69f38e185128a176851ae_st_snowboxmusic_r2_2400ms"),
            Triple("À la recherche du père Noël", "Une petite enquête", "8096_0b8b8a6e86b2859a78ebe14b1e7ccd8d_Santasearch_music_1"),
            Triple("La valse du village", "Pour danser en pyjama", "7853_62276019f9c87f2dcfe08641ce912452_village_music_lounge")
    )
    private var lecteur: MediaPlayer? = null
    private var enCours = -1
    private val lignes = ArrayList<TextView>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val c = PageNuit.construire(this, "Musiques de Noël", "Touche un air pour l'écouter")
        val couleurs = intArrayOf(0xFF8C3DD6.toInt(), 0xFFE53950.toInt(), 0xFF2E9E5A.toInt(), 0xFF2F7BFF.toInt(), 0xFFFF8A3D.toInt(), 0xFF12B8A6.toInt(), 0xFFE53950.toInt())
        morceaux.forEachIndexed { i, (titre, sous, _) ->
            val ligne = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                setPadding(PN.dp(this@MusiquesActivity, 12), PN.dp(this@MusiquesActivity, 12), PN.dp(this@MusiquesActivity, 12), PN.dp(this@MusiquesActivity, 12))
                background = GradientDrawable().apply { cornerRadius = PN.dp(this@MusiquesActivity, 22).toFloat(); setColor(0x1FFFFFFF) }
            }
            val rond = TextView(this).apply {
                text = "▶"; textSize = 18f; setTextColor(Color.WHITE); gravity = Gravity.CENTER
                background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(couleurs[i]) }
            }
            lignes.add(rond)
            ligne.addView(rond, LinearLayout.LayoutParams(PN.dp(this, 48), PN.dp(this, 48)))
            val tx = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(PN.dp(this@MusiquesActivity, 14), 0, 0, 0) }
            tx.addView(TextView(this).apply { text = titre; typeface = PN.lobster(this@MusiquesActivity); textSize = 20f; setTextColor(Color.WHITE) })
            tx.addView(TextView(this).apply { text = sous; textSize = 13f; setTextColor(0xB3FFFFFF.toInt()) })
            ligne.addView(tx, LinearLayout.LayoutParams(0, -2, 1f))
            ligne.setOnClickListener { jouer(i) }
            FicheJeu.appui(ligne)
            c.addView(ligne, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = PN.dp(this@MusiquesActivity, 10) })
        }
    }

    private fun jouer(i: Int) {
        if (i == enCours) {
            val l = lecteur ?: return
            if (l.isPlaying) { l.pause(); lignes[i].text = "▶" } else { l.start(); lignes[i].text = "❚❚" }
            return
        }
        lecteur?.release(); lecteur = null
        if (enCours >= 0) lignes[enCours].text = "▶"
        try {
            lecteur = MediaPlayer().apply {
                assets.openFd("noel/st/v2026/audio/${morceaux[i].third}.ogg").use { setDataSource(it.fileDescriptor, it.startOffset, it.length) }
                isLooping = true; prepare(); start()
            }
            enCours = i; lignes[i].text = "❚❚"
        } catch (e: Exception) {
            Toast.makeText(this, "Impossible de lire cette musique", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onPause() { lecteur?.pause(); if (enCours >= 0) lignes[enCours].text = "▶"; super.onPause() }
    override fun onDestroy() { lecteur?.release(); super.onDestroy() }
}

/* ============================================================
 *  Les vidéos de Google
 * ============================================================ */
class VideosActivity : AppCompatActivity() {
    companion object {
        val videos = listOf(
                "takeoff" to "C'est parti", "liftoff" to "Le décollage du père Noël", "wheressanta" to "Où est le père Noël ?",
                "carpool" to "La voiture des lutins", "santasback" to "Le père Noël est de retour", "reindeerworries" to "Les rennes s'inquiètent",
                "museum" to "Une journée au musée", "penguinproof" to "À l'épreuve des pingouins", "likealight" to "Toutes lumières éteintes",
                "yulelog" to "Bûche de Noël", "comroom" to "La salle de commande", "jingle" to "Vive les lutins",
                "office" to "Farce au bureau", "onvacation" to "Toujours en vadrouille", "reload" to "Rechargement de cadeaux",
                "satellite" to "Le satellite", "selfies" to "Selfies du père Noël", "slackingoff" to "Moment de détente",
                "temptation" to "Tentation", "tired" to "Un renne fatigué", "workshop" to "L'atelier du père Noël")
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val c = PageNuit.construire(this, "Les vidéos", "Les petits films des lutins de Google")
        val couleurs = intArrayOf(0xFF2F7BFF.toInt(), 0xFFE53950.toInt(), 0xFF2E9E5A.toInt(), 0xFFFF8A3D.toInt(), 0xFF8C3DD6.toInt(), 0xFF12B8A6.toInt())
        videos.chunked(2).forEachIndexed { r, paire ->
            val ligne = PageNuit.rangee(this, c)
            paire.forEachIndexed { k, (id, titre) ->
                val i = r * 2 + k
                val carte = com.google.android.material.card.MaterialCardView(this).apply {
                    radius = PN.dp(this@VideosActivity, 20).toFloat(); cardElevation = PN.dp(this@VideosActivity, 6).toFloat()
                    setCardBackgroundColor(couleurs[i % couleurs.size]); strokeWidth = 0
                }
                val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
                val cadre = FrameLayout(this)
                val img = ImageView(this).apply { scaleType = ImageView.ScaleType.CENTER_CROP }
                try { assets.open("noel/st/v2026/img/scenes/${id}_2x.png").use { img.setImageBitmap(BitmapFactory.decodeStream(it)) } } catch (e: Exception) { }
                cadre.addView(img, FrameLayout.LayoutParams(-1, -1))
                cadre.addView(TextView(this).apply {
                    text = "▶"; textSize = 20f; setTextColor(Color.WHITE); gravity = Gravity.CENTER
                    setPadding(PN.dp(this@VideosActivity, 4), 0, 0, 0)
                    background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(0x99000000.toInt()) }
                }, FrameLayout.LayoutParams(PN.dp(this, 50), PN.dp(this, 50), Gravity.CENTER))
                col.addView(cadre, LinearLayout.LayoutParams(-1, PN.dp(this, 100)))
                col.addView(TextView(this).apply {
                    text = titre; typeface = PN.lobster(this@VideosActivity); textSize = 17f; setTextColor(Color.WHITE); maxLines = 2
                    gravity = Gravity.CENTER; setPadding(PN.dp(this@VideosActivity, 8), PN.dp(this@VideosActivity, 8), PN.dp(this@VideosActivity, 8), PN.dp(this@VideosActivity, 10))
                })
                carte.addView(col)
                carte.setOnClickListener { startActivity(Intent(this, VideoActivity::class.java).putExtra("id", id)) }
                FicheJeu.appui(carte)
                ligne.addView(carte, LinearLayout.LayoutParams(0, -2, 1f).apply { if (k > 0) marginStart = PN.dp(this@VideosActivity, 12) })
            }
            if (paire.size == 1) PageNuit.vide(this, ligne)
        }
    }
}

class VideoActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val racine = FrameLayout(this).apply { setBackgroundColor(Color.BLACK) }
        val video = VideoView(this)
        racine.addView(video, FrameLayout.LayoutParams(-1, -1, Gravity.CENTER))
        val attente = ProgressBar(this)
        racine.addView(attente, FrameLayout.LayoutParams(-2, -2, Gravity.CENTER))
        val fermer = TextView(this).apply {
            text = "✕"; textSize = 22f; setTextColor(Color.WHITE); gravity = Gravity.CENTER
            setBackgroundResource(R.drawable.ste_rond_verre); setOnClickListener { finish() }
        }
        racine.addView(fermer, FrameLayout.LayoutParams(PN.dp(this, 46), PN.dp(this, 46), Gravity.TOP or Gravity.END).apply {
            topMargin = PN.dp(this@VideoActivity, 14); rightMargin = PN.dp(this@VideoActivity, 14)
        })
        setContentView(racine)
        val id = intent.getStringExtra("id") ?: "takeoff"
        val mc = MediaController(this); mc.setAnchorView(video); video.setMediaController(mc)
        video.setVideoURI(Uri.parse("https://firebasestorage.googleapis.com/v0/b/santa-api.appspot.com/o/videos%2F${Uri.encode(id)}_1080p.mp4?alt=media"))
        video.setOnPreparedListener { attente.visibility = View.GONE; video.start() }
        video.setOnCompletionListener { finish() }
        video.setOnErrorListener { _, _, _ ->
            Toast.makeText(this, "Il faut une connexion Internet pour regarder les vidéos.", Toast.LENGTH_LONG).show(); finish(); true
        }
    }
}
