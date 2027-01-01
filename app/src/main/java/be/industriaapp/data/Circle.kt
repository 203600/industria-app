package be.industriaapp.data

import be.industriaapp.t
import kotlin.random.Random
import org.json.JSONObject

/** [rank] goes from 1, the ace, to 13, the king. */
data class PlayingCard(val rank: Int, val suit: Int) {
    val red get() = suit == 1 || suit == 2
    /** With a sign that keeps the phone from drawing the suit as an emoji. */
    val sign get() = "♠♥♦♣"[suit] + "\uFE0E"

    companion object {
        fun name(rank: Int) = when (rank) {
            1 -> t("A", "A", "A")
            11 -> t("J", "B", "V")
            12 -> t("Q", "V", "D")
            13 -> t("K", "H", "R")
            else -> "$rank"
        }
    }
}

data class CircleRule(val title: String, val text: String)

/** Circle of Death: take a card from the circle and do what it says. Circle.swift has the same rules. */
data class CircleGame(
    val names: List<String>,
    /** Null where a card was taken from the circle. */
    val circle: List<PlayingCard?>,
    /** Whose turn it is to take a card. */
    val turn: Int = 0,
    val card: PlayingCard? = null,
    val drawer: Int = 0,
    val kings: Int = 0,
    /** The player who took the last card of each rank in [STAYS]. */
    val masters: Map<Int, Int> = emptyMap(),
    /** The player and what they wrote down, for the cards in [NOTED]. */
    val notes: Map<PlayingCard, Pair<Int, String>> = emptyMap(),
) {
    fun take(place: Int): CircleGame {
        val taken = circle[place] ?: return this
        return copy(
            circle = circle.mapIndexed { i, card -> card.takeIf { i != place } }, card = taken, drawer = turn, turn = (turn + 1) % names.size,
            kings = if (taken.rank == KING) kings + 1 else kings, masters = if (taken.rank in STAYS) masters + (taken.rank to turn) else masters,
        )
    }

    fun takeAny(random: Random = Random.Default) = circle.indices.filter { circle[it] != null }.randomOrNull(random)?.let(::take) ?: this

    fun note(text: String) = if (card == null) this else copy(notes = notes + (card to (drawer to text)))

    val lastKing get() = card?.rank == KING && kings == 4

    companion object {
        const val KING = 13
        /** The thumb master and the question master, until someone else takes the same card. */
        val STAYS = setOf(5, 12)
        /** The mate and the rule that someone made, which are easily forgotten. */
        val NOTED = setOf(8, 11)

        fun start(names: List<String>, random: Random = Random.Default) =
            CircleGame(names, (1..13).flatMap { rank -> (0..3).map { PlayingCard(rank, it) } }.shuffled(random))

        /** The usual rules, for the ace first. Every group plays it a bit differently, so students can change them. */
        val rules get() = listOf(
            CircleRule(t("Waterfall", "Waterval", "Cascade"), t("Everyone starts drinking together. You may only stop when the person before you stops.", "Iedereen begint samen te drinken. Je mag pas stoppen als wie voor je zit stopt.", "Tout le monde commence à boire. Tu ne peux arrêter que quand la personne avant toi arrête.")),
            CircleRule(t("You", "Jij", "Toi"), t("Choose someone who drinks.", "Kies iemand die drinkt.", "Choisis quelqu'un qui boit.")),
            CircleRule(t("Me", "Ik", "Moi"), t("You drink.", "Je drinkt zelf.", "Tu bois.")),
            CircleRule(t("Floor", "Vloer", "Sol"), t("The last one to touch the floor drinks.", "Wie het laatst de vloer aanraakt, drinkt.", "Le dernier à toucher le sol boit.")),
            CircleRule(t("Thumb master", "Duimmeester", "Maître du pouce"), t("Put your thumb on the table whenever you like. The last one to do the same drinks. This goes on until the next 5.", "Leg je duim op tafel wanneer je wil. Wie je het laatst nadoet, drinkt. Dit blijft tot de volgende 5.", "Pose ton pouce sur la table quand tu veux. Le dernier à t'imiter boit. Valable jusqu'au prochain 5.")),
            CircleRule(t("Never have I ever", "Ik heb nog nooit", "Je n'ai jamais"), t("Say something you've never done. Whoever has done it drinks.", "Zeg iets dat je nog nooit gedaan hebt. Wie het wel al deed, drinkt.", "Dis une chose que tu n'as jamais faite. Ceux qui l'ont faite boivent.")),
            CircleRule(t("Heaven", "Hemel", "Ciel"), t("The last one to point at the sky drinks.", "Wie het laatst naar de hemel wijst, drinkt.", "Le dernier à montrer le ciel boit.")),
            CircleRule(t("Mate", "Maat", "Partenaire"), t("Choose a mate. From now on, you drink together.", "Kies een maat. Vanaf nu drinken jullie samen.", "Choisis un partenaire. À partir de maintenant, vous buvez ensemble.")),
            CircleRule(t("Rhyme", "Rijm", "Rime"), t("Say a word. In turn, everyone says a word that rhymes with it. Whoever can't, drinks.", "Zeg een woord. Om de beurt zegt iedereen iets dat erop rijmt. Wie niets meer weet, drinkt.", "Dis un mot. Chacun à son tour trouve une rime. Celui qui n'en trouve plus boit.")),
            CircleRule(t("Category", "Categorie", "Catégorie"), t("Choose a category. In turn, everyone names something from it. Whoever can't, drinks.", "Kies een categorie. Om de beurt noemt iedereen er iets uit. Wie niets meer weet, drinkt.", "Choisis une catégorie. Chacun à son tour cite un exemple. Celui qui n'en trouve plus boit.")),
            CircleRule(t("New rule", "Nieuwe regel", "Nouvelle règle"), t("Make up a rule for the rest of the game. Whoever breaks it drinks.", "Verzin een regel voor de rest van het spel. Wie hem breekt, drinkt.", "Invente une règle pour le reste de la partie. Celui qui l'enfreint boit.")),
            CircleRule(t("Question master", "Vraagmeester", "Maître des questions"), t("Whoever answers a question of yours drinks. This goes on until the next queen.", "Wie antwoordt op een vraag van jou, drinkt. Dit blijft tot de volgende vrouw.", "Celui qui répond à une de tes questions boit. Valable jusqu'à la prochaine dame.")),
            CircleRule(t("King's cup", "Koningsbeker", "Coupe du roi"), t("Pour some of your drink into the cup in the middle. Whoever takes the fourth king drinks it.", "Giet wat van je drankje in de beker in het midden. Wie de vierde koning trekt, drinkt hem leeg.", "Verse un peu de ta boisson dans la coupe au milieu. Celui qui tire le quatrième roi la boit.")),
        )

        fun read(text: String?): Map<Int, CircleRule> = runCatching {
            val saved = JSONObject(text!!)
            saved.keys().asSequence().associate { key -> key.toInt() to saved.getJSONObject(key).let { CircleRule(it.getString("title"), it.getString("text")) } }
        }.getOrDefault(emptyMap())

        fun write(rules: Map<Int, CircleRule>): String =
            JSONObject().apply { rules.forEach { (rank, rule) -> put("$rank", JSONObject().put("title", rule.title).put("text", rule.text)) } }.toString()
    }
}
