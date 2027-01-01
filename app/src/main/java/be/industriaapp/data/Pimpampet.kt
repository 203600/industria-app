package be.industriaapp.data

import be.industriaapp.t
import kotlin.random.Random

/** A question and a letter: whoever first calls out a word that fits both, gets the card. Pimpampet.swift has the same questions. */
data class Pimpampet(
    val names: List<String>,
    val cards: List<Int> = names.map { 0 },
    val question: String,
    val used: Set<String> = setOf(question),
    /** Null until the disc has stopped. */
    val letter: Char? = null,
    val lastLetter: Char? = null,
    /** How it was before the last card, for a wrong tap. */
    val before: Pimpampet? = null,
) {
    val winner get() = cards.indexOfFirst { it >= CARDS }.takeIf { it >= 0 }

    /** [player] gets the card, or nobody when it's null. */
    fun give(player: Int?, random: Random = Random.Default): Pimpampet {
        val next = question(used, random)
        return copy(
            cards = cards.mapIndexed { i, n -> if (i == player) n + 1 else n }, question = next,
            used = if (next in used) setOf(next) else used + next, letter = null, lastLetter = letter, before = copy(before = null),
        )
    }

    /** The same players, with questions they didn't have yet. */
    fun again() = give(null).copy(cards = names.map { 0 }, before = null)

    companion object {
        /** Whoever has this many cards first, wins. */
        const val CARDS = 10

        /** Without the letters that hardly any word starts with. */
        val letters get() = t("ABCDEFGHIJKLMNOPRSTUVW", "ABCDEFGHIJKLMNOPRSTUVWZ", "ABCDEFGHIJLMNOPRSTUV")

        fun start(names: List<String>) = Pimpampet(names, question = question(emptySet()))

        fun question(used: Set<String>, random: Random = Random.Default) = questions.filter { it !in used }.ifEmpty { questions }.random(random)

        /** Never the same letter twice in a row. */
        fun letter(last: Char?, random: Random = Random.Default) = letters.filter { it != last }.random(random)

        val questions get() = listOf(
            t("An animal", "Een dier", "Un animal"), t("Something you eat", "Iets om te eten", "Quelque chose à manger"),
            t("A drink", "Een drankje", "Une boisson"), t("A country", "Een land", "Un pays"), t("A city or town", "Een stad of dorp", "Une ville ou un village"),
            t("A first name", "Een voornaam", "Un prénom"), t("Something in a student room", "Iets op een kot", "Un objet dans un kot"),
            t("Something in a backpack", "Iets in een rugzak", "Un objet dans un sac à dos"), t("Something in a lab", "Iets in een labo", "Un objet dans un labo"),
            t("A word from a physics or maths class", "Een woord uit de les fysica of wiskunde", "Un mot du cours de physique ou de maths"),
            t("A reason to skip class", "Een reden om de les over te slaan", "Une raison de sécher un cours"),
            t("An excuse for a late report", "Een excuus voor een te laat verslag", "Une excuse pour un rapport en retard"),
            t("Something in Leuven", "Iets in Leuven", "Quelque chose à Louvain"),
            t("Something you see at a party", "Iets dat je op een feestje ziet", "Quelque chose qu'on voit en soirée"),
            t("Something you lose at a party", "Iets dat je kwijtraakt op een feestje", "Quelque chose qu'on perd en soirée"),
            t("A theme for a party", "Een thema voor een feestje", "Un thème de soirée"),
            t("Something at a cantus", "Iets op een cantus", "Quelque chose à un cantus"),
            t("Something you take on a ski trip", "Iets dat je meeneemt op skireis", "Quelque chose qu'on emporte au ski"),
            t("Something at a festival", "Iets op een festival", "Quelque chose à un festival"), t("A job", "Een beroep", "Un métier"),
            t("A student job", "Een studentenjob", "Un job d'étudiant"), t("A sport or a game", "Een sport of een spel", "Un sport ou un jeu"),
            t("A hobby", "Een hobby", "Un loisir"), t("A film or a series", "Een film of een serie", "Un film ou une série"),
            t("A singer or a band", "Een zanger of een groep", "Un chanteur ou un groupe"), t("A song", "Een liedje", "Une chanson"),
            t("A famous person", "Een bekend persoon", "Une célébrité"),
            t("Someone from a cartoon, a comic or a game", "Iemand uit een tekenfilm, strip of game", "Un personnage de dessin animé, de BD ou de jeu"),
            t("A brand", "Een merk", "Une marque"), t("An app or a website", "Een app of een website", "Une appli ou un site"),
            t("Something with a plug or a battery", "Iets met een stekker of batterij", "Quelque chose qui marche à l'électricité"),
            t("Something in a toolbox", "Iets in een gereedschapskist", "Un objet dans une boîte à outils"),
            t("Something made of metal", "Iets van metaal", "Quelque chose en métal"), t("Something made of wood", "Iets van hout", "Quelque chose en bois"),
            t("Something round", "Iets ronds", "Quelque chose de rond"), t("Something soft", "Iets zachts", "Quelque chose de doux"),
            t("Something green", "Iets groens", "Quelque chose de vert"), t("Something red", "Iets roods", "Quelque chose de rouge"),
            t("Something white", "Iets wits", "Quelque chose de blanc"),
            t("Something small enough for your pocket", "Iets dat in je broekzak past", "Quelque chose qui tient dans ta poche"),
            t("Something bigger than a car", "Iets groter dan een auto", "Quelque chose de plus grand qu'une voiture"),
            t("Something very expensive", "Iets heel duurs", "Quelque chose de très cher"),
            t("Something that costs less than one euro", "Iets dat minder dan een euro kost", "Quelque chose à moins d'un euro"),
            t("Something that breaks easily", "Iets dat snel stukgaat", "Quelque chose qui se casse vite"),
            t("Something that smells", "Iets dat ruikt", "Quelque chose qui sent"),
            t("Something that makes noise", "Iets dat lawaai maakt", "Quelque chose qui fait du bruit"),
            t("Something in the kitchen", "Iets in de keuken", "Quelque chose dans la cuisine"),
            t("Something in the bathroom", "Iets in de badkamer", "Quelque chose dans la salle de bains"),
            t("Something in the fridge", "Iets in de koelkast", "Quelque chose dans le frigo"),
            t("Something on a pizza", "Iets op een pizza", "Quelque chose sur une pizza"),
            t("Something for breakfast", "Iets voor het ontbijt", "Quelque chose au petit-déjeuner"),
            t("Something to wear", "Iets om aan te trekken", "Quelque chose à porter"),
            t("Something in a supermarket", "Iets in een supermarkt", "Quelque chose au supermarché"),
            t("Something in a garden or a park", "Iets in een tuin of park", "Quelque chose dans un jardin ou un parc"),
            t("Something in the street", "Iets op straat", "Quelque chose dans la rue"),
            t("Something in a station", "Iets in een station", "Quelque chose dans une gare"),
            t("Something at the beach", "Iets op het strand", "Quelque chose à la plage"),
            t("Something in the sea", "Iets in de zee", "Quelque chose dans la mer"),
            t("Something in the sky or in space", "Iets in de lucht of in de ruimte", "Quelque chose dans le ciel ou l'espace"),
            t("A way to travel", "Een manier om te reizen", "Une façon de voyager"), t("A part of the body", "Een lichaamsdeel", "Une partie du corps"),
            t("Something at the doctor's", "Iets bij de dokter", "Quelque chose chez le médecin"),
            t("A character trait", "Een karaktertrek", "Un trait de caractère"), t("A compliment", "Een compliment", "Un compliment"),
            t("Something you say in an argument", "Iets dat je zegt tijdens een ruzie", "Un mot qu'on dit pendant une dispute"),
            t("Something you're afraid of", "Iets waar je bang van bent", "Quelque chose qui fait peur"),
            t("Something you do in bed", "Iets dat je in bed doet", "Quelque chose qu'on fait au lit"),
            t("Something you do on a Sunday", "Iets dat je op zondag doet", "Quelque chose qu'on fait le dimanche"),
            t("Something you shouldn't say to a professor", "Iets dat je niet tegen een prof zegt", "Quelque chose à ne pas dire à un prof"),
            t("Something your parents say", "Iets dat je ouders zeggen", "Quelque chose que disent tes parents"), t("A present", "Een cadeau", "Un cadeau"),
            t("Something for Christmas or New Year", "Iets voor Kerstmis of Nieuwjaar", "Quelque chose pour Noël ou le Nouvel An"),
            t("A word in another language", "Een woord in een andere taal", "Un mot dans une autre langue"),
            t("A word of exactly five letters", "Een woord van precies vijf letters", "Un mot de cinq lettres exactement"),
            t("A verb", "Een werkwoord", "Un verbe"),
        )
    }
}
