import Foundation

/// A question and a letter: whoever first calls out a word that fits both, gets the card. Pimpampet.kt has the same questions.
struct Pimpampet {
    /// Whoever has this many cards first, wins.
    static let goal = 10

    let names: [String]
    var cards: [Int]
    var question: String
    var used: Set<String>
    /// Nil until the disc has stopped.
    var letter: Character?
    var lastLetter: Character?
    /// How it was before the last card, for a wrong tap.
    private(set) var before: [Pimpampet] = []

    init(_ names: [String]) {
        self.names = names
        cards = names.map { _ in 0 }
        question = Self.question([])
        used = [question]
    }

    var winner: Int? { cards.firstIndex { $0 >= Self.goal } }

    /// `player` gets the card, or nobody when it's nil.
    mutating func give(_ player: Int?) {
        var old = self
        old.before = []
        before = [old]
        if let player { cards[player] += 1 }
        question = Self.question(used)
        used = used.contains(question) ? [question] : used.union([question])
        lastLetter = letter
        letter = nil
    }

    mutating func undo() { if let old = before.first { self = old } }

    /// The same players, with questions they didn't have yet.
    mutating func again() {
        give(nil)
        cards = names.map { _ in 0 }
        before = []
    }

    /// Without the letters that hardly any word starts with.
    static var letters: [Character] { Array(t("ABCDEFGHIJKLMNOPRSTUVW", "ABCDEFGHIJKLMNOPRSTUVWZ", "ABCDEFGHIJLMNOPRSTUV")) }

    static func question(_ used: Set<String>) -> String {
        let fresh = questions.filter { !used.contains($0) }
        return (fresh.isEmpty ? questions : fresh).randomElement()!
    }

    /// Never the same letter twice in a row.
    static func letter(after last: Character?) -> Character { letters.filter { $0 != last }.randomElement()! }

