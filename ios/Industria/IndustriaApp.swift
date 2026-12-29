import SwiftUI
import UserNotifications

@main
struct IndustriaApp: App {
    @UIApplicationDelegateAdaptor(AppDelegate.self) private var delegate
    @State private var model = AppModel(demo: ProcessInfo.processInfo.arguments.contains("-demo"))

    init() { UNUserNotificationCenter.current().delegate = NotificationTaps.shared }

    var body: some Scene {
        WindowGroup {
            // After erasing everything, the app starts again as if it was just installed.
            RootView().id(ObjectIdentifier(model)).environment(model)
                .onChange(of: model.erased) { _, erased in if erased { model = AppModel(demo: model.demo) } }
        }
        .backgroundTask(.appRefresh(ToledoNews.task)) { await ToledoNews.check() }
    }
}

enum AppTab: CaseIterable {
    case home, toledo, agenda, events, games, industria

    var label: String {
        switch self {
        case .home: return "Home"
        case .toledo: return "Toledo"
        case .agenda: return "Agenda"
        case .events: return "Events"
        case .games: return t("Games", "Spelletjes", "Jeux")
        case .industria: return "Industria"
        }
    }

    var icon: String {
        switch self {
        case .home: return "house.fill"
        case .toledo: return "graduationcap.fill"
        case .agenda: return "calendar"
        case .events: return "party.popper.fill"
        case .games: return "dice.fill"
        case .industria: return "person.3.fill"
        }
    }
}

/// The buttons at the bottom. Apple's own bar has room for only five tabs on an iPhone.
private struct BottomBar: View {
    let selected: AppTab
    let select: (AppTab) -> Void

    var body: some View {
        HStack(spacing: 0) {
            ForEach(AppTab.allCases, id: \.self) { tab in
                Button { select(tab) } label: {
                    VStack(spacing: 3) {
                        Image(systemName: tab.icon).font(.system(size: 20)).frame(height: 26)
                        Text(tab.label).font(.caption2.weight(.medium)).lineLimit(1).minimumScaleFactor(0.7)
                    }
                    .foregroundStyle(tab == selected ? Color.accentColor : .secondary)
                    .frame(maxWidth: .infinity).padding(.top, 7).padding(.bottom, 3).contentShape(Rectangle())
                }
                .buttonStyle(.plain)
                .accessibilityLabel(tab.label)
                .accessibilityAddTraits(tab == selected ? .isSelected : [])
                .accessibilityIdentifier("tab \(tab)")
            }
        }
        .frame(maxWidth: 900).frame(maxWidth: .infinity)
        // Larger text wouldn't fit six buttons next to each other.
        .dynamicTypeSize(...DynamicTypeSize.large)
        .background(.bar)
        .overlay(alignment: .top) { Divider() }
        .accessibilityElement(children: .contain)
    }
}

extension EnvironmentValues {
    /// False for a tab that stays alive behind the current one.
    @Entry var tabShown = true
}

struct RootView: View {
    @Environment(AppModel.self) private var model
    @Environment(\.scenePhase) private var phase
    @State private var tab = AppTab.home
    @AppStorage("darkMode") private var darkMode = false
    @State private var toledoPath: [ToledoRoute] = []
    @State private var industriaPath: [String] = []
    /// Home opened the page in the Industria tab, so going back returns there.
    @State private var fromHome = false
    @State private var agendaDay: Date?
    @State private var gamesPath: [Game] = []
    @State private var opened: Set<AppTab> = [.home]
    /// The keyboard takes the place of the bottom bar.
    @State private var typing = false

