import SwiftUI

/// One of KU Leuven's three exam periods: January, June, or August and September. An exam outside them,
/// such as a partial exam in November, belongs to the next period. Exams.kt has the same periods.
struct ExamPeriod: Hashable {
    enum Part { case winter, summer, resit }
    let part: Part
    let year: Int

    init(_ day: Date) {
        let date = leuvenCalendar.dateComponents([.year, .month], from: day), month = date.month!
        part = month >= 10 || month <= 2 ? .winter : month <= 7 ? .summer : .resit
        year = month >= 10 ? date.year! + 1 : date.year!
    }

    var label: String {
        switch part {
        case .winter: return t("Exam period of January \(year)", "Examenperiode januari \(year)", "Session de janvier \(year)")
        case .summer: return t("Exam period of June \(year)", "Examenperiode juni \(year)", "Session de juin \(year)")
        case .resit: return t("Exam period of August and September \(year)", "Examenperiode augustus en september \(year)", "Session d'août et septembre \(year)")
        }
    }
}

/// An exam from KU Loket, or one that the student added. Exam.kt reads the same.
struct Exam: Codable, Equatable, Identifiable {
    var title: String
    var start: Date
    /// Nil when KU Loket gives no end.
    var end: Date?
    var location: String?
    /// Such as "Written".
    var note: String?
    /// True while the hour isn't known.
    var allDay = false
    /// The own agenda item behind this exam, if the student added it.
    var personalId: UUID?

    var id: String { "exam|\(title)|\(start.timeIntervalSince1970)|\(personalId?.uuidString ?? "")" }
    var day: Date { leuvenCalendar.startOfDay(for: start) }
    var over: Date { allDay ? leuvenCalendar.date(byAdding: .day, value: 1, to: day)! : end ?? start.addingTimeInterval(3 * 3600) }

    var places: [Place] { Place.all(location) }
    /// False when KU Loket's room lacks its number, so that nobody can find it.
    var placed: Bool { personalId != nil || location == nil || places.allSatisfy { $0.number != nil } }

    func countdown(_ today: Date) -> String {
        switch day.daysAfter(today) {
        case 0: return t("today", "vandaag", "aujourd'hui")
        case 1: return t("tomorrow", "morgen", "demain")
        case let days: return t("in \(days) days", "over \(days) dagen", "dans \(days) jours")
        }
    }

    var whenText: String { allDay ? day.long : "\(day.long), \(start.clock)" + (end.map { " – \($0.clock)" } ?? "") }

    /// The exams in KU Loket's `answer`, which is empty until the exam schedule is published.
    /// Nil when `answer` is something else, such as a login page.
    static func parse(_ answer: String) -> [Exam]? {
        guard let json = try? JSONSerialization.jsonObject(with: Data(answer.utf8)) as? [String: Any],
              let results = (json["d"] as? [String: Any])?["results"] as? [[String: Any]] else { return nil }
        var exams: [Exam] = []
        for exam in results.compactMap(read) where !exams.contains(exam) { exams.append(exam) }
        return exams.sorted { $0.start < $1.start }
    }

    private static func text(_ fields: [String: Any], _ key: String) -> String? {
        guard let text = (fields[key] as? String)?.trimmingCharacters(in: .whitespaces), !text.isEmpty else { return nil }
        return text
    }

    private static func read(_ fields: [String: Any]) -> Exam? {
        guard let title = text(fields, "moduleTitle") ?? text(fields, "moduleCode"), let day = text(fields, "examDate").flatMap(day) else { return nil }
        func at(_ key: String) -> Date? { text(fields, key).flatMap(minutes).flatMap { leuvenCalendar.date(bySettingHour: $0 / 60, minute: $0 % 60, second: 0, of: day) } }
        let from = at("examBegtime"), to = at("examEndtime")
        let rooms = ((fields["toLocation"] as? [String: Any])?["results"] as? [[String: Any]] ?? [])
            .compactMap(Place.read)
        return Exam(title: title, start: from ?? day, end: from.flatMap { from in to.flatMap { $0 > from ? $0 : nil } },
                    location: Place.join(rooms.isEmpty ? [text(fields, "groupInfo")].compactMap { $0 } : rooms), note: text(fields, "evaluationText"), allDay: from == nil)
    }

