import SwiftUI

/// One of KU Leuven's libraries in Leuven, as it is now. The counts are nil when KU Leuven doesn't give them.
struct Library: Identifiable {
    let id: String
    let name: String
    /// The page of this library on KURT, where students book a seat.
    let bookURL: String
    var people: Int?
    let seats: Int?
    /// Today's hours in minutes after midnight. Nil when it is closed today.
    let hours: Range<Int>?
    let hoursKnown: Bool

    private func minute(_ now: Date) -> Int {
        let parts = leuvenCalendar.dateComponents([.hour, .minute], from: now)
        return parts.hour! * 60 + parts.minute!
    }

    /// From 0 to 1, or nil when closed or unknown.
    func fill(_ now: Date) -> Double? {
        guard let people, let seats, seats > 0, let hours, hours.contains(minute(now)) else { return nil }
        return min(1, Double(people) / Double(seats))
    }

    func status(_ now: Date) -> String {
        guard hoursKnown else { return t("Hours unknown", "Uren niet bekend", "Horaires inconnus") }
        guard let hours, minute(now) < hours.upperBound else { return t("Closed", "Gesloten", "Fermé") }
        func clock(_ minutes: Int) -> String { String(format: "%02d:%02d", minutes / 60, minutes % 60) }
        if minute(now) < hours.lowerBound { return t("Opens at \(clock(hours.lowerBound))", "Opent om \(clock(hours.lowerBound))", "Ouvre à \(clock(hours.lowerBound))") }
        if hours.upperBound == 24 * 60 { return t("Open until midnight", "Open tot middernacht", "Ouvert jusqu'à minuit") }
        return t("Open until \(clock(hours.upperBound))", "Open tot \(clock(hours.upperBound))", "Ouvert jusqu'à \(clock(hours.upperBound))")
    }
}

/// The public counts behind "Blokken in Leuven" on bib.kuleuven.be, which need no login. Libraries.kt has the same parser.
enum Libraries {
    /// KU Leuven's short name, the number on KURT, and the names in each language.
    private static let known = [
        ("agora", 10, "AGORA Learning Centre", "Leercentrum AGORA", "Centre d'apprentissage AGORA"),
        ("cba", 1, "Arenberg Campus Library", "Campusbibliotheek Arenberg", "Bibliothèque du campus Arenberg"),
        ("mgas", 2, "Désiré Collen, Gasthuisberg", "Désiré Collen, Gasthuisberg", "Désiré Collen, Gasthuisberg"),
        ("ebib", 7, "Economics and Business", "Economie en Bedrijfswetenschappen", "Économie et gestion"),
        ("lbib", 3, "Erasmushuis", "Erasmushuis", "Erasmushuis"),
        ("rbib", 26, "Law", "Rechtsgeleerdheid", "Droit"),
        ("fbib", 9, "Philosophy", "Wijsbegeerte", "Philosophie"),
        ("pbib", 16, "Psychology and Education", "Psychologie en Pedagogiek", "Psychologie et pédagogie"),
        ("sbib", 12, "Social Sciences", "Sociale Wetenschappen", "Sciences sociales"),
        ("gbib", 11, "Maurits Sabbe", "Maurits Sabbe", "Maurits Sabbe"),
    ]

    static func load(_ today: Date) async throws -> [Library] {
        let feed = "https://bib.kuleuven.be/apps/ub/blokkeninleuven/api/libraries/"
        do {
            let json = try await Web.text(URL(string: feed)!)
            Kept.pages.keep(feed, Data(json.utf8))
            return try parse(json, today)
        } catch {
            guard let data = Kept.pages.data(feed) else { throw error }
            // The opening hours are still right, but not how many people were there.
            return try parse(String(decoding: data, as: UTF8.self), today).map { library in
                var library = library
                library.people = nil
                return library
            }
        }
    }

    static func parse(_ json: String, _ today: Date) throws -> [Library] {
        guard let list = try JSONSerialization.jsonObject(with: Data(json.utf8)) as? [Any] else { throw Web.Failure() }
        let all = list.compactMap { $0 as? [String: Any] }
        let parts = leuvenCalendar.dateComponents([.year, .month, .day], from: today)
        let code = String(format: "%04d%02d%02d", parts.year!, parts.month!, parts.day!)
        return known.compactMap { id, number, english, dutch, french in
            guard let raw = all.first(where: { $0["afk"] as? String == id }) else { return nil }
            // The week is an object with a key for each day, or an empty list when there are no hours.
            let week = (raw["hours"] as? [String: Any]).map { Array($0.values) } ?? raw["hours"] as? [Any] ?? []
            let day = week.compactMap { $0 as? [String: Any] }.first { text($0["date"]) == code }
            var hours: Range<Int>?
            if let from = minutes(day?["begin"]), let to = minutes(day?["einde"]), to > from { hours = from..<to }
            return Library(
                id: id, name: t(english, dutch, french), bookURL: "https://kurt3.ghum.kuleuven.be/locations/\(number)",
                people: count(raw["occupancy"]), seats: count(raw["zitjes"]), hours: hours, hoursKnown: day != nil)
        }
    }

    /// Numbers can come as text.
    private static func text(_ value: Any?) -> String? {
        guard let value, !(value is NSNull) else { return nil }
        return "\(value)".trimmingCharacters(in: .whitespaces)
    }

