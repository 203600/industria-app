import Foundation

/// `rank` goes from 1, the ace, to 13, the king.
struct PlayingCard: Hashable {
    let rank: Int
    let suit: Int

    var red: Bool { suit == 1 || suit == 2 }
    /// With a sign that keeps the phone from drawing the suit as an emoji.
    var sign: String { ["♠", "♥", "♦", "♣"][suit] + "\u{FE0E}" }

    static func name(_ rank: Int) -> String {
        switch rank {
        case 1: return "A"
        case 11: return t("J", "B", "V")
        case 12: return t("Q", "V", "D")
        case 13: return t("K", "H", "R")
        default: return "\(rank)"
        }
    }
}

struct CircleRule: Codable, Equatable {
    var title: String
    var text: String
}

/// Circle of Death: take a card from the circle and do what it says. Circle.kt has the same rules.
struct CircleGame: Equatable {
    struct Note: Equatable {
        let player: Int
        var text: String
    }

    static let king = 13
    /// The thumb master and the question master, until someone else takes the same card.
    static let stays: Set<Int> = [5, 12]
    /// The mate and the rule that someone made, which are easily forgotten.
    static let noted: Set<Int> = [8, 11]

    let names: [String]
    /// Nil where a card was taken from the circle.
    var circle: [PlayingCard?]
    /// Whose turn it is to take a card.
    var turn = 0
    var card: PlayingCard?
    var drawer = 0
    var kings = 0
    /// The player who took the last card of each rank in `stays`.
    var masters: [Int: Int] = [:]
    /// What the players wrote down, for the cards in `noted`.
    var notes: [PlayingCard: Note] = [:]

    init(_ names: [String]) {
        self.names = names
        circle = (1...13).flatMap { rank in (0..<4).map { PlayingCard(rank: rank, suit: $0) } }.shuffled()
    }

    var lastKing: Bool { card?.rank == Self.king && kings == 4 }
    var empty: Bool { circle.allSatisfy { $0 == nil } }

    mutating func take(_ place: Int) {
        guard let taken = circle[place] else { return }
        circle[place] = nil
        card = taken
        drawer = turn
        if taken.rank == Self.king { kings += 1 }
        if Self.stays.contains(taken.rank) { masters[taken.rank] = turn }
        turn = (turn + 1) % names.count
    }

    mutating func takeAny() {
        if let place = circle.indices.filter({ circle[$0] != nil }).randomElement() { take(place) }
    }

    mutating func note(_ text: String) {
        if let card { notes[card] = Note(player: drawer, text: text) }
    }

    /// The usual rules, for the ace first. Every group plays it a bit differently, so students can change them.
    static var rules: [CircleRule] { [
        CircleRule(title: t("Waterfall", "Waterval", "Cascade"), text: t("Everyone starts drinking together. You may only stop when the person before you stops.", "Iedereen begint samen te drinken. Je mag pas stoppen als wie voor je zit stopt.", "Tout le monde commence à boire. Tu ne peux arrêter que quand la personne avant toi arrête.")),
        CircleRule(title: t("You", "Jij", "Toi"), text: t("Choose someone who drinks.", "Kies iemand die drinkt.", "Choisis quelqu'un qui boit.")),
        CircleRule(title: t("Me", "Ik", "Moi"), text: t("You drink.", "Je drinkt zelf.", "Tu bois.")),
        CircleRule(title: t("Floor", "Vloer", "Sol"), text: t("The last one to touch the floor drinks.", "Wie het laatst de vloer aanraakt, drinkt.", "Le dernier à toucher le sol boit.")),
        CircleRule(title: t("Thumb master", "Duimmeester", "Maître du pouce"), text: t("Put your thumb on the table whenever you like. The last one to do the same drinks. This goes on until the next 5.", "Leg je duim op tafel wanneer je wil. Wie je het laatst nadoet, drinkt. Dit blijft tot de volgende 5.", "Pose ton pouce sur la table quand tu veux. Le dernier à t'imiter boit. Valable jusqu'au prochain 5.")),
        CircleRule(title: t("Never have I ever", "Ik heb nog nooit", "Je n'ai jamais"), text: t("Say something you've never done. Whoever has done it drinks.", "Zeg iets dat je nog nooit gedaan hebt. Wie het wel al deed, drinkt.", "Dis une chose que tu n'as jamais faite. Ceux qui l'ont faite boivent.")),
        CircleRule(title: t("Heaven", "Hemel", "Ciel"), text: t("The last one to point at the sky drinks.", "Wie het laatst naar de hemel wijst, drinkt.", "Le dernier à montrer le ciel boit.")),
        CircleRule(title: t("Mate", "Maat", "Partenaire"), text: t("Choose a mate. From now on, you drink together.", "Kies een maat. Vanaf nu drinken jullie samen.", "Choisis un partenaire. À partir de maintenant, vous buvez ensemble.")),
        CircleRule(title: t("Rhyme", "Rijm", "Rime"), text: t("Say a word. In turn, everyone says a word that rhymes with it. Whoever can't, drinks.", "Zeg een woord. Om de beurt zegt iedereen iets dat erop rijmt. Wie niets meer weet, drinkt.", "Dis un mot. Chacun à son tour trouve une rime. Celui qui n'en trouve plus boit.")),
        CircleRule(title: t("Category", "Categorie", "Catégorie"), text: t("Choose a category. In turn, everyone names something from it. Whoever can't, drinks.", "Kies een categorie. Om de beurt noemt iedereen er iets uit. Wie niets meer weet, drinkt.", "Choisis une catégorie. Chacun à son tour cite un exemple. Celui qui n'en trouve plus boit.")),
        CircleRule(title: t("New rule", "Nieuwe regel", "Nouvelle règle"), text: t("Make up a rule for the rest of the game. Whoever breaks it drinks.", "Verzin een regel voor de rest van het spel. Wie hem breekt, drinkt.", "Invente une règle pour le reste de la partie. Celui qui l'enfreint boit.")),
        CircleRule(title: t("Question master", "Vraagmeester", "Maître des questions"), text: t("Whoever answers a question of yours drinks. This goes on until the next queen.", "Wie antwoordt op een vraag van jou, drinkt. Dit blijft tot de volgende vrouw.", "Celui qui répond à une de tes questions boit. Valable jusqu'à la prochaine dame.")),
        CircleRule(title: t("King's cup", "Koningsbeker", "Coupe du roi"), text: t("Pour some of your drink into the cup in the middle. Whoever takes the fourth king drinks it.", "Giet wat van je drankje in de beker in het midden. Wie de vierde koning trekt, drinkt hem leeg.", "Verse un peu de ta boisson dans la coupe au milieu. Celui qui tire le quatrième roi la boit.")),
    ] }
}
