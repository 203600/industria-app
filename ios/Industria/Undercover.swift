import Foundation

enum Role {
    case civilian, undercover, mrWhite

    var label: String {
        switch self {
        case .civilian: return t("Civilian", "Burger", "Civil")
        case .undercover: return "Undercover"
        case .mrWhite: return "Mr. White"
        }
    }
}

/// Everyone gets the same word, except the undercover, whose word looks like it, and Mr. White, who gets none.
struct Undercover {
    var names: [String]
    var roles: [Role]
    var word: String
    var undercoverWord: String
    /// The player who looks at the word now. As large as the number of players once everyone has.
    var showing = 0
    var out: Set<Int> = []
    /// The player who was voted out last, whose role is on screen.
    var revealed: Int?
    var whiteGuessed = false
    /// Who speaks first after the last vote.
    var starter = 0

    /// The word of `player`, or nil for Mr. White.
    func word(of player: Int) -> String? {
        switch roles[player] {
        case .civilian: return word
        case .undercover: return undercoverWord
        case .mrWhite: return nil
        }
    }

    var alive: [Int] { roles.indices.filter { !out.contains($0) } }

    /// True when the civilians won, false when the others did, or nil while the game goes on.
    var civiliansWon: Bool? {
        if whiteGuessed { return false }
        let civilians = alive.filter { roles[$0] == .civilian }.count, others = alive.count - civilians
        return others == 0 ? true : others >= civilians ? false : nil
    }

    mutating func voteOut(_ player: Int) {
        out.insert(player)
        revealed = player
        chooseStarter()
    }

    /// Mr. White would give away too much by going first.
    private mutating func chooseStarter() { starter = alive.filter { roles[$0] != .mrWhite }.randomElement() ?? 0 }

    static func start(_ names: [String], undercovers: Int, white: Bool, used: Set<String> = []) -> Undercover {
        let special = Array(repeating: Role.undercover, count: undercovers) + (white ? [.mrWhite] : [])
        let roles = (special + Array(repeating: .civilian, count: names.count - special.count)).shuffled()
        let fresh = words.filter { !used.contains($0.0) && !used.contains($0.1) }
        let pair = (fresh.isEmpty ? words : fresh).randomElement()!
        let swapped = Bool.random()
        var game = Undercover(names: names, roles: roles, word: swapped ? pair.1 : pair.0, undercoverWord: swapped ? pair.0 : pair.1)
        game.chooseStarter()
        return game
    }

    /// How many undercovers fit, so that the civilians start with a clear majority.
    static func most(_ players: Int, white: Bool) -> Int { min(max((players - 1) / 2 - (white ? 1 : 0), 1), 3) }

    /// Undercover.kt has the same words.
    static var words: [(String, String)] { [
        ("Alma", t("Fast food", "Frituur", "Friterie")), ("Toledo", "KU Loket"),
        ("Leuven", t("Ghent", "Gent", "Gand")), (t("Old Market", "Oude Markt", "Oude Markt"), "Bondgenotenlaan"),
        ("Groep T", "Arenberg"), ("Recup", "Oude Markt"),
        (t("Student room", "Kot", "Kot"), "Hotel"), (t("Exam", "Examen", "Examen"), t("Driving test", "Rijexamen", "Examen de conduite")),
        (t("Professor", "Prof", "Prof"), t("Assistant", "Assistent", "Assistant")), (t("Lecture", "Hoorcollege", "Cours magistral"), t("Film", "Film", "Film")),
        (t("Library", "Bibliotheek", "Bibliothèque"), t("Bookshop", "Boekenwinkel", "Librairie")), ("Cantus", "Karaoke"),
        (t("Ski trip", "Skireis", "Voyage au ski"), t("Beach holiday", "Strandvakantie", "Vacances à la plage")), (t("Engineer", "Ingenieur", "Ingénieur"), t("Architect", "Architect", "Architecte")),
        (t("Laptop", "Laptop", "Ordinateur portable"), "Tablet"), (t("Calculator", "Rekenmachine", "Calculatrice"), t("Phone", "Gsm", "Téléphone")),
        (t("Soldering iron", "Soldeerbout", "Fer à souder"), t("Hair straightener", "Stijltang", "Lisseur")), ("Robot", t("Drone", "Drone", "Drone")),
        (t("Bicycle", "Fiets", "Vélo"), t("Scooter", "Step", "Trottinette")), (t("Train", "Trein", "Train"), t("Tram", "Tram", "Tram")),
        (t("Chips", "Frieten", "Frites"), t("Croquettes", "Kroketten", "Croquettes")), (t("Waffle", "Wafel", "Gaufre"), t("Pancake", "Pannenkoek", "Crêpe")),
        (t("Pizza", "Pizza", "Pizza"), "Lasagne"), (t("Coffee", "Koffie", "Café"), t("Energy drink", "Energiedrank", "Boisson énergisante")),
        (t("Chocolate", "Chocolade", "Chocolat"), "Speculoos"), (t("Mayonnaise", "Mayonaise", "Mayonnaise"), "Ketchup"),
        ("Spaghetti", t("Noodles", "Noedels", "Nouilles")), (t("Apple", "Appel", "Pomme"), t("Pear", "Peer", "Poire")),
        (t("Dog", "Hond", "Chien"), t("Wolf", "Wolf", "Loup")), (t("Pigeon", "Duif", "Pigeon"), t("Seagull", "Meeuw", "Mouette")),
        (t("Bee", "Bij", "Abeille"), t("Wasp", "Wesp", "Guêpe")), (t("Sheep", "Schaap", "Mouton"), t("Goat", "Geit", "Chèvre")),
        (t("Football", "Voetbal", "Football"), t("Rugby", "Rugby", "Rugby")), (t("Tennis", "Tennis", "Tennis"), "Padel"),
        (t("Swimming pool", "Zwembad", "Piscine"), t("Sea", "Zee", "Mer")), (t("Festival", "Festival", "Festival"), t("Fair", "Kermis", "Foire")),
        ("Instagram", "TikTok"), ("Netflix", t("Cinema", "Bioscoop", "Cinéma")),
        ("Harry Potter", "Gandalf"), (t("Pirate", "Piraat", "Pirate"), t("Viking", "Viking", "Viking")),
        (t("Vampire", "Vampier", "Vampire"), "Zombie"), ("Sinterklaas", t("Father Christmas", "Kerstman", "Père Noël")),
        (t("Umbrella", "Paraplu", "Parapluie"), t("Raincoat", "Regenjas", "Imperméable")), (t("Shower", "Douche", "Douche"), t("Bath", "Bad", "Bain")),
        (t("Bed", "Bed", "Lit"), t("Sofa", "Zetel", "Canapé")), (t("Alarm clock", "Wekker", "Réveil"), t("Kitchen timer", "Kookwekker", "Minuteur")),
        (t("Glasses", "Bril", "Lunettes"), t("Contact lenses", "Contactlenzen", "Lentilles")), (t("Guitar", "Gitaar", "Guitare"), t("Violin", "Viool", "Violon")),
        (t("Doctor", "Dokter", "Médecin"), t("Vet", "Dierenarts", "Vétérinaire")), (t("Snow", "Sneeuw", "Neige"), t("Hail", "Hagel", "Grêle")),
    ] }
}

/// What the players chose before the game, and the words they already had.
struct UndercoverSetup {
    var names = Array(repeating: "", count: 5)
    var undercovers = 1
    var white = false
    var used: Set<String> = []
}