    static var questions: [String] { [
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
        t("A fruit or a vegetable", "Een vrucht of een groente", "Un fruit ou un légume"), t("Something sweet", "Iets zoets", "Quelque chose de sucré"),
        t("Something with cheese", "Iets met kaas", "Quelque chose avec du fromage"),
        t("Something at the chip shop", "Iets in de frituur", "Quelque chose à la friterie"),
        t("Something you can cook on one hob", "Iets dat je op één kookplaat kunt maken", "Un plat à faire sur une seule plaque"),
        t("Something you eat after a night out", "Iets dat je eet na een avondje uit", "Quelque chose qu'on mange après une soirée"),
        t("Something you'd never eat", "Iets dat je nooit zou eten", "Quelque chose que tu ne mangerais jamais"),
        t("Something on a sandwich", "Iets op een broodje", "Quelque chose dans un sandwich"),
        t("A herb, a spice or a sauce", "Een kruid, een specerij of een saus", "Une herbe, une épice ou une sauce"),
        t("Something at a barbecue", "Iets op een barbecue", "Quelque chose à un barbecue"),
        t("Something you find at Alma", "Iets in de Alma", "Quelque chose à l'Alma"),
        t("Something you find at Recup", "Iets in Recup", "Quelque chose au Recup"),
        t("Something you find at Groep T", "Iets op Groep T", "Quelque chose à Groep T"),
        t("Something you find in an auditorium", "Iets in een aula", "Quelque chose dans un auditoire"),
        t("Something you find in a library", "Iets in een bibliotheek", "Quelque chose dans une bibliothèque"),
        t("Something in a pencil case", "Iets in een pennenzak", "Un objet dans une trousse"),
        t("Something you do during a boring class", "Iets dat je doet in een saaie les", "Quelque chose qu'on fait pendant un cours ennuyeux"),
        t("Something you do instead of studying", "Iets dat je doet in plaats van te studeren", "Quelque chose qu'on fait au lieu d'étudier"),
        t("Something you need during the exams", "Iets dat je nodig hebt tijdens de examens", "Quelque chose d'utile pendant les examens"),
        t("Something you think during an exam", "Iets dat je denkt tijdens een examen", "Quelque chose qu'on pense pendant un examen"),
        t("A word to describe a professor", "Een woord om een prof te beschrijven", "Un mot pour décrire un prof"),
        t("A word to describe your kot", "Een woord om je kot te beschrijven", "Un mot pour décrire ton kot"),
        t("A new name for a student association", "Een nieuwe naam voor een studentenkring", "Un nouveau nom pour un cercle étudiant"),
        t("A course that should exist", "Een vak dat zou moeten bestaan", "Un cours qui devrait exister"),
        t("Something an engineer uses", "Iets dat een ingenieur gebruikt", "Quelque chose qu'un ingénieur utilise"),
        t("Something an engineer designs", "Iets dat een ingenieur ontwerpt", "Quelque chose qu'un ingénieur conçoit"),
        t("Something in a computer", "Iets in een computer", "Quelque chose dans un ordinateur"),
        t("Something with wheels", "Iets met wielen", "Quelque chose avec des roues"), t("Something that flies", "Iets dat vliegt", "Quelque chose qui vole"),
        t("Something that floats", "Iets dat drijft", "Quelque chose qui flotte"), t("An invention", "Een uitvinding", "Une invention"),
        t("An invention we still need", "Een uitvinding die we nog nodig hebben", "Une invention qui manque encore"),
        t("A material", "Een materiaal", "Un matériau"),
        t("A scientist or an inventor", "Een wetenschapper of een uitvinder", "Un scientifique ou un inventeur"),
        t("Something you can measure", "Iets dat je kunt meten", "Quelque chose qu'on peut mesurer"),
        t("Something dangerous", "Iets gevaarlijks", "Quelque chose de dangereux"),
        t("Something in a car", "Iets in een auto", "Quelque chose dans une voiture"),
        t("Something on a bike", "Iets aan een fiets", "Quelque chose sur un vélo"),
        t("Something you lend and never get back", "Iets dat je uitleent en nooit terugkrijgt", "Quelque chose qu'on prête et qu'on ne revoit jamais"),
        t("Something your housemate steals", "Iets dat je kotgenoot pikt", "Quelque chose que ton cokoteur te pique"),
        t("Something you hide when your parents visit", "Iets dat je verstopt als je ouders langskomen", "Quelque chose qu'on cache quand les parents arrivent"),
        t("Something that's always empty or gone", "Iets dat altijd leeg of weg is", "Quelque chose qui est toujours vide ou disparu"),
        t("Something you never clean", "Iets dat je nooit poetst", "Quelque chose qu'on ne nettoie jamais"),
        t("Something under your bed", "Iets onder je bed", "Quelque chose sous ton lit"),
        t("Something at the back of a wardrobe", "Iets achteraan in een kleerkast", "Quelque chose au fond d'une armoire"),
        t("A piece of furniture or something for the house", "Een meubel of iets voor in huis", "Un meuble ou un objet de maison"),
        t("Something you plug in to charge", "Iets dat je oplaadt", "Quelque chose qu'on recharge"),
        t("Something you find in a bin", "Iets in een vuilnisbak", "Quelque chose dans une poubelle"),
        t("Something in a handbag", "Iets in een handtas", "Quelque chose dans un sac à main"),
        t("Something in a first aid kit", "Iets in een EHBO-doos", "Quelque chose dans une trousse de secours"),
        t("Something you get at a market", "Iets op een markt", "Quelque chose au marché"),
        t("Something in a clothes shop", "Iets in een kledingwinkel", "Quelque chose dans un magasin de vêtements"),
        t("Something you buy and never use", "Iets dat je koopt en nooit gebruikt", "Quelque chose qu'on achète et qu'on n'utilise jamais"),
        t("Something you'd buy if you won the lottery", "Iets dat je koopt als je de lotto wint", "Quelque chose à acheter si tu gagnes au loto"),
        t("Something you'd take to a desert island", "Iets dat je meeneemt naar een onbewoond eiland", "Quelque chose à emporter sur une île déserte"),
        t("Something you pack for a city trip", "Iets dat je meeneemt op citytrip", "Quelque chose qu'on emporte pour un city trip"),
        t("Something you always forget to pack", "Iets dat je altijd vergeet in te pakken", "Quelque chose qu'on oublie toujours dans sa valise"),
        t("Something on a campsite", "Iets op een camping", "Quelque chose dans un camping"),
        t("Something in an aeroplane or an airport", "Iets in een vliegtuig of op een luchthaven", "Quelque chose dans un avion ou un aéroport"),
        t("Something in a hotel", "Iets in een hotel", "Quelque chose dans un hôtel"),
        t("Something in the mountains", "Iets in de bergen", "Quelque chose à la montagne"),
        t("Something in the forest", "Iets in het bos", "Quelque chose dans la forêt"),
        t("Something on a farm", "Iets op een boerderij", "Quelque chose dans une ferme"),
        t("Something at the zoo", "Iets in de dierentuin", "Quelque chose au zoo"),
        t("Something in a museum", "Iets in een museum", "Quelque chose dans un musée"),
        t("Something in a castle", "Iets in een kasteel", "Quelque chose dans un château"),
        t("Something in a swimming pool", "Iets in een zwembad", "Quelque chose à la piscine"),
        t("Something in the gym", "Iets in de fitness", "Quelque chose à la salle de sport"),
        t("Something at a football match", "Iets op een voetbalmatch", "Quelque chose à un match de foot"),
        t("Something at a wedding", "Iets op een trouwfeest", "Quelque chose à un mariage"),
        t("Something at a birthday party", "Iets op een verjaardagsfeest", "Quelque chose à un anniversaire"),
        t("Something at a funfair", "Iets op de kermis", "Quelque chose à la foire"),
        t("Something at the 24-hour run", "Iets op de 24 urenloop", "Quelque chose aux 24 heures"),
        t("Something on a dance floor", "Iets op een dansvloer", "Quelque chose sur une piste de danse"),
        t("Something you regret the next morning", "Iets waar je de volgende ochtend spijt van hebt", "Quelque chose qu'on regrette le lendemain matin"),
        t("Something that helps when you're hung over", "Iets dat helpt tegen een kater", "Quelque chose qui aide contre la gueule de bois"),
        t("A name for a cocktail", "Een naam voor een cocktail", "Un nom de cocktail"),
        t("A name for a band", "Een naam voor een groepje", "Un nom de groupe de musique"),
        t("A name for a pet", "Een naam voor een huisdier", "Un nom d'animal de compagnie"),
        t("A name for a café", "Een naam voor een café", "Un nom de café"),
        t("A nickname for someone here", "Een bijnaam voor iemand hier", "Un surnom pour quelqu'un ici"),
        t("A surname", "Een achternaam", "Un nom de famille"),
        t("A name your grandparents' friends have", "Een naam die vrienden van je grootouders hebben", "Un prénom de l'époque de tes grands-parents"),
        t("An island, a river or a mountain", "Een eiland, een rivier of een berg", "Une île, un fleuve ou une montagne"),
        t("A capital city", "Een hoofdstad", "Une capitale"),
        t("A Belgian city or village", "Een Belgische stad of gemeente", "Une ville ou un village belge"),
        t("Something typically Belgian", "Iets typisch Belgisch", "Quelque chose de typiquement belge"),
        t("Something typically Dutch or French", "Iets typisch Nederlands of Frans", "Quelque chose de typiquement néerlandais ou français"),
        t("A language or a nationality", "Een taal of een nationaliteit", "Une langue ou une nationalité"),
        t("Someone who sings in Dutch or French", "Iemand die in het Nederlands of Frans zingt", "Quelqu'un qui chante en néerlandais ou en français"),
        t("An actor or an actress", "Een acteur of een actrice", "Un acteur ou une actrice"),
        t("Someone who's good at sport", "Iemand die goed is in sport", "Un sportif ou une sportive"),
        t("Someone from history", "Iemand uit de geschiedenis", "Un personnage historique"),
        t("A superhero or a villain", "Een superheld of een slechterik", "Un super-héros ou un méchant"),
        t("Something from a fairy tale", "Iets uit een sprookje", "Quelque chose dans un conte de fées"),
        t("Something from a horror film", "Iets uit een horrorfilm", "Quelque chose dans un film d'horreur"),
        t("A musical instrument or a kind of music", "Een muziekinstrument of een muziekgenre", "Un instrument ou un style de musique"),
        t("A video game or a board game", "Een videogame of een gezelschapsspel", "Un jeu vidéo ou un jeu de société"),
        t("A book or a writer", "Een boek of een schrijver", "Un livre ou un écrivain"),
        t("A television programme", "Een televisieprogramma", "Une émission de télé"),
        t("Something from your childhood", "Iets uit je kindertijd", "Quelque chose de ton enfance"),
        t("Something children play with", "Iets waar kinderen mee spelen", "Quelque chose avec quoi les enfants jouent"),
        t("Something a baby does", "Iets dat een baby doet", "Quelque chose qu'un bébé fait"),
        t("Something grandparents say or do", "Iets dat grootouders zeggen of doen", "Quelque chose que font ou disent les grands-parents"),
        t("A bad gift for your mother", "Een slecht cadeau voor je moeder", "Un mauvais cadeau pour ta mère"),
        t("A good first date", "Een goede eerste date", "Une bonne idée de premier rendez-vous"),
        t("Something you don't say on a first date", "Iets dat je niet zegt op een eerste date", "Quelque chose à ne pas dire à un premier rendez-vous"),
        t("Something that makes someone attractive", "Iets dat iemand aantrekkelijk maakt", "Quelque chose qui rend quelqu'un attirant"),
        t("A reason to break up", "Een reden om het uit te maken", "Une raison de rompre"),
        t("Something romantic", "Iets romantisch", "Quelque chose de romantique"), t("Something embarrassing", "Iets gênants", "Quelque chose de gênant"),
        t("Something annoying", "Iets irritants", "Quelque chose d'énervant"),
        t("Something that makes you happy", "Iets dat je blij maakt", "Quelque chose qui rend heureux"),
        t("Something that makes you cry", "Iets dat je doet huilen", "Quelque chose qui fait pleurer"), t("A feeling", "Een gevoel", "Une émotion"),
        t("A bad habit", "Een slechte gewoonte", "Une mauvaise habitude"), t("A New Year's resolution", "Een goed voornemen", "Une bonne résolution"),
        t("An excuse not to go out", "Een excuus om niet mee uit te gaan", "Une excuse pour ne pas sortir"),
        t("Something you shout", "Iets dat je roept", "Quelque chose qu'on crie"),
        t("Something you do in the shower", "Iets dat je doet onder de douche", "Quelque chose qu'on fait sous la douche"),
        t("Something you do on the train", "Iets dat je doet op de trein", "Quelque chose qu'on fait dans le train"),
        t("Something you do with your hands", "Iets dat je met je handen doet", "Quelque chose qu'on fait avec les mains"),
        t("Something yellow", "Iets geels", "Quelque chose de jaune"), t("Something blue", "Iets blauws", "Quelque chose de bleu"),
        t("Something black", "Iets zwarts", "Quelque chose de noir"), t("Something cold", "Iets kouds", "Quelque chose de froid"),
        t("Something hot", "Iets warms", "Quelque chose de chaud"), t("Something heavy", "Iets zwaars", "Quelque chose de lourd"),
        t("Something long", "Iets langs", "Quelque chose de long"),
        t("Something sticky or dirty", "Iets plakkerigs of vuils", "Quelque chose de collant ou de sale"),
        t("Something sharp", "Iets scherps", "Quelque chose de pointu ou de coupant"),
        t("Something older than a hundred years", "Iets dat ouder is dan honderd jaar", "Quelque chose qui a plus de cent ans"),
        t("Something you can open and close", "Iets dat open en dicht kan", "Quelque chose qui s'ouvre et se ferme"),
        t("Something with a lot of legs or arms", "Iets met veel poten of armen", "Quelque chose avec beaucoup de pattes ou de bras"),
        t("An insect or another small animal", "Een insect of een ander klein dier", "Un insecte ou un autre petit animal"),
        t("A bird or a fish", "Een vogel of een vis", "Un oiseau ou un poisson"),
        t("A plant, a flower or a tree", "Een plant, een bloem of een boom", "Une plante, une fleur ou un arbre"),
        t("A word of more than ten letters", "Een woord van meer dan tien letters", "Un mot de plus de dix lettres"),
        t("A word with a double letter", "Een woord met een dubbele letter", "Un mot avec une lettre double"),
        t("An adjective", "Een bijvoeglijk naamwoord", "Un adjectif"),
        t("A dialect word or slang", "Een dialectwoord of een straatwoord", "Un mot de dialecte ou d'argot"),
        t("A word you can't say with a straight face", "Een woord dat je niet kunt zeggen zonder te lachen", "Un mot impossible à dire sans rire"),
    ] }
}
