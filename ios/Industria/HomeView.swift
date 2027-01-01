import SwiftUI

struct HomeView: View {
    @Environment(AppModel.self) private var model
    @Binding var tab: AppTab
    @Binding var toledoPath: [ToledoRoute]
    @Binding var gamesPath: [Game]
    @Binding var industriaPath: [String]
    @Binding var fromHome: Bool
    @Binding var agendaDay: Date?
    @AppStorage("darkMode") private var darkMode = false
    @Environment(\.openURL) private var openURL
    @State private var page: WebPage?
    @State private var selected: IndustriaEvent?
    @State private var editing: PersonalItem?
    @State private var searching = false
    @State private var found: Findable?
    @State private var settingsOpen = false

    var body: some View {
        Page(title: "Industria", subtitle: model.today.long, logo: true, corner: AnyView(buttons)) {
            Button { searching = true } label: {
                Label(t("Search the app", "Zoeken in de app", "Chercher dans l'appli"), systemImage: "magnifyingglass").foregroundStyle(.secondary)
                    .padding(.horizontal, 16).padding(.vertical, 12).frame(maxWidth: .infinity, alignment: .leading).background(Color.card, in: RoundedRectangle(cornerRadius: 14))
            }
            .buttonStyle(.plain)
            if let update = model.update, update.build > model.settings.skippedUpdate {
                UpdateCard(update: update, help: { openURL(URL(string: AppUpdate.help)!) }, skip: { model.settings.skippedUpdate = update.build })
            }
            ForEach(model.settings.home.filter { !model.settings.hidden.contains($0) }, id: \.self) { part($0) }
        }
        .refreshable { await model.refresh() }
        .opens($page)
        .sheet(isPresented: $settingsOpen) { SettingsView() }
        // The result opens once the search is gone, because only one sheet fits on the screen.
        .sheet(isPresented: $searching, onDismiss: { found?.open(); found = nil }) { SearchView(all: findables) { found = $0 } }
        .sheet(item: $editing) { PersonalItemEditor(item: $0) }
        .sheet(item: $selected) { EventDetail(event: $0) }
    }

    private var buttons: some View {
        HStack(spacing: 8) {
            round(t("Settings", "Instellingen", "Réglages"), "gearshape.fill") { settingsOpen = true }
            round(darkMode ? t("Switch to light mode", "Lichte modus", "Passer en mode clair") : t("Switch to dark mode", "Donkere modus", "Passer en mode sombre"), darkMode ? "sun.max.fill" : "moon.fill") { darkMode.toggle() }
        }
    }

    private func round(_ label: String, _ icon: String, _ action: @escaping () -> Void) -> some View {
        Button(label, systemImage: icon, action: action)
            .labelStyle(.iconOnly).font(.title3).padding(12).background(Color.card, in: Circle())
    }

    private func openAlma() { openToledo(.alma) }

    private func openToledo(_ screen: ToledoRoute) {
        toledoPath = [screen]
        tab = .toledo
    }

    private func open(_ game: Game) {
        gamesPath = [game]
        tab = .games
    }

    private func openDay(_ day: Date) {
        agendaDay = day
        tab = .agenda
    }

