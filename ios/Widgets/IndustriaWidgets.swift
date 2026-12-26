import AppIntents
import SwiftUI
import WidgetKit

@main
struct IndustriaWidgets: WidgetBundle {
    var body: some Widget {
        AlmaWidget()
        ActivityWidget()
        RecupWidget()
        MagazineWidget()
    }
}

struct InfoEntry: TimelineEntry {
    let date: Date
    let info: WidgetInfo
}

/// Loads again every three hours, or after half an hour when that failed.
private func loadTimeline(_ link: WidgetLink, _ load: () async throws -> WidgetInfo) async -> Timeline<InfoEntry> {
    Lang.use(nil)
    let now = Date()
    do {
        let info = try await load()
        let midnight = leuvenCalendar.date(byAdding: .day, value: 1, to: leuvenCalendar.startOfDay(for: now))!
        return Timeline(entries: [InfoEntry(date: now, info: info)], policy: .after(min(midnight, now.addingTimeInterval(3 * 3600))))
    } catch {
        let text = t("Couldn't load this. It tries again later.", "Kon dit niet laden. Er volgt later een nieuwe poging.", "Impossible de charger. Nouvel essai plus tard.")
        return Timeline(entries: [InfoEntry(date: now, info: WidgetInfo(title: "Industria", text: text, link: link))], policy: .after(now.addingTimeInterval(1800)))
    }
}

private struct InfoProvider: TimelineProvider {
    let link: WidgetLink
    let load: () async throws -> WidgetInfo

    func placeholder(in context: Context) -> InfoEntry { InfoEntry(date: Date(), info: WidgetInfo(title: "Industria", link: link)) }

    func getSnapshot(in context: Context, completion: @escaping (InfoEntry) -> Void) {
        Task { completion(await loadTimeline(link, load).entries[0]) }
    }

    func getTimeline(in context: Context, completion: @escaping (Timeline<InfoEntry>) -> Void) {
        Task { completion(await loadTimeline(link, load)) }
    }
}

private struct InfoView: View {
    @Environment(\.widgetFamily) private var family
    let info: WidgetInfo

    var body: some View {
        WidgetContent(info: info, room: family == .systemLarge ? 8 : 3)
            .containerBackground(for: .widget) { WidgetBackground(info: info) }
            .widgetURL(info.link.url)
    }
}

private func name(_ english: String, _ dutch: String, _ french: String) -> String {
    Lang.use(nil)
    return t(english, dutch, french)
}

enum Restaurant: String, AppEnum {
    case groepT = "groep-t", alma1 = "alma-1", alma2 = "alma-2", alma3 = "alma-3", gasthuisberg = "alma-gasthuisberg"
    case quadrivium = "alma-quadrivium", moete = "de-moete", kwartier = "t-academisch-kwartier", esat = "esat2", kulak = "kulak-restaurant"

    static let typeDisplayRepresentation: TypeDisplayRepresentation = "Restaurant"
    static let caseDisplayRepresentations: [Restaurant: DisplayRepresentation] = [
        .groepT: "Groep T", .alma1: "Alma 1", .alma2: "Alma 2", .alma3: "Alma 3", .gasthuisberg: "Gasthuisberg",
        .quadrivium: "Quadrivium", .moete: "De Moete", .kwartier: "'t Academisch Kwartier", .esat: "ESAT", .kulak: "KULAK",
    ]
}

struct ChooseRestaurant: WidgetConfigurationIntent {
    static let title: LocalizedStringResource = "Restaurant"

    @Parameter(title: "Restaurant", default: .groepT)
    var restaurant: Restaurant
}

private struct AlmaProvider: AppIntentTimelineProvider {
    func placeholder(in context: Context) -> InfoEntry { InfoEntry(date: Date(), info: WidgetInfo(title: "Alma", link: .alma)) }

    func snapshot(for choice: ChooseRestaurant, in context: Context) async -> InfoEntry { await timeline(for: choice, in: context).entries[0] }

    func timeline(for choice: ChooseRestaurant, in context: Context) async -> Timeline<InfoEntry> {
        await loadTimeline(.alma) { try await WidgetInfo.alma(choice.restaurant.rawValue, today: leuvenCalendar.startOfDay(for: Date())) }
    }
}

struct AlmaWidget: Widget {
    var body: some WidgetConfiguration {
        AppIntentConfiguration(kind: "alma", intent: ChooseRestaurant.self, provider: AlmaProvider()) { InfoView(info: $0.info) }
            .configurationDisplayName(name("Alma menu", "Alma-menu", "Menu Alma"))
            .description(name("What your Alma restaurant serves", "Wat je Alma-restaurant serveert", "Ce que sert ton restaurant Alma"))
            .supportedFamilies([.systemMedium, .systemLarge])
    }
}

struct ActivityWidget: Widget {
    var body: some WidgetConfiguration {
        StaticConfiguration(kind: "activity", provider: InfoProvider(link: .events) { try await WidgetInfo.activity(now: Date()) }) { InfoView(info: $0.info) }
            .configurationDisplayName(name("Next activity", "Volgende activiteit", "Prochaine activité"))
            .description(name("Industria's next event", "De volgende activiteit van Industria", "La prochaine activité d'Industria"))
            .supportedFamilies([.systemSmall, .systemMedium])
    }
}

struct RecupWidget: Widget {
    var body: some WidgetConfiguration {
        StaticConfiguration(kind: "recup", provider: InfoProvider(link: .recup) { try await WidgetInfo.recup(today: leuvenCalendar.startOfDay(for: Date())) }) { InfoView(info: $0.info) }
            .configurationDisplayName(name("Recup parties", "Feestjes in Recup", "Soirées au Recup"))
            .description(name("The next parties at Recup", "De volgende feestjes in Recup", "Les prochaines soirées au Recup"))
            .supportedFamilies([.systemSmall, .systemMedium])
    }
}

struct MagazineWidget: Widget {
    var body: some WidgetConfiguration {
        StaticConfiguration(kind: "magazine", provider: InfoProvider(link: .magazine) { try await WidgetInfo.magazine() }) { InfoView(info: $0.info) }
            .configurationDisplayName("T-magazine")
            .description(name("The cover of the newest issue", "De cover van de nieuwste editie", "La couverture du dernier numéro"))
            .supportedFamilies([.systemSmall, .systemLarge])
    }
}
