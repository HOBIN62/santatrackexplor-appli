"""Le deuxième contenu du calendrier : il alterne avec CALENDRIER, une année sur deux (années impaires).
Blagues, recettes et vidéos changent ; les histoires restent celles de CALENDRIER."""
LANGUES = ['fr', 'en', 'es', 'de', 'it']
BLAGUE = {'fr': "La blague du jour", 'en': "Joke of the day", 'es': "El chiste del día", 'de': "Der Witz des Tages", 'it': "La barzelletta del giorno"}
INGREDIENTS = {'fr': "Ingrédients :", 'en': "Ingredients:", 'es': "Ingredientes:", 'de': "Zutaten:", 'it': "Ingredienti:"}

# jour -> {langue: (question, réponse)}
BLAGUES = {
 1: {'fr': ("Que mange un bonhomme de neige au petit déjeuner ?", "Des flocons !"),
     'en': ("What does a snowman eat for breakfast?", "Snowflakes!"),
     'es': ("¿Qué desayuna un muñeco de nieve?", "¡Copos de nieve!"),
     'de': ("Was isst ein Schneemann zum Frühstück?", "Schneeflocken!"),
     'it': ("Che cosa mangia un pupazzo di neve a colazione?", "Fiocchi di neve!")},
 5: {'fr': ("Combien de cadeaux le père Noël peut-il mettre dans un sac vide ?", "Un seul : après, le sac n'est plus vide !"),
     'en': ("How many presents can Santa put in an empty sack?", "Just one: after that, the sack isn't empty any more!"),
     'es': ("¿Cuántos regalos puede meter Papá Noel en un saco vacío?", "Solo uno: ¡después el saco ya no está vacío!"),
     'de': ("Wie viele Geschenke passen in den leeren Sack des Weihnachtsmanns?", "Nur eins: Danach ist der Sack nicht mehr leer!"),
     'it': ("Quanti regali può mettere Babbo Natale in un sacco vuoto?", "Uno solo: dopo, il sacco non è più vuoto!")},
 9: {'fr': ("Qu'est-ce qui tombe tout l'hiver sans jamais se faire mal ?", "La neige !"),
     'en': ("What falls all winter long and never gets hurt?", "Snow!"),
     'es': ("¿Qué cae todo el invierno sin hacerse daño?", "¡La nieve!"),
     'de': ("Was fällt den ganzen Winter und tut sich nie weh?", "Der Schnee!"),
     'it': ("Che cosa cade tutto l'inverno senza farsi mai male?", "La neve!")},
 13: {'fr': ("Que devient un bonhomme de neige en été ?", "Une flaque d'eau… avec une carotte !"),
      'en': ("What does a snowman turn into in summer?", "A puddle… with a carrot!"),
      'es': ("¿En qué se convierte un muñeco de nieve en verano?", "En un charco… ¡con una zanahoria!"),
      'de': ("Was wird im Sommer aus einem Schneemann?", "Eine Pfütze … mit einer Karotte!"),
      'it': ("Che cosa diventa un pupazzo di neve d'estate?", "Una pozzanghera… con una carota!")},
 17: {'fr': ("Pourquoi le père Noël a-t-il un si grand sac ?", "Parce que ses poches sont bien trop petites !"),
      'en': ("Why does Santa carry such a big sack?", "Because his pockets are far too small!"),
      'es': ("¿Por qué lleva Papá Noel un saco tan grande?", "¡Porque sus bolsillos son demasiado pequeños!"),
      'de': ("Warum hat der Weihnachtsmann einen so großen Sack?", "Weil seine Taschen viel zu klein sind!"),
      'it': ("Perché Babbo Natale ha un sacco così grande?", "Perché le sue tasche sono troppo piccole!")},
 21: {'fr': ("Pourquoi le traîneau du père Noël ne tombe-t-il jamais en panne ?", "Parce qu'il roule aux carottes !"),
      'en': ("Why does Santa's sleigh never run out of fuel?", "Because it runs on carrots!"),
      'es': ("¿Por qué el trineo de Papá Noel nunca se queda sin gasolina?", "¡Porque funciona con zanahorias!"),
      'de': ("Warum geht dem Schlitten des Weihnachtsmanns nie der Treibstoff aus?", "Weil er mit Karotten fährt!"),
      'it': ("Perché la slitta di Babbo Natale non resta mai senza benzina?", "Perché va a carote!")},
}

