# Textes SantaTrackExplor — français (langue de référence)
import json
HISTOIRES = json.load(open(__import__('os').path.join(__import__('os').path.dirname(__import__('os').path.abspath(__file__)), 'histoires_fr.json'), encoding='utf-8'))

# 24 cases : type = blague | recette | video | histoire
CALENDRIER = [
 {"type": "blague", "titre": "La blague du jour", "texte": "Que dit un bonhomme de neige à un autre bonhomme de neige ?\n\n« Tu ne trouves pas que ça sent la carotte ? »"},
 {"type": "recette", "titre": "Le chocolat chaud du pôle Nord", "texte": "Ingrédients (pour 2) :\n• 2 tasses de lait\n• 4 carrés de chocolat\n• 1 cuillère de sucre\n• 1 pincée de cannelle\n• de la chantilly\n\n1. Avec un adulte, fais chauffer le lait doucement dans une casserole.\n2. Ajoute le chocolat en morceaux et remue jusqu'à ce qu'il fonde.\n3. Ajoute le sucre et la cannelle.\n4. Verse dans les tasses et pose une montagne de chantilly dessus.\n\nC'est la boisson préférée du père Noël avant de partir !"},
 {"type": "video", "titre": "La voiture des lutins", "video": "carpool", "texte": "Les lutins ont une voiture… mais ils ne sont pas d'accord sur qui conduit !"},
 {"type": "histoire", "histoire": 0},
 {"type": "blague", "titre": "La blague du jour", "texte": "Pourquoi les rennes du père Noël ne se perdent-ils jamais ?\n\nParce que le nez de Rudolph, c'est le meilleur GPS du monde !"},
 {"type": "recette", "titre": "Les sablés étoiles", "texte": "Ingrédients :\n• 250 g de farine\n• 125 g de beurre mou\n• 100 g de sucre\n• 1 œuf\n• 1 sachet de sucre vanillé\n\n1. Mélange le beurre et le sucre, puis ajoute l'œuf.\n2. Ajoute la farine et le sucre vanillé, et fais une boule de pâte.\n3. Étale la pâte et découpe des étoiles avec un emporte-pièce.\n4. Avec un adulte, fais cuire 10 minutes à 180 °C.\n\nTu peux les décorer avec du glaçage et des perles de sucre !"},
 {"type": "video", "titre": "Une journée au musée", "video": "museum", "texte": "Le père Noël visite un musée… et les lutins font des bêtises."},
 {"type": "histoire", "histoire": 1},
 {"type": "blague", "titre": "La blague du jour", "texte": "Qu'est-ce qui a une barbe blanche, un manteau rouge et qui fait « oh oh oh » ?\n\nLe père Noël qui rit à l'envers !"},
 {"type": "recette", "titre": "Les bonshommes de neige en banane", "texte": "Ingrédients :\n• 1 banane\n• 1 clémentine\n• quelques raisins secs\n• 1 petit morceau de carotte\n• des bâtonnets\n\n1. Coupe la banane en rondelles épaisses (demande de l'aide à un adulte).\n2. Enfile 3 rondelles sur un bâtonnet : c'est le corps du bonhomme.\n3. Fais les yeux et les boutons avec les raisins secs, et le nez avec la carotte.\n4. Un quartier de clémentine fait un joli bonnet !\n\nUn goûter tout mignon et plein de vitamines."},
 {"type": "video", "titre": "À l'épreuve des pingouins", "video": "penguinproof", "texte": "Les lutins testent les jouets… avec l'aide des pingouins !"},
 {"type": "histoire", "histoire": 2},
 {"type": "blague", "titre": "La blague du jour", "texte": "Que fait un sapin quand il a froid ?\n\nIl met sa guirlande comme écharpe !"},
 {"type": "recette", "titre": "Les truffes au chocolat", "texte": "Ingrédients :\n• 200 g de chocolat\n• 10 cl de crème liquide\n• du cacao en poudre\n\n1. Avec un adulte, fais chauffer la crème, puis verse-la sur le chocolat en morceaux.\n2. Mélange jusqu'à obtenir une pâte lisse, puis mets-la 2 heures au frigo.\n3. Forme des petites boules avec tes mains.\n4. Roule-les dans le cacao.\n\nMets-les dans une jolie boîte : c'est un super cadeau fait maison !"},
 {"type": "video", "titre": "Les rennes s'inquiètent", "video": "reindeerworries", "texte": "Les rennes se font du souci avant le grand départ."},
 {"type": "histoire", "histoire": 3},
 {"type": "blague", "titre": "La blague du jour", "texte": "Pourquoi le père Noël passe-t-il par la cheminée ?\n\nParce que passer par la porte, ce serait beaucoup trop facile !"},
 {"type": "recette", "titre": "Les sapins en pain d'épices", "texte": "Ingrédients :\n• des tranches de pain d'épices\n• du fromage blanc ou du glaçage\n• des bonbons et des pépites de couleur\n\n1. Avec un emporte-pièce, découpe des sapins dans le pain d'épices.\n2. Étale un peu de glaçage dessus.\n3. Décore avec les bonbons comme si c'étaient des boules de Noël.\n4. Une petite étoile en haut, et c'est prêt !"},
 {"type": "video", "titre": "Toutes lumières éteintes", "video": "likealight", "texte": "Panne de courant au pôle Nord : les lutins doivent tout rallumer !"},
 {"type": "histoire", "histoire": 4},
 {"type": "blague", "titre": "La blague du jour", "texte": "Quel est le dessert préféré des bonshommes de neige ?\n\nLe sorbet, bien sûr… mais surtout pas la fondue !"},
 {"type": "recette", "titre": "Les biscuits pour le père Noël", "texte": "Ingrédients :\n• 200 g de farine\n• 100 g de beurre mou\n• 80 g de sucre roux\n• 1 œuf\n• 100 g de pépites de chocolat\n\n1. Mélange le beurre et le sucre, puis ajoute l'œuf.\n2. Ajoute la farine et les pépites de chocolat.\n3. Fais des petits tas sur une plaque.\n4. Avec un adulte, fais cuire 12 minutes à 180 °C.\n\nLe 24 au soir, laisse-en quelques-uns près du sapin avec un verre de lait… et une carotte pour les rennes !"},
 {"type": "video", "titre": "Le décollage du père Noël", "video": "liftoff", "texte": "Ça y est, c'est bientôt le grand départ !"},
 {"type": "histoire", "histoire": 5},
]