    /// SAP writes a day as /Date(milliseconds)/ in UTC, or as 20270112.
    private static func day(_ text: String) -> Date? {
        if let match = text.firstMatch(of: /\/Date\((-?\d+)/), let milliseconds = Double(match.1) {
            var utc = Calendar(identifier: .gregorian)
            utc.timeZone = TimeZone(identifier: "UTC")!
            let parts = utc.dateComponents([.year, .month, .day], from: Date(timeIntervalSince1970: milliseconds / 1000))
            return leuvenDate(parts.year!, parts.month!, parts.day!)
        }
        guard let match = text.firstMatch(of: /^(\d{4})-?(\d\d)-?(\d\d)/) else { return nil }
        return leuvenDate(Int(match.1)!, Int(match.2)!, Int(match.3)!)
    }

    /// Such as PT09H00M00S. Midnight means that the hour isn't known.
    private static func minutes(_ text: String) -> Int? {
        guard let match = text.firstMatch(of: /^PT(?:(\d+)H)?(?:(\d+)M)?/) else { return nil }
        let minutes = (match.1.flatMap { Int($0) } ?? 0) * 60 + (match.2.flatMap { Int($0) } ?? 0)
        return minutes > 0 && minutes < 24 * 60 ? minutes : nil
    }
}

extension Color {
    static let exam = Color(hex: 0x9F1239)
}

struct ExamsView: View {
    @Environment(AppModel.self) private var model
    @Binding var page: WebPage?
    @Environment(\.openURL) private var openURL
    @State private var editing: PersonalItem?

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 10) {
                if model.exams.isEmpty {
                    Text(t("No exams yet. KU Loket only gives them once your exam schedule is published. Until then you can add them yourself.",
                           "Nog geen examens. KU Loket geeft ze pas door als je examenrooster gepubliceerd is. Tot dan kun je ze zelf toevoegen.",
                           "Pas encore d'examens. KU Loket ne les donne qu'une fois ton horaire publié. D'ici là, tu peux les ajouter toi-même.")).foregroundStyle(.secondary)
                }
                ForEach(periods, id: \.self) { period in
                    SectionTitle(period.label)
                    ForEach(model.exams.filter { ExamPeriod($0.day) == period }) { exam in
                        if let own = model.personal.first(where: { $0.id == exam.personalId }) {
                            Button { editing = own } label: { row(exam) }.buttonStyle(.plain)
                        } else {
                            row(exam)
                        }
                    }
                }
                if missing {
                    Text(model.examImport ? t("Looking up the full places in KU Loket…", "De volledige plaatsen worden opgezocht in KU Loket…", "Recherche des lieux complets dans KU Loket…")
                        : t("Some places are incomplete. Get them again from KU Loket, where you may have to log in.",
                            "Sommige plaatsen zijn onvolledig. Haal ze opnieuw op uit KU Loket, waar je misschien moet inloggen.",
                            "Certains lieux sont incomplets. Récupère-les à nouveau depuis KU Loket, où tu devras peut-être te connecter.")).foregroundStyle(.secondary)
                }
                Button { page = WebPage(KuLoket.exams) } label: {
                    Text(t("Get them from KU Loket", "Ophalen uit KU Loket", "Récupérer depuis KU Loket")).foregroundStyle(Color(.systemBackground)).frame(maxWidth: .infinity)
                }
                .buttonStyle(.borderedProminent).controlSize(.large)
                Button {
                    let start = leuvenCalendar.date(bySettingHour: 9, minute: 0, second: 0, of: model.today)!
                    editing = PersonalItem(title: "", start: start, end: start.addingTimeInterval(3 * 3600), exam: true)
                } label: { Text(t("Add an exam", "Examen toevoegen", "Ajouter un examen")).frame(maxWidth: .infinity) }
                    .buttonStyle(.bordered).controlSize(.large)
            }
            .frame(maxWidth: .infinity, alignment: .leading).padding(20)
        }
        .background(Color.page)
        .navigationTitle(t("Exams", "Examens", "Examens")).navigationBarTitleDisplayMode(.inline)
        .sheet(item: $editing) { PersonalItemEditor(item: $0) }
        .onAppear { if missing { model.importExams(now: true) } }
    }

    private var missing: Bool { model.exams.contains { !$0.placed } }

    /// The periods that have exams, soonest first.
    private var periods: [ExamPeriod] {
        var seen = Set<ExamPeriod>()
        return model.exams.map { ExamPeriod($0.day) }.filter { seen.insert($0).inserted }
    }

    private func row(_ exam: Exam) -> some View {
        VStack(alignment: .leading, spacing: 4) {
            HStack(alignment: .firstTextBaseline, spacing: 12) {
                Text(exam.title).font(.headline)
                Spacer(minLength: 0)
                Text(exam.countdown(model.today)).font(.headline)
            }
            Text(exam.whenText)
            ForEach(exam.places, id: \.self) { row($0) }
            if let note = exam.note { Text(note).font(.footnote).foregroundStyle(.secondary) }
        }
        .padding(16).frame(maxWidth: .infinity, alignment: .leading)
        .background(Color.exam.opacity(0.13)).background(Color.card).clipShape(RoundedRectangle(cornerRadius: 18))
    }

    /// A room with its building's address, and the ways to find it.
    @ViewBuilder private func row(_ place: Place) -> some View {
        Label {
            VStack(alignment: .leading) {
                Text(place.text).bold()
                if let building = place.building { Text("\(building.name), \(building.address)") }
            }
        } icon: { Image(systemName: "mappin.and.ellipse") }.font(.subheadline)
        if let building = place.building {
            HStack {
                Button(t("Map", "Kaart", "Carte")) { openURL(URL(string: mapLink("\(building.name), \(building.address)"))!) }
                if let link = place.page { Button(t("Room in the campus guide", "Lokaal in de campusgids", "Salle dans le guide")) { page = WebPage(link) } }
            }
            .buttonStyle(.bordered).font(.subheadline)
        }
    }
}