    /// Everything that the search can find.
    private var findables: [Findable] {
        let toledo = model.toledo
        var all = [
            Findable(title: t("Alma menu", "Alma-menu", "Menu Alma"), detail: "Toledo", words: "eten lunch restaurant food manger", open: openAlma),
            Findable(title: t("Libraries", "Bibliotheken", "Bibliothèques"), detail: "Toledo", words: "bib agora library kurt plaats seat place studeren study") { openToledo(.libraries) },
            Findable(title: t("Print", "Printen", "Imprimer"), detail: "Toledo", words: "printer afdrukken kopie copy scan") { openToledo(.printing) },
            Findable(title: t("Find a room", "Zoek een lokaal", "Trouver un local"), detail: "Toledo", words: "campus map kaart plan") { openToledo(.room) },
            Findable(title: t("Exams", "Examens", "Examens"), detail: "Toledo", words: "ku loket") { openToledo(.exams) },
            Findable(title: notesName, detail: "Toledo", words: "notes notities schrijven pencil pdf") { openToledo(.notes) },
            Findable(title: t("Free shifts", "Vrije shiften", "Shifts libres"), detail: "Industria", words: "crew helpen help work") { openIndustria(shiftsPage) },
            Findable(title: t("Rewards", "Beloningen", "Récompenses"), detail: "Industria", words: "crew points punten") { openIndustria(rewardsPage) },
            Findable(title: "Agenda", detail: t("Classes, activities and your own items", "Lessen, activiteiten en je eigen items", "Cours, activités et tes éléments"), words: "lessenrooster timetable horaire kalender calendar") { tab = .agenda },
            Findable(title: "Events", detail: "Industria", words: "activiteiten activités activities") { tab = .events },
            Findable(title: t("Settings", "Instellingen", "Réglages"), detail: t("Language, reminders and Home", "Taal, herinneringen en startscherm", "Langue, rappels et accueil"), words: "melding notification google") { settingsOpen = true },
            Findable(title: "Mail", detail: "KU Leuven", words: "outlook e-mail") { openMail($page) },
            Findable(title: "KU Loket", detail: "KU Leuven") { page = WebPage(Links.kuLoket) },
        ]
        let games: [(Game, String)] = [
            (.picker, t("Finger picker", "Vingerkiezer", "Doigt au hasard")), (.wiezen, "Wiezen"), (.poepen, t("Oh Hell", "Boerenbridge", "L'ascenseur")), (.mexico, "Mexico"),
            (.bomb, t("Ticking bomb", "Tikkende bom", "Bombe à retardement")), (.undercover, "Undercover"), (.pimpampet, pimpampetName), (.circle, circleName),
            (.four, t("Four in a row", "Vier op een rij", "Puissance 4")), (.chess, t("Chess", "Schaken", "Échecs")), (.run, runName), (.ski, skiName),
        ]
        all += games.map { game, name in Findable(title: name, detail: t("Games", "Spelletjes", "Jeux"), words: "spelletjes games jeux dobbelstenen kaarten bordspel 4 op een rij schaak" + (game == .poepen ? " poepen" : game == .pimpampet ? " pim pam pet letter woord" : game == .circle ? " kings kingsen ring of fire drankspel" : game == .ski ? " ski skiën skier pistes sneeuw" : "")) { open(game) } }
        all += model.exams.map { exam in Findable(title: exam.title, detail: t("Exam", "Examen", "Examen") + ", " + exam.day.relative(to: model.today), words: exam.location ?? "") { openDay(exam.day) } }
        all += ((toledo.courses.isEmpty ? toledo.archived : toledo.courses) + toledo.old).map { course in Findable(title: course.name, detail: "Toledo", words: course.code) { openToledo(.course(course)) } }
        all += model.upcoming.map { event in
            Findable(title: event.title, detail: [event.dateText, event.location].compactMap { $0 }.joined(separator: ", "), words: "Industria " + event.details) { selected = event }
        }
        all += (model.shifts?.shifts ?? []).filter { $0.start > model.now }.map { shift in
            Findable(title: shift.title, detail: t("Your shift", "Jouw shift", "Ton shift") + ", " + shift.start.relative(to: model.today)) { openDay(shift.start) }
        }
        // Every class once, on its next day.
        var seen = Set<String>()
        for entry in (model.calendar + model.phone).filter({ $0.end > model.now }).sorted(by: { $0.start < $1.start }) where seen.insert("\(entry.source) \(entry.title)").inserted {
            all.append(Findable(title: entry.title, detail: [entry.start.relative(to: model.today), entry.location].compactMap { $0 }.joined(separator: ", ")) { openDay(entry.start) })
        }
        all += model.personal.filter { !$0.isExam }.map { item in Findable(title: item.title, detail: t("Personal", "Persoonlijk", "Personnel"), words: item.location ?? "") { editing = item } }
        all += associationPages(open: openIndustria) { page = WebPage($0) }
        all += toledo.news.map { news in
            Findable(title: news.title, detail: news.course) {
                toledoPath = toledo.courses.first { $0.name == news.course }.map { [.course($0)] } ?? []
                tab = .toledo
            }
        }
        all += model.allSongs.map { song in Findable(title: song.title, detail: t("Songbook", "Liederboek", "Chansonnier"), words: song.text) { openIndustria(songPage + song.title) } }
        return all
    }

    private func openIndustria(_ screen: String) {
        industriaPath = [screen]
        fromHome = true
        tab = .industria
    }