# Réponse du père Noël à la lettre
LETTRE = {
 "cher": "Cher {nom},",
 "enfant": "mon enfant",
 "intro": [
  "Ta lettre est bien arrivée au pôle Nord ! Un pingouin facteur me l'a apportée ce matin, encore toute froide de son voyage.",
  "Quelle joie de recevoir ta lettre ! Les lutins l'ont lue avec moi au coin du feu, et Rudolph a même fait briller son nez.",
  "Ta lettre vient d'atterrir sur mon bureau, entre une tasse de chocolat chaud et une pile de dessins d'enfants du monde entier."],
 "mots_sage": ["sage"], "sage": "Tu me dis que tu as été sage : les lutins qui surveillent le grand livre me l'ont confirmé, ils ont souri en voyant ton nom. ",
 "mots_fratrie": ["frère", "soeur", "sœur"], "fratrie": "J'ai vu que tu pensais aussi à ta famille, et ça, c'est le plus beau des cadeaux. ",
 "mots_parents": ["maman", "papa"], "parents": "Ça m'a fait chaud au cœur de te lire parler de ta famille. ",
 "lu": "J'ai lu chacun de tes mots avec beaucoup d'attention. ",
 "liste": "J'ai aussi jeté un œil à ta liste : {idees}. Mes lutins sont déjà au travail dans l'atelier, mais chut, c'est une surprise !",
 "atelier": "Mes lutins travaillent jour et nuit dans l'atelier pour que tout soit prêt à temps.",
 "fin": [
  "Le soir du 24 décembre, n'oublie pas d'aller te coucher tôt : je ne passe que quand les enfants dorment !",
  "Le 24 décembre au soir, guette le ciel : si tu vois une étoile qui file un peu trop vite, c'est peut-être mon traîneau.",
  "Pour le 24 au soir, un petit verre de lait et une carotte pour les rennes me feraient très plaisir."],
 "bisous": "Je t'embrasse très fort, avec mes rennes et tous les lutins.",
}

UI = {}
JEUX = {}