    var body: some View {
        @Bindable var notes = model.notes
        VStack(spacing: 0) {
            ZStack {
                // The tabs that were opened stay alive behind the current one, so each keeps its place.
                ForEach(AppTab.allCases.filter { $0 == tab || ($0 != .games && opened.contains($0)) }, id: \.self) { shown in
                    // On an iPad, lines of text would get too long. The games use the whole screen.
                    screen(shown).frame(maxWidth: shown == .games ? .infinity : 900).environment(\.tabShown, shown == tab).opacity(shown == tab ? 1 : 0).allowsHitTesting(shown == tab).accessibilityHidden(shown != tab)
                }
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .background(Color.page)
            if !typing { BottomBar(selected: tab, select: select) }
        }
        .onReceive(NotificationCenter.default.publisher(for: UIResponder.keyboardWillShowNotification)) { _ in typing = true }
        .onReceive(NotificationCenter.default.publisher(for: UIResponder.keyboardWillHideNotification)) { _ in typing = false }
        .fullScreenCover(isPresented: Binding(get: { !model.settings.toured }, set: { model.settings.toured = !$0 })) {
            TourView { model.settings.toured = true }
        }
        .onChange(of: industriaPath) { _, path in if path.isEmpty, fromHome { tab = .home } }
        .onChange(of: tab) { _, tab in
            opened.insert(tab)
            if tab != .industria { fromHome = false }
        }
        .alert(model.message ?? "", isPresented: Binding(get: { model.message != nil }, set: { if !$0 { model.message = nil } })) {
            Button("OK", role: .cancel) {}
        }
        .background {
            if model.timetableImport == .loading {
                TimetableImport { link in Task { await model.timetableFound(link) } }.frame(width: 1, height: 1).opacity(0).accessibilityHidden(true)
            } else if model.examImport {
                // After the timetable, because the first one also logs in to KU Loket.
                ExamImport { model.examsFound($0) }.frame(width: 1, height: 1).opacity(0).accessibilityHidden(true)
            } else if model.toledo.portalLogin && (model.toledo.signedIn || model.toledo.down) {
                PortalImport { worked in Task { await model.toledo.portalLoginDone(worked) } }.frame(width: 1, height: 1).opacity(0).accessibilityHidden(true)
            }
        }
        .fullScreenCover(item: $notes.shown, onDismiss: { model.notes.load() }) { NoteView(open: $0, shelf: model.notes) }
        .onOpenURL { url in
            if url.isFileURL {
                model.addNotes([url], course: nil)
                // iOS made this copy for the app.
                if url.pathComponents.contains("Inbox") { try? FileManager.default.removeItem(at: url) }
                (toledoPath, tab) = ([.notes], .toledo)
                return
            }
            switch WidgetLink(url) {
            case .alma: (toledoPath, tab) = ([.alma], .toledo)
            case .recup: (industriaPath, tab) = ([recupPage], .industria)
            case .magazine: (industriaPath, tab) = ([magazinePage], .industria)
            case .events: tab = .events
            case nil: break
            }
        }
        .onChange(of: NotificationTaps.shared.toledo, initial: true) { _, tapped in
            guard tapped else { return }
            NotificationTaps.shared.toledo = false
            (toledoPath, tab) = ([], .toledo)
        }
        .onChange(of: model.reminders, initial: true) { _, reminders in Plan.schedule(reminders) }
        .onChange(of: model.toledo.signedIn) { _, signedIn in if signedIn { model.importTimetable(); model.importExams() } }
        .preferredColorScheme(darkMode || (model.blackPages > 0 && tab == .industria) ? .dark : .light)
        .onChange(of: phase, initial: true) { _, phase in
            if phase == .active {
                Task { await model.refreshIfStale() }
                Task { await model.toledo.resume() }
            } else if phase == .background, !model.demo {
                ToledoNews.schedule(model.settings.toledoNews)
            }
        }
    }

    @ViewBuilder
    private func screen(_ tab: AppTab) -> some View {
        switch tab {
        case .home: HomeView(tab: $tab, toledoPath: $toledoPath, gamesPath: $gamesPath, industriaPath: $industriaPath, fromHome: $fromHome, agendaDay: $agendaDay)
        case .toledo: ToledoView(path: $toledoPath)
        case .agenda: AgendaView(tab: $tab, show: $agendaDay)
        case .events: EventsView()
        case .games: GamesView(path: $gamesPath)
        case .industria: AssociationView(path: $industriaPath) { gamesPath = [.run]; self.tab = .games }
        }
    }

    /// Tapping the open tab again returns to its first screen.
    private func select(_ new: AppTab) {
        fromHome = false
        if new == tab {
            switch new {
            case .toledo: toledoPath = []
            case .games: gamesPath = []
            case .industria: industriaPath = []
            default: break
            }
        }
        tab = new
    }
}