    @ViewBuilder
    private func part(_ section: HomeSection) -> some View {
        switch section {
        case .activities: activities
        case .shortcuts: shortcuts
        case .exams: NextExam { openToledo(.exams) }
        case .today: todayList
        case .magazine: MagazineCard { openIndustria(magazinePage) }
        case .recup: RecupCard { openIndustria(recupPage) }
        case .photos: Photos(open: openIndustria)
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
            Tile(label: "Mail", icon: "envelope.fill", badge: model.toledo.portal?.unreadMail ?? 0) { openMail($page) }
            Tile(label: t("Books", "Boeken", "Livres"), icon: "books.vertical.fill") { page = WebPage(Links.books) }
            Tile(label: "Alma", icon: "fork.knife", action: openAlma)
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

/// The newest T-magazine.
private struct MagazineCard: View {
    let open: () -> Void
    @Environment(AppModel.self) private var model
    @State private var newest: Issue?

    var body: some View {
        Button(action: open) {
            HStack(spacing: 16) {
                Color.page.frame(width: 72, height: 102)
                    .overlay {
                        AsyncImage(url: newest?.cover) { $0.resizable().scaledToFill() } placeholder: { Image(systemName: "book.fill").foregroundStyle(Color.accentColor) }
                    }
                    .clipShape(RoundedRectangle(cornerRadius: 8))
                VStack(alignment: .leading, spacing: 4) {
                    Text("T-magazine").font(.title3.bold())
                    Text(newest.map { t("Newest issue", "Nieuwste editie", "Dernier numéro") + ": " + $0.title } ?? t("Read all the issues", "Lees alle edities", "Lis tous les numéros"))
                }
            }
            .multilineTextAlignment(.leading).cardStyle()
        }
        .buttonStyle(.plain)
        .task(id: model.today) {
            if let page = try? await IndustriaPages.page(t("t-magazine-en", "t-magazine")) { newest = Magazine.issues(page).first }
        }
    }
}

/// Tonight's or the next party, in the look of Recup's site.
private struct RecupCard: View {
    let open: () -> Void
    @Environment(AppModel.self) private var model
    @State private var party: RecupDay?
    /// The evening the list was last read for, because reading it takes a few seconds.
    @State private var loaded: Date?

    /// A night at the bar runs until 5 in the morning.
    private var tonight: Date { leuvenCalendar.startOfDay(for: model.now.addingTimeInterval(-5 * 3600)) }

    private var line: String {
        guard let party, let name = party.party else { return t("Free shifts, prices and parties", "Vrije shiften, prijzen en feestjes", "Shifts libres, prix et soirées") }
        return (party.date == tonight ? t("Tonight", "Vanavond", "Ce soir") : party.date.relative(to: model.today)) + ": " + name
    }

    var body: some View {
        Button(action: open) {
            VStack(alignment: .leading, spacing: 4) {
                Text("Recup").font(.system(.title, design: .serif).bold()).foregroundStyle(.white)
                Text(line).font(.headline).foregroundStyle(Color.recup)
            }
            .multilineTextAlignment(.leading)
            .padding(16).frame(maxWidth: .infinity, minHeight: 126, alignment: .bottomLeading)
            .background { ZStack { Color.black; RecupCrowd() } }
            .clipShape(RoundedRectangle(cornerRadius: 18)).contentShape(RoundedRectangle(cornerRadius: 18))
        }
        .buttonStyle(.plain)
        .task(id: tonight) {
            guard loaded != tonight, let (days, _) = try? await RecupList.load(from: tonight) else { return }
            party = days.first { $0.party != nil }
            loaded = tonight
        }
    }
}

/// The newest photo albums, side by side.
private struct Photos: View {
    let open: (String) -> Void
    @Environment(AppModel.self) private var model
    @State private var albums: [PictureCard] = []

    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            HStack(alignment: .lastTextBaseline) {
                SectionTitle(t("Photos", "Foto's", "Photos"))
                Spacer()
                Button(t("All albums", "Alle albums", "Tous les albums")) { open(t("media-en", "media")) }
            }
            ScrollView(.horizontal, showsIndicators: false) {
                LazyHStack(alignment: .top, spacing: 12) {
                    ForEach(albums, id: \.self) { album in
                        Button { open(albumPage + album.url.absoluteString) } label: {
                            VStack(alignment: .leading, spacing: 2) {
                                Color.card.frame(width: 220, height: 147)
                                    .overlay { AsyncImage(url: album.picture) { $0.resizable().scaledToFill() } placeholder: { ProgressView() } }
                                    .clipShape(RoundedRectangle(cornerRadius: 12))
                                Text(album.title).font(.headline).lineLimit(1).padding(.top, 6)
                                if let text = album.text { Text(text).font(.caption).foregroundStyle(.secondary) }
                            }
                            .frame(width: 220).contentShape(Rectangle())
                        }
                        .buttonStyle(.plain)
                    }
                }
            }
            .scrollClipDisabled()
        }
        .task(id: model.today) {
            if let page = try? await IndustriaPages.page(t("media-en", "media")) { albums = Albums.on(page) }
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
