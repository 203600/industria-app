package be.industriaapp.data

import be.industriaapp.t
import kotlin.random.Random

enum class Role {
    CIVILIAN, UNDERCOVER, MR_WHITE;

    val label get() = when (this) {
        CIVILIAN -> t("Civilian", "Burger", "Civil")
        UNDERCOVER -> "Undercover"
        MR_WHITE -> "Mr. White"
    }
}

/** Everyone gets the same word, except the undercover, whose word looks like it, and Mr. White, who gets none. */
data class Undercover(
    val names: List<String>,
    val roles: List<Role>,
    val word: String,
    val undercoverWord: String,
    /** The player who looks at the word now. As large as the number of players once everyone has. */
    val showing: Int = 0,
    val out: Set<Int> = emptySet(),
    /** The player who was voted out last, whose role is on screen. */
    val revealed: Int? = null,
    val whiteGuessed: Boolean = false,
) {
    /** The word of [player], or null for Mr. White. */
    fun wordOf(player: Int) = when (roles[player]) {
        Role.CIVILIAN -> word
        Role.UNDERCOVER -> undercoverWord
        Role.MR_WHITE -> null
    }

    val alive get() = roles.indices - out

    /** True when the civilians won, false when the others did, or null while the game goes on. */
    val civiliansWon: Boolean? get() {
        if (whiteGuessed) return false
        val (civilians, others) = alive.partition { roles[it] == Role.CIVILIAN }
        return if (others.isEmpty()) true else if (others.size >= civilians.size) false else null
    }

    fun voteOut(player: Int) = copy(out = out + player, revealed = player)

    companion object {
        fun start(names: List<String>, undercovers: Int, white: Boolean, random: Random = Random.Default, used: Set<String> = emptySet()): Undercover {
            val special = List(undercovers) { Role.UNDERCOVER } + List(if (white) 1 else 0) { Role.MR_WHITE }
            val roles = (special + List(names.size - special.size) { Role.CIVILIAN }).shuffled(random)
            val fresh = words.filter { it.first !in used && it.second !in used }.ifEmpty { words }
            val (one, two) = fresh.random(random).toList().shuffled(random)
            return Undercover(names, roles, one, two)
        }

        /** How many undercovers fit, so that the civilians start with a clear majority. */
        fun most(players: Int, white: Boolean) = ((players - 1) / 2 - if (white) 1 else 0).coerceIn(1, 3)

        /** Undercover.swift has the same words. */
        val words get() = listOf(
            "Alma" to t("Fast food", "Frituur", "Friterie"), "Toledo" to "KU Loket", "Leuven" to t("Ghent", "Gent", "Gand"),
            t("Old Market", "Oude Markt", "Oude Markt") to "Bondgenotenlaan", "Groep T" to "Arenberg", "Recup" to "Oude Markt",
            t("Student room", "Kot", "Kot") to "Hotel", t("Exam", "Examen", "Examen") to t("Driving test", "Rijexamen", "Examen de conduite"),
            t("Professor", "Prof", "Prof") to t("Assistant", "Assistent", "Assistant"), t("Lecture", "Hoorcollege", "Cours magistral") to t("Film", "Film", "Film"),
            t("Library", "Bibliotheek", "Bibliothèque") to t("Bookshop", "Boekenwinkel", "Librairie"), "Cantus" to "Karaoke",
            t("Ski trip", "Skireis", "Voyage au ski") to t("Beach holiday", "Strandvakantie", "Vacances à la plage"), t("Engineer", "Ingenieur", "Ingénieur") to t("Architect", "Architect", "Architecte"),
            t("Laptop", "Laptop", "Ordinateur portable") to "Tablet", t("Calculator", "Rekenmachine", "Calculatrice") to t("Phone", "Gsm", "Téléphone"),
            t("Soldering iron", "Soldeerbout", "Fer à souder") to t("Hair straightener", "Stijltang", "Lisseur"), "Robot" to t("Drone", "Drone", "Drone"),
            t("Bicycle", "Fiets", "Vélo") to t("Scooter", "Step", "Trottinette"), t("Train", "Trein", "Train") to t("Tram", "Tram", "Tram"),
            t("Chips", "Frieten", "Frites") to t("Croquettes", "Kroketten", "Croquettes"), t("Waffle", "Wafel", "Gaufre") to t("Pancake", "Pannenkoek", "Crêpe"),
            t("Pizza", "Pizza", "Pizza") to "Lasagne", t("Coffee", "Koffie", "Café") to t("Energy drink", "Energiedrank", "Boisson énergisante"),
            t("Chocolate", "Chocolade", "Chocolat") to "Speculoos", t("Mayonnaise", "Mayonaise", "Mayonnaise") to "Ketchup",
            "Spaghetti" to t("Noodles", "Noedels", "Nouilles"), t("Apple", "Appel", "Pomme") to t("Pear", "Peer", "Poire"),
            t("Dog", "Hond", "Chien") to t("Wolf", "Wolf", "Loup"), t("Pigeon", "Duif", "Pigeon") to t("Seagull", "Meeuw", "Mouette"),
            t("Bee", "Bij", "Abeille") to t("Wasp", "Wesp", "Guêpe"), t("Sheep", "Schaap", "Mouton") to t("Goat", "Geit", "Chèvre"),
            t("Football", "Voetbal", "Football") to t("Rugby", "Rugby", "Rugby"), t("Tennis", "Tennis", "Tennis") to "Padel",
            t("Swimming pool", "Zwembad", "Piscine") to t("Sea", "Zee", "Mer"), t("Festival", "Festival", "Festival") to t("Fair", "Kermis", "Foire"),
            "Instagram" to "TikTok", "Netflix" to t("Cinema", "Bioscoop", "Cinéma"), "Harry Potter" to "Gandalf",
            t("Pirate", "Piraat", "Pirate") to t("Viking", "Viking", "Viking"), t("Vampire", "Vampier", "Vampire") to "Zombie",
            "Sinterklaas" to t("Father Christmas", "Kerstman", "Père Noël"), t("Umbrella", "Paraplu", "Parapluie") to t("Raincoat", "Regenjas", "Imperméable"),
            t("Shower", "Douche", "Douche") to t("Bath", "Bad", "Bain"), t("Bed", "Bed", "Lit") to t("Sofa", "Zetel", "Canapé"),
            t("Alarm clock", "Wekker", "Réveil") to t("Kitchen timer", "Kookwekker", "Minuteur"), t("Glasses", "Bril", "Lunettes") to t("Contact lenses", "Contactlenzen", "Lentilles"),
            t("Guitar", "Gitaar", "Guitare") to t("Violin", "Viool", "Violon"), t("Doctor", "Dokter", "Médecin") to t("Vet", "Dierenarts", "Vétérinaire"),
            t("Snow", "Sneeuw", "Neige") to t("Hail", "Hagel", "Grêle"),
        )
    }
}
