import SwiftUI

struct HomeView: View {
    @Environment(AppModel.self) private var model
    @Binding var tab: AppTab
    @Binding var toledoPath: [ToledoRoute]
    @AppStorage("darkMode") private var darkMode = false
    @Environment(\.openURL) private var openURL
    @State private var page: WebPage?
    @State private var selected: IndustriaEvent?
    @State private var printing = false
    @State private var settingsOpen = false

    var body: some View {
        Page(title: "Industria", subtitle: model.today.long, logo: true) {
            ForEach(model.settings.home.filter { !model.settings.hidden.contains($0) }, id: \.self) { part($0) }
        }
        .overlay(alignment: .topTrailing) {
            HStack(spacing: 8) {
                round(t("Settings", "Instellingen", "Réglages"), "gearshape.fill") { settingsOpen = true }
                round(darkMode ? t("Switch to light mode", "Lichte modus", "Passer en mode clair") : t("Switch to dark mode", "Donkere modus", "Passer en mode sombre"), darkMode ? "sun.max.fill" : "moon.fill") { darkMode.toggle() }
            }
            .padding(.top, 16).padding(.trailing, 20)
        }
        .refreshable { await model.refresh() }
        .opens($page)
        .sheet(isPresented: $settingsOpen) { SettingsView() }
        .sheet(isPresented: $printing) {
            PrintView().overlay(alignment: .topTrailing) { Button(t("Done", "Klaar", "OK")) { printing = false }.padding(20) }
        }
        .sheet(item: $selected) { EventDetail(event: $0) }
    }

    private func round(_ label: String, _ icon: String, _ action: @escaping () -> Void) -> some View {
        Button(label, systemImage: icon, action: action)
            .labelStyle(.iconOnly).font(.title3).padding(12).background(Color.card, in: Circle())
    }

    private func openAlma() {
        toledoPath = [.alma]
        tab = .toledo
    }

    @ViewBuilder
    private func part(_ section: HomeSection) -> some View {
        switch section {
        case .activities: activities
        case .shortcuts: shortcuts
        case .today: todayList
        case .alma: if !model.settings.favouriteDishes.isEmpty { FavouriteDishes(open: openAlma).id(model.settings.almaRestaurant) }
        case .library: if let id = model.settings.favouriteLibrary { FavouriteLibrary(id: id).id(id) }
        }
    }

    @ViewBuilder
    private var activities: some View {
        if model.upcoming.isEmpty {
            Text(t("No upcoming activities on the website right now.", "Er staan nu geen komende activiteiten op de website.", "Aucune activité à venir sur le site pour le moment.")).foregroundStyle(.secondary)
        } else {
            ScrollView(.horizontal, showsIndicators: false) {
                LazyHStack(spacing: 12) {
                    ForEach(model.upcoming.prefix(5)) { event in
                        Button { selected = event } label: { HeroCard(event: event, now: model.now) }
                            .buttonStyle(.plain)
                            .containerRelativeFrame(.horizontal) { width, _ in width - 28 }
                    }
                }
                .scrollTargetLayout()
            }
            .scrollTargetBehavior(.viewAligned)
            .scrollClipDisabled()
        }
    }

    @ViewBuilder
    private var shortcuts: some View {
        HStack(spacing: 8) {
            Tile(label: "Toledo", icon: "graduationcap.fill") { tab = .toledo }
            Tile(label: "Mail", icon: "envelope.fill") { openMail($page) }
            Tile(label: t("Books", "Boeken", "Livres"), icon: "books.vertical.fill") { page = WebPage(Links.books) }
            Tile(label: "Alma", icon: "fork.knife", action: openAlma)
            Tile(label: t("Print", "Printen", "Imprimer"), icon: "printer.fill") { printing = true }
        }
        Button("KU Leuven Authenticator", systemImage: "key.fill") { openURL(URL(string: Links.authenticator)!) }
            .font(.footnote)
    }