/// The next exam in large, for Home.
struct NextExam: View {
    @Environment(AppModel.self) private var model
    let open: () -> Void

    var body: some View {
        if let next = model.exams.first {
            // Only this exam period, because the next one is months away.
            let period = ExamPeriod(next.day), more = model.exams.filter { ExamPeriod($0.day) == period }.count - 1
            let countdown = next.countdown(model.today)
            Button(action: open) {
                VStack(alignment: .leading, spacing: 2) {
                    Text(t("Next exam", "Volgend examen", "Prochain examen"))
                    Text(countdown.prefix(1).uppercased() + countdown.dropFirst()).font(.title.bold())
                    Text(next.title).font(.headline)
                    Text(next.whenText)
                    if let place = next.location { Text(place) }
                    if more > 0 { Text(more == 1 ? t("And 1 more in this exam period", "Daarna nog 1 in deze examenperiode", "Et encore 1 dans cette session") : t("And \(more) more in this exam period", "Daarna nog \(more) in deze examenperiode", "Et encore \(more) dans cette session")) }
                }
                .multilineTextAlignment(.leading).foregroundStyle(.white).padding(16).frame(maxWidth: .infinity, alignment: .leading)
                .background(Color.exam, in: RoundedRectangle(cornerRadius: 18))
            }
            .buttonStyle(.plain)
        }
    }
}