# jour -> {langue: (titre, [ingrédients], [étapes])}
RECETTES = {
 2: {'fr': ("Les pommes au four", ["4 pommes", "4 cuillères de miel", "20 g de beurre", "un peu de cannelle"],
            ["Avec un adulte, retire le cœur des pommes.", "Mets le miel, le beurre et la cannelle au milieu.", "Fais cuire 30 minutes à 180 °C.", "Laisse tiédir avant de goûter."]),
     'en': ("Baked apples", ["4 apples", "4 spoonfuls of honey", "20 g butter", "a little cinnamon"],
            ["With a grown-up, take the cores out of the apples.", "Put the honey, butter and cinnamon in the middle.", "Bake for 30 minutes at 180 °C.", "Let them cool a little before tasting."]),
     'es': ("Manzanas al horno", ["4 manzanas", "4 cucharadas de miel", "20 g de mantequilla", "un poco de canela"],
            ["Con un adulto, quita el corazón de las manzanas.", "Pon la miel, la mantequilla y la canela en el centro.", "Hornea 30 minutos a 180 °C.", "Deja que se templen antes de probarlas."]),
     'de': ("Bratäpfel", ["4 Äpfel", "4 Löffel Honig", "20 g Butter", "etwas Zimt"],
            ["Entferne mit einem Erwachsenen das Kerngehäuse der Äpfel.", "Fülle Honig, Butter und Zimt in die Mitte.", "Backe sie 30 Minuten bei 180 °C.", "Lass sie vor dem Probieren etwas abkühlen."]),
     'it': ("Le mele al forno", ["4 mele", "4 cucchiai di miele", "20 g di burro", "un po' di cannella"],
            ["Con un adulto, togli il torsolo alle mele.", "Metti al centro il miele, il burro e la cannella.", "Cuoci per 30 minuti a 180 °C.", "Lascia intiepidire prima di assaggiare."])},
 6: {'fr': ("Les rochers croustillants", ["200 g de chocolat", "100 g de pétales de maïs", "30 g de beurre"],
            ["Avec un adulte, fais fondre le chocolat et le beurre.", "Mélange doucement avec les pétales de maïs.", "Fais de petits tas sur du papier cuisson.", "Mets 1 heure au frais."]),
     'en': ("Crunchy chocolate rocks", ["200 g chocolate", "100 g cornflakes", "30 g butter"],
            ["With a grown-up, melt the chocolate and butter.", "Gently stir in the cornflakes.", "Make little heaps on baking paper.", "Chill for 1 hour."]),
     'es': ("Rocas crujientes", ["200 g de chocolate", "100 g de copos de maíz", "30 g de mantequilla"],
            ["Con un adulto, derrite el chocolate y la mantequilla.", "Mezcla con cuidado los copos de maíz.", "Haz montoncitos sobre papel de horno.", "Deja 1 hora en la nevera."]),
     'de': ("Knusprige Schokohäufchen", ["200 g Schokolade", "100 g Cornflakes", "30 g Butter"],
            ["Schmilz mit einem Erwachsenen Schokolade und Butter.", "Hebe vorsichtig die Cornflakes unter.", "Setze kleine Häufchen auf Backpapier.", "Stelle sie 1 Stunde kalt."]),
     'it': ("Le roccette croccanti", ["200 g di cioccolato", "100 g di fiocchi di mais", "30 g di burro"],
            ["Con un adulto, sciogli il cioccolato e il burro.", "Unisci delicatamente i fiocchi di mais.", "Forma dei mucchietti sulla carta da forno.", "Metti in frigo per 1 ora."])},
 10: {'fr': ("La tartine du renne", ["1 tranche de pain", "de la pâte à tartiner", "2 bretzels", "2 rondelles de banane", "1 framboise"],
             ["Tartine le pain.", "Pose les bretzels en haut : ce sont les bois.", "Ajoute les rondelles de banane pour les yeux.", "Mets la framboise pour le nez rouge !"]),
      'en': ("Reindeer toast", ["1 slice of bread", "chocolate spread", "2 pretzels", "2 slices of banana", "1 raspberry"],
             ["Cover the bread with chocolate spread.", "Put the pretzels at the top: they are the antlers.", "Add the banana slices for the eyes.", "Pop on the raspberry for the red nose!"]),
      'es': ("La tostada del reno", ["1 rebanada de pan", "crema de cacao", "2 pretzels", "2 rodajas de plátano", "1 frambuesa"],
             ["Unta el pan.", "Pon los pretzels arriba: son los cuernos.", "Añade las rodajas de plátano para los ojos.", "¡Coloca la frambuesa como nariz roja!"]),
      'de': ("Das Rentierbrot", ["1 Scheibe Brot", "Schokoaufstrich", "2 Brezeln", "2 Bananenscheiben", "1 Himbeere"],
             ["Bestreiche das Brot.", "Lege die Brezeln oben hin: Das ist das Geweih.", "Die Bananenscheiben werden die Augen.", "Die Himbeere ist die rote Nase!"]),
      'it': ("La fetta della renna", ["1 fetta di pane", "crema spalmabile", "2 pretzel", "2 rondelle di banana", "1 lampone"],
             ["Spalma la crema sul pane.", "Metti i pretzel in alto: sono le corna.", "Aggiungi le rondelle di banana per gli occhi.", "Metti il lampone per il naso rosso!"])},
 14: {'fr': ("Les boules de neige coco", ["200 g de noix de coco râpée", "150 g de lait concentré sucré"],
             ["Garde un peu de coco dans une assiette.", "Mélange le reste avec le lait concentré.", "Forme de petites boules et roule-les dans la coco.", "Mets 1 heure au frais."]),
      'en': ("Coconut snowballs", ["200 g grated coconut", "150 g sweetened condensed milk"],
             ["Keep a little coconut on a plate.", "Mix the rest with the condensed milk.", "Shape small balls and roll them in the coconut.", "Chill for 1 hour."]),
      'es': ("Bolas de nieve de coco", ["200 g de coco rallado", "150 g de leche condensada"],
             ["Guarda un poco de coco en un plato.", "Mezcla el resto con la leche condensada.", "Forma bolitas y rebózalas en el coco.", "Deja 1 hora en la nevera."]),
      'de': ("Kokos-Schneebälle", ["200 g Kokosraspel", "150 g gezuckerte Kondensmilch"],
             ["Lege etwas Kokos auf einem Teller beiseite.", "Mische den Rest mit der Kondensmilch.", "Forme kleine Kugeln und wälze sie im Kokos.", "Stelle sie 1 Stunde kalt."]),
      'it': ("Le palle di neve al cocco", ["200 g di cocco grattugiato", "150 g di latte condensato"],
             ["Tieni un po' di cocco in un piatto.", "Mescola il resto con il latte condensato.", "Forma delle palline e passale nel cocco.", "Metti in frigo per 1 ora."])},
 18: {'fr': ("Le pain perdu en étoile", ["4 tranches de pain de mie", "1 œuf", "10 cl de lait", "1 cuillère de sucre", "un peu de beurre"],
             ["Découpe des étoiles dans le pain.", "Bats l'œuf avec le lait et le sucre.", "Trempe les étoiles dedans.", "Avec un adulte, fais-les dorer à la poêle dans le beurre."]),
      'en': ("Star French toast", ["4 slices of soft bread", "1 egg", "100 ml milk", "1 spoonful of sugar", "a little butter"],
             ["Cut stars out of the bread.", "Beat the egg with the milk and sugar.", "Dip the stars in the mixture.", "With a grown-up, fry them in butter until golden."]),
      'es': ("Torrijas de estrella", ["4 rebanadas de pan de molde", "1 huevo", "100 ml de leche", "1 cucharada de azúcar", "un poco de mantequilla"],
             ["Corta estrellas en el pan.", "Bate el huevo con la leche y el azúcar.", "Moja las estrellas en la mezcla.", "Con un adulto, dóralas en la sartén con mantequilla."]),
      'de': ("Sternen-Armer-Ritter", ["4 Scheiben Toastbrot", "1 Ei", "100 ml Milch", "1 Löffel Zucker", "etwas Butter"],
             ["Stich Sterne aus dem Brot aus.", "Verquirle das Ei mit Milch und Zucker.", "Tauche die Sterne hinein.", "Brate sie mit einem Erwachsenen in Butter goldbraun."]),
      'it': ("Il pane dolce a stella", ["4 fette di pane in cassetta", "1 uovo", "100 ml di latte", "1 cucchiaio di zucchero", "un po' di burro"],
             ["Ritaglia delle stelle nel pane.", "Sbatti l'uovo con il latte e lo zucchero.", "Immergi le stelle.", "Con un adulto, falle dorare in padella nel burro."])},
 22: {'fr': ("Les roulés à la cannelle", ["1 pâte feuilletée", "30 g de beurre fondu", "3 cuillères de sucre", "1 cuillère de cannelle"],
             ["Étale le beurre sur la pâte.", "Saupoudre de sucre et de cannelle.", "Roule la pâte et coupe-la en rondelles.", "Avec un adulte, fais cuire 15 à 20 minutes à 180 °C."]),
      'en': ("Cinnamon rolls", ["1 sheet of puff pastry", "30 g melted butter", "3 spoonfuls of sugar", "1 spoonful of cinnamon"],
             ["Spread the butter over the pastry.", "Sprinkle with sugar and cinnamon.", "Roll it up and cut it into slices.", "With a grown-up, bake for 15 to 20 minutes at 180 °C."]),
      'es': ("Rollitos de canela", ["1 lámina de hojaldre", "30 g de mantequilla derretida", "3 cucharadas de azúcar", "1 cucharada de canela"],
             ["Extiende la mantequilla sobre la masa.", "Espolvorea azúcar y canela.", "Enrolla la masa y córtala en rodajas.", "Con un adulto, hornea de 15 a 20 minutos a 180 °C."]),
      'de': ("Zimtschnecken", ["1 Rolle Blätterteig", "30 g geschmolzene Butter", "3 Löffel Zucker", "1 Löffel Zimt"],
             ["Bestreiche den Teig mit der Butter.", "Bestreue ihn mit Zucker und Zimt.", "Rolle ihn auf und schneide ihn in Scheiben.", "Backe sie mit einem Erwachsenen 15 bis 20 Minuten bei 180 °C."]),
      'it': ("Le girelle alla cannella", ["1 rotolo di pasta sfoglia", "30 g di burro fuso", "3 cucchiai di zucchero", "1 cucchiaio di cannella"],
             ["Spalma il burro sulla pasta.", "Cospargi di zucchero e cannella.", "Arrotola la pasta e tagliala a rondelle.", "Con un adulto, cuoci per 15-20 minuti a 180 °C."])},
}

# jour -> (vidéo, titre français : déjà traduit dans UI)
VIDEOS = {3: ("santasback", "Le père Noël est de retour"), 7: ("wheressanta", "Où est le père Noël ?"), 11: ("tired", "Un renne fatigué"),
          15: ("workshop", "L'atelier du père Noël"), 19: ("yulelog", "Bûche de Noël"), 23: ("takeoff", "C'est parti")}


def construire(lang, ui):
    cases = {}
    for j, t in BLAGUES.items():
        q, r = t[lang]
        cases[str(j)] = {"type": "blague", "titre": BLAGUE[lang], "texte": q + "\n\n" + r}
    for j, t in RECETTES.items():
        titre, ing, etapes = t[lang]
        cases[str(j)] = {"type": "recette", "titre": titre, "texte": INGREDIENTS[lang] + "\n" + "\n".join("• " + i for i in ing)
                         + "\n\n" + "\n".join("%d. %s" % (n + 1, e) for n, e in enumerate(etapes))}
    for j, (v, titre) in VIDEOS.items():
        assert lang == 'fr' or titre in ui, (lang, titre)
        cases[str(j)] = {"type": "video", "titre": ui.get(titre, titre), "video": v}
    return cases