    @ViewBuilder
    private var todayList: some View {
        let today = model.items(on: model.today)
        HStack(alignment: .lastTextBaseline) {
            SectionTitle(t("Today", "Vandaag", "Aujourd'hui"))
            Spacer()
            Button(t("Full agenda", "Volledige agenda", "Agenda complet")) { tab = .agenda }
        }
        if today.isEmpty {
            Text(model.hasTimetable ? t("Nothing planned today.", "Vandaag niets gepland.", "Rien de prévu aujourd'hui.") : t("No Industria activities today.", "Vandaag geen activiteiten van Industria.", "Pas d'activité d'Industria aujourd'hui.")).foregroundStyle(.secondary)
        }
        DayList(items: today, day: model.today) { selected = $0 }
        if !model.hasTimetable {
            Button { tab = .toledo } label: {
                VStack(alignment: .leading, spacing: 4) {
                    Text(t("Add your class timetable", "Voeg je lessenrooster toe", "Ajoute ton horaire de cours")).font(.headline)
                    Text(t("See classes and activities together, and which ones overlap.", "Zie lessen en activiteiten samen, en welke overlappen.", "Vois les cours et les activités ensemble, et lesquels se chevauchent."))
                }
                .multilineTextAlignment(.leading).cardStyle()
            }
            .buttonStyle(.plain)
        }
    }
}

/// Favourite dishes on the next menu of the student's restaurant.
private struct FavouriteDishes: View {
    @Environment(AppModel.self) private var model
    let open: () -> Void
    @State private var next: (Date, [Dish])?

    var body: some View {
        VStack(spacing: 0) {
            if let (day, menu) = next {
                let dishes = menu.filter(model.settings.isFavourite)
                Button(action: open) {
                    VStack(alignment: .leading, spacing: 4) {
                        Text("\(Alma.restaurants.first { $0.0 == model.settings.almaRestaurant }?.1 ?? "Alma"), \(day.relative(to: model.today))").font(.headline)
                        if dishes.isEmpty { Text(t("None of your favourite dishes is on the menu.", "Geen van je favoriete gerechten staat op het menu.", "Aucun de tes plats favoris n'est au menu.")) }
                        ForEach(dishes, id: \.self) { Label($0.name, systemImage: "heart.fill") }
                    }
                    .multilineTextAlignment(.leading).cardStyle()
                }
                .buttonStyle(.plain)
            }
        }
        .task(id: model.today) { next = try? await Alma.nextMenu(model.settings.almaRestaurant, from: model.today) }
    }
}

/// Loads again whenever the app's clock moves on, because the count changes all the time.
private struct FavouriteLibrary: View {
    @Environment(AppModel.self) private var model
    let id: String
    @State private var library: Library?

    var body: some View {
        VStack(spacing: 0) { if let library { LibraryCard(library: library) } }
            .task(id: model.now) { library = try? await Libraries.load(model.today).first { $0.id == id } }
    }
}

private struct HeroCard: View {
    let event: IndustriaEvent
    let now: Date

    var body: some View {
        VStack(alignment: .leading, spacing: 4) {
            Text(event.countdown(now)).font(.caption.weight(.semibold)).foregroundStyle(.white)
                .padding(.horizontal, 10).padding(.vertical, 5).background(Color.logoRed, in: Capsule())
            Spacer(minLength: 24)
            Text(event.title).font(.title2.bold()).lineLimit(2)
            Text([event.dateText, event.location].compactMap { $0 }.joined(separator: "\n")).font(.subheadline).lineLimit(3)
            ClashPill(event: event).padding(.top, 2)
        }
        .foregroundStyle(.white).multilineTextAlignment(.leading)
        .padding(16).frame(maxWidth: .infinity, minHeight: 230, alignment: .leading)
        .background {
            EventImage(event: event).overlay(
                LinearGradient(colors: [.banner.opacity(0.25), .banner.opacity(0.95)], startPoint: .top, endPoint: .bottom))
        }
        .clipShape(RoundedRectangle(cornerRadius: 24)).contentShape(RoundedRectangle(cornerRadius: 24))
    }
}
