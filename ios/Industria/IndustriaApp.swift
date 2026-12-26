import SwiftUI

@main
struct IndustriaApp: App {
    @State private var model = AppModel(demo: ProcessInfo.processInfo.arguments.contains("-demo"))

    var body: some Scene {
        WindowGroup { RootView().environment(model) }
    }
}

enum AppTab: Hashable { case home, events, agenda, toledo, industria }

struct RootView: View {
    @Environment(AppModel.self) private var model
    @Environment(\.scenePhase) private var phase
    @State private var tab = AppTab.home
    @AppStorage("darkMode") private var darkMode = false
    @State private var toledoPath: [ToledoRoute] = []
    @State private var industriaPath: [String] = []
    /// Home opened the page in the Industria tab, so going back returns there.
    @State private var fromHome = false

    var body: some View {
        @Bindable var model = model
        TabView(selection: $tab) {
            HomeView(tab: $tab, toledoPath: $toledoPath, industriaPath: $industriaPath, fromHome: $fromHome).tabItem { Label("Home", systemImage: "house.fill") }.tag(AppTab.home)
            EventsView().tabItem { Label("Events", systemImage: "party.popper.fill") }.tag(AppTab.events)
            AgendaView(tab: $tab).tabItem { Label("Agenda", systemImage: "calendar") }.tag(AppTab.agenda)
            ToledoView(path: $toledoPath).tabItem { Label("Toledo", systemImage: "graduationcap.fill") }.tag(AppTab.toledo)
            AssociationView(path: $industriaPath).tabItem { Label("Industria", systemImage: "person.3.fill") }.tag(AppTab.industria)
        }
        .onChange(of: industriaPath) { _, path in if path.isEmpty, fromHome { tab = .home } }
        .onChange(of: tab) { _, tab in if tab != .industria { fromHome = false } }
        .alert(model.message ?? "", isPresented: Binding(get: { model.message != nil }, set: { if !$0 { model.message = nil } })) {
            Button("OK", role: .cancel) {}
        }
        .background {
            if model.timetableImport == .loading {
                TimetableImport { link in Task { await model.timetableFound(link) } }.frame(width: 1, height: 1).opacity(0).accessibilityHidden(true)
            }
        }
        .onOpenURL { url in
            switch WidgetLink(url) {
            case .alma: (toledoPath, tab) = ([.alma], .toledo)
            case .recup: (industriaPath, tab) = ([recupPage], .industria)
            case .magazine: (industriaPath, tab) = ([magazinePage], .industria)
            case .events: tab = .events
            case nil: break
            }
        }
        .onChange(of: model.reminders, initial: true) { _, reminders in Plan.schedule(reminders) }
        .onChange(of: model.toledo.userId) { _, id in if id != nil { model.importTimetable() } }
        .preferredColorScheme(darkMode || model.blackPage ? .dark : .light)
        .onChange(of: phase, initial: true) { _, phase in
            if phase == .active {
                Task { await model.refreshIfStale() }
                Task { await model.toledo.resume() }
            }
        }
    }
}