    private static func count(_ value: Any?) -> Int? { text(value).flatMap(Double.init).flatMap { $0 >= 0 ? Int($0) : nil } }

    /// "8.30" and "24.00" to minutes.
    private static func minutes(_ value: Any?) -> Int? {
        let parts = (text(value) ?? "").split(whereSeparator: { ".:".contains($0) })
        guard parts.count == 2, parts[1].count == 2, let hour = Int(parts[0]), let minute = Int(parts[1]),
              (0...24 * 60).contains(hour * 60 + minute) else { return nil }
        return hour * 60 + minute
    }
}

/// Rooms on Campus Groep T, on KU Leuven's own campus guide.
enum Rooms {
    static let building = "https://www.kuleuven.be/kulag/nl/gebouw/861-02"

    /// The guide's page for the room in `text`, such as "GT 03.13.05". Nil when it names no room at Groep T.
    static func page(_ text: String) -> String? {
        guard let range = text.range(of: #"(?<![\d.])\d{2}\.\d{1,2}\.\d{2}(?![\d.])"#, options: .regularExpression) else { return nil }
        return "https://www.kuleuven.be/kulag/nl/lokaal/861-02-\(text[range].replacingOccurrences(of: ".", with: ""))/onderwijs"
    }
}

struct LibrariesView: View {
    @Environment(AppModel.self) private var model

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 10) {
                Text(t("Tap a star to show that library on Home.", "Tik op een ster om die bibliotheek op Home te tonen.", "Touche une étoile pour afficher cette bibliothèque sur Home."))
                Loaded(load: { try await Libraries.load(model.today) }) { libraries in
                    ForEach(libraries) { library in
                        let favourite = model.settings.favouriteLibrary == library.id
                        LibraryCard(library: library).overlay(alignment: .topTrailing) {
                            Button(favourite ? t("Remove \(library.name) from Home", "\(library.name) van Home halen", "Retirer \(library.name) de Home")
                                   : t("Show \(library.name) on Home", "\(library.name) op Home tonen", "Afficher \(library.name) sur Home"),
                                   systemImage: favourite ? "star.fill" : "star") {
                                model.settings.favouriteLibrary = favourite ? nil : library.id
                            }
                            .labelStyle(.iconOnly).padding(16)
                        }
                    }
                }
                Text(t("Counted at the door by KU Leuven Libraries.", "Geteld aan de deur door KU Leuven Bibliotheken.", "Compté à l'entrée par les bibliothèques de KU Leuven."))
                    .font(.footnote).foregroundStyle(.secondary)
            }
            .frame(maxWidth: .infinity, alignment: .leading).padding(20)
        }
        .background(Color.page)
        .navigationTitle(t("Libraries", "Bibliotheken", "Bibliothèques")).navigationBarTitleDisplayMode(.inline)
    }
}

struct LibraryCard: View {
    @Environment(AppModel.self) private var model
    let library: Library
    @State private var page: WebPage?

    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            Text(library.name).font(.headline).padding(.trailing, 32)
            Text(library.status(model.now)).font(.caption).foregroundStyle(.secondary)
            if let fill = library.fill(model.now), let people = library.people, let seats = library.seats {
                ProgressView(value: fill).tint(fill > 0.85 ? .logoRed : .accentColor)
                Text(t("\(people) of \(seats) seats taken", "\(people) van \(seats) plaatsen bezet", "\(people) places occupées sur \(seats)"))
            }
            Button(t("Book a seat", "Plaats reserveren", "Réserver une place")) { page = WebPage(library.bookURL) }.buttonStyle(.bordered)
        }
        .cardStyle()
        .opens($page)
    }
}

/// Asks for a room number and opens KU Leuven's page with where it is.
struct RoomView: View {
    @State private var text = ""
    @State private var page: WebPage?

    private func find() { if let link = Rooms.page(text) { page = WebPage(link) } }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 12) {
                TextField(t("Room number, like 03.13.05", "Lokaalnummer, zoals 03.13.05", "Numéro du local, comme 03.13.05"), text: $text)
                    .textFieldStyle(.roundedBorder).keyboardType(.numbersAndPunctuation).autocorrectionDisabled().onSubmit(find)
                Button(action: find) { Text(t("Find", "Zoeken", "Chercher")).frame(maxWidth: .infinity).foregroundStyle(Color(.systemBackground)) }
                    .buttonStyle(.borderedProminent).controlSize(.large).disabled(Rooms.page(text) == nil)
                Text(t("Opens KU Leuven's campus guide. It doesn't have every room. The building page has the floor plans.",
                       "Opent de campusgids van KU Leuven. Niet elk lokaal staat erin. Op de pagina van het gebouw vind je de plattegronden.",
                       "Ouvre le guide du campus de KU Leuven. Tous les locaux n'y sont pas. La page du bâtiment contient les plans des étages."))
                Button(t("Open the building page", "Pagina van het gebouw openen", "Ouvrir la page du bâtiment")) { page = WebPage(Rooms.building) }
            }
            .frame(maxWidth: .infinity, alignment: .leading).padding(20)
        }
        .background(Color.page)
        .navigationTitle(t("Find a room at Groep T", "Zoek een lokaal in Groep T", "Trouver un local à Groep T")).navigationBarTitleDisplayMode(.inline)
        .opens($page)
    }
}
