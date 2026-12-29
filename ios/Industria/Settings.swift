import SwiftUI
import UserNotifications

/// The parts of Home, in their first order.
enum HomeSection: String, Codable, CaseIterable {
    case activities, shortcuts, exams, today, magazine, recup, alma, library, photos

    var label: String {
        switch self {
        case .activities: return t("Activities", "Activiteiten", "Activités")
        case .shortcuts: return t("Shortcuts", "Snelkoppelingen", "Raccourcis")
        case .exams: return t("Exams", "Examens", "Examens")
        case .today: return t("Today", "Vandaag", "Aujourd'hui")
        case .magazine: return "T-magazine"
        case .recup: return "Recup"
        case .photos: return t("Photos", "Foto's", "Photos")
        case .alma: return t("Favourite dishes at Alma", "Favoriete gerechten bij Alma", "Plats favoris chez Alma")
        case .library: return t("Favourite library", "Favoriete bibliotheek", "Bibliothèque favorite")
        }
    }
}

/// What the student chose in the app's settings.
struct Settings: Codable, Equatable {
    /// "nl", "fr", "en", or nil to follow the phone.
    var language: String?
    /// Minutes before the start that a reminder comes, for each kind that has reminders.
    var reminders: [PlanKind: Int] = [:]
    var home = HomeSection.allCases
    var hidden: Set<HomeSection> = []
    var almaRestaurant = "groep-t"
    var favouriteDishes: Set<String> = []
    /// The library to show on Home.
    var favouriteLibrary: String?
    /// The calendars on the phone that the agenda shows too.
    var phoneCalendars: Set<String> = []
    /// False until the student has seen or skipped the walkthrough.
    var toured = true
    /// The build of the last update that the student didn't want to hear about any more.
    var skippedUpdate = 0
    /// Notifications for what is new on Toledo.
    var toledoNews = false
    /// Saves the files of all courses by itself.
    var toledoSave = true
    var toledoSaveMobile = true
    /// Keeps videos too. They only download by themselves on Wi-Fi.
    var toledoSaveVideos = false
    /// The space for files from Toledo in GB, or 0 for no limit.
    var toledoSpace = 10

    private static func key(_ dish: Dish) -> String { dish.name.trimmingCharacters(in: .whitespaces).lowercased() }

    func isFavourite(_ dish: Dish) -> Bool { favouriteDishes.contains(Self.key(dish)) }

    mutating func toggleFavourite(_ dish: Dish) {
        if favouriteDishes.remove(Self.key(dish)) == nil { favouriteDishes.insert(Self.key(dish)) }
    }

    /// Moves `section` one place up or down.
    mutating func move(_ section: HomeSection, by step: Int) {
        guard let from = home.firstIndex(of: section), home.indices.contains(from + step) else { return }
        home.swapAt(from, from + step)
    }
}

extension Settings {
    static var saved: Settings {
        UserDefaults.standard.data(forKey: "settings").flatMap { try? JSONDecoder().decode(Settings.self, from: $0) } ?? Settings(toured: false)
    }

    /// A setting that this version adds gets its first value, and the others stay.
    init(from decoder: Decoder) throws {
        let saved = try decoder.container(keyedBy: CodingKeys.self)
        func read<Value: Decodable>(_ key: CodingKeys, _ first: Value) -> Value { (try? saved.decodeIfPresent(Value.self, forKey: key)) ?? first }
        language = try? saved.decodeIfPresent(String.self, forKey: .language)
        reminders = read(.reminders, [:])
        home = read(.home, HomeSection.allCases)
        for (index, section) in HomeSection.allCases.enumerated() where !home.contains(section) {
            // A part that a newer version added goes after the one that it follows by default.
            let before = index == 0 ? nil : home.firstIndex(of: HomeSection.allCases[index - 1])
            home.insert(section, at: before.map { $0 + 1 } ?? 0)
        }
        hidden = read(.hidden, [])
        almaRestaurant = read(.almaRestaurant, "groep-t")
        favouriteDishes = read(.favouriteDishes, [])
        toured = read(.toured, false)
        skippedUpdate = read(.skippedUpdate, 0)
        toledoNews = read(.toledoNews, false)
        toledoSave = read(.toledoSave, true)
        toledoSaveMobile = read(.toledoSaveMobile, true)
        toledoSaveVideos = read(.toledoSaveVideos, false)
        toledoSpace = read(.toledoSpace, 10)
        phoneCalendars = read(.phoneCalendars, [])
        favouriteLibrary = try? saved.decodeIfPresent(String.self, forKey: .favouriteLibrary)
    }
}

/// The kinds that can have reminders, with the times to choose from in minutes.
private let reminderChoices: [(PlanKind, [Int])] = [
    (.classes, [10, 15, 30, 60]), (.shift, [15, 30, 60, 120]), (.deadline, [60, 180, 1440, 2880]), (.exam, [60, 120, 1440, 2880]),
    (.activity, [30, 60, 120, 1440]), (.personal, [10, 15, 30, 60]),
]

/// Saving all courses, and how much space that may take.
private struct ToledoSpaceSection: View {
    @Environment(AppModel.self) private var model
    @State private var used: Int?

    var body: some View {
        @Bindable var model = model
        Section {
            Toggle(t("Save all my courses", "Al mijn vakken bewaren", "Enregistrer tous mes cours"), isOn: $model.settings.toledoSave)
                .onChange(of: model.settings.toledoSave) { model.toledo.saveAll() }
            Toggle(t("Also on mobile data", "Ook met mobiele data", "Aussi avec les données mobiles"), isOn: $model.settings.toledoSaveMobile)
                .disabled(!model.settings.toledoSave)
                .onChange(of: model.settings.toledoSaveMobile) { model.toledo.saveAll() }
            Toggle(t("Save videos too", "Ook video's bewaren", "Enregistrer aussi les vidéos"), isOn: $model.settings.toledoSaveVideos)
                .onChange(of: model.settings.toledoSaveVideos) {
                    Task { used = await model.toledo.spaceChanged() }
                    model.toledo.saveAll()
                }
            Picker(t("Space for Toledo files", "Ruimte voor Toledo-bestanden", "Espace pour les fichiers Toledo"), selection: $model.settings.toledoSpace) {
                ForEach([2, 5, 10, 25, 50, 0], id: \.self) { Text($0 == 0 ? t("No limit", "Geen limiet", "Sans limite") : "\($0) GB").tag($0) }
            }
            .task(id: model.settings.toledoSpace) { used = await model.toledo.spaceChanged() }
            if let used {
                let amount = Int64(used).formatted(.byteCount(style: .file))
                Text(t("Now in use: \(amount)", "Nu in gebruik: \(amount)", "Utilisé : \(amount)")).foregroundStyle(.secondary)
            }
        } header: {
            Text(t("Toledo without internet", "Toledo zonder internet", "Toledo sans internet"))
        } footer: {
            Text(t("While the app is open, it saves the files of your courses once a day. Videos can take many GB, so they only download by themselves on Wi-Fi. While Toledo is down, you save a course yourself from the Toledo archive.",
                   "Terwijl de app open is, bewaart die een keer per dag de bestanden van je vakken. Video's kunnen veel GB innemen, dus die downloaden alleen vanzelf met wifi. Als Toledo plat ligt, bewaar je zelf een vak uit het Toledo-archief.",
                   "Quand l'appli est ouverte, elle enregistre une fois par jour les fichiers de tes cours. Les vidéos peuvent prendre beaucoup de Go, donc elles ne se téléchargent seules qu'en Wi-Fi. Quand Toledo est en panne, tu enregistres toi-même un cours depuis les archives de Toledo."))
        }
    }
}

struct SettingsView: View {
    /// Just the settings that the agenda uses.
    var agendaOnly = false
    @Environment(AppModel.self) private var model
    @Environment(\.dismiss) private var dismiss
    @State private var refused = false
    @State private var askingToErase = false
    @State private var touring = false

    private func name(_ kind: PlanKind) -> String {
        switch kind {
        case .classes: return t("Classes", "Lessen", "Cours")
        case .shift: return t("Your shifts", "Jouw shiften", "Tes shifts")
        case .deadline: return t("Toledo deadlines", "Toledo-deadlines", "Échéances Toledo")
        case .exam: return t("Exams", "Examens", "Examens")
        case .activity: return t("Saved and signed-up activities", "Bewaarde activiteiten en inschrijvingen", "Activités enregistrées et inscriptions")
        case .personal: return t("Your own items", "Je eigen items", "Tes propres éléments")
        }
    }

    private func before(_ minutes: Int) -> String {
        if minutes < 60 { return "\(minutes) min" }
        if minutes < 1440 { return t("\(minutes / 60) h", "\(minutes / 60) u", "\(minutes / 60) h") }
        return minutes == 1440 ? t("1 day", "1 dag", "1 jour") : t("\(minutes / 1440) days", "\(minutes / 1440) dagen", "\(minutes / 1440) jours")
    }

    private func setToledoNews(_ on: Bool) {
        model.settings.toledoNews = on
        if !model.demo { ToledoNews.schedule(on) }
        guard on else { return }
        Task { refused = (try? await UNUserNotificationCenter.current().requestAuthorization(options: [.alert, .sound])) != true }
    }

    private func setReminder(_ kind: PlanKind, _ minutes: Int?) {
        model.settings.reminders[kind] = minutes
        guard minutes != nil else { return }
        Task {
            let granted = (try? await UNUserNotificationCenter.current().requestAuthorization(options: [.alert, .sound])) ?? false
            refused = !granted
            if granted { Plan.schedule(model.reminders) }
        }
    }

    var body: some View {
        @Bindable var model = model
        NavigationStack {
            Form {
                if !agendaOnly {
                    Section {
                        LanguagePicker()
                    } header: {
                        Text(t("Language", "Taal", "Langue"))
                    } footer: {
                        Text(t("Phone uses your phone's language, or English when the app doesn't have it.", "Telefoon gebruikt de taal van je telefoon, of Engels als de app die niet heeft.", "Téléphone utilise la langue de ton téléphone, ou l'anglais si l'appli ne l'a pas."))
                    }
                    Section { Button(t("Show the walkthrough again", "Rondleiding opnieuw tonen", "Revoir la visite guidée")) { touring = true } }
                }
                Section {
                    ForEach(reminderChoices, id: \.0) { kind, choices in
                        Toggle(name(kind), isOn: Binding(
                            get: { model.settings.reminders[kind] != nil }, set: { setReminder(kind, $0 ? choices[1] : nil) }))
                        if let chosen = model.settings.reminders[kind] {
                            Picker(name(kind), selection: Binding(get: { chosen }, set: { setReminder(kind, $0) })) {
                                ForEach(choices, id: \.self) { Text(before($0)).tag($0) }
                            }
                            .pickerStyle(.segmented)
                        }
                    }
                    if refused {
                        Text(t("Notifications are blocked. Allow them for Industria in your iPhone's settings.",
                               "Meldingen zijn geblokkeerd. Sta ze voor Industria toe in de instellingen van je iPhone.",
                               "Les notifications sont bloquées. Autorise-les pour Industria dans les réglages de ton iPhone.")).foregroundStyle(.red)
                    }
                } header: {
                    Text(t("Reminders", "Herinneringen", "Rappels"))
                } footer: {
                    Text(t("A notification before something starts. Open the app at least once a week, so that it knows about changes.",
                           "Een melding voor iets begint. Open de app minstens één keer per week, zodat die wijzigingen kent.",
                           "Une notification avant que quelque chose commence. Ouvre l'appli au moins une fois par semaine, pour qu'elle connaisse les changements."))
                }
                if !agendaOnly {
                    Section {
                        Toggle(t("Notifications for new updates", "Meldingen voor nieuwe updates", "Notifications des nouveautés"),
                               isOn: Binding(get: { model.settings.toledoNews }, set: { setToledoNews($0) }))
                    } header: {
                        Text(t("New on Toledo", "Nieuw op Toledo", "Nouveau sur Toledo"))
                    } footer: {
                        Text(t("For new files, grades, tests and messages. Your iPhone decides when the app may look, so a notification can come hours late. If you swipe the app away or KU Leuven logs you out, open the app again.",
                               "Voor nieuwe bestanden, punten, tests en berichten. Je iPhone beslist wanneer de app mag kijken, dus een melding kan uren later komen. Als je de app wegveegt of KU Leuven je uitlogt, open de app dan opnieuw.",
                               "Pour les nouveaux fichiers, notes, tests et messages. Ton iPhone décide quand l'appli peut regarder, donc une notification peut arriver des heures en retard. Si tu fermes l'appli en la balayant ou si KU Leuven te déconnecte, rouvre l'appli."))
                    }
                }
                if !agendaOnly { ToledoSpaceSection() }
                PhoneCalendarSection()
                if !agendaOnly {
                    Section {
                        ForEach(Array(model.settings.home.enumerated()), id: \.element) { index, section in
                            HStack {
                                Text(section.label)
                                Spacer()
                                Button(t("Move \(section.label) up", "\(section.label) omhoog", "Monter \(section.label)"), systemImage: "chevron.up") {
                                    model.settings.move(section, by: -1)
                                }
                                .disabled(index == 0)
                                Button(t("Move \(section.label) down", "\(section.label) omlaag", "Descendre \(section.label)"), systemImage: "chevron.down") {
                                    model.settings.move(section, by: 1)
                                }
                                .disabled(index == model.settings.home.count - 1).padding(.horizontal, 8)
                                Toggle(section.label, isOn: Binding(
                                    get: { !model.settings.hidden.contains(section) },
                                    set: { if $0 { model.settings.hidden.remove(section) } else { model.settings.hidden.insert(section) } }))
                                    .labelsHidden()
                            }
                            .labelStyle(.iconOnly).buttonStyle(.borderless)
                        }
                    } header: {
                        Text(t("Your Home screen", "Jouw startscherm", "Ton écran d'accueil"))
                    }
                    Section {
                        Button(t("Erase all my data", "Wis al mijn gegevens", "Effacer toutes mes données"), role: .destructive) { askingToErase = true }
                            .disabled(model.erasing)
                        Link(t("How the app handles your data", "Hoe de app met je gegevens omgaat", "Comment l'appli traite tes données"), destination: AppUpdate.privacy)
                    } header: {
                        Text(t("Your data", "Je gegevens", "Tes données"))
                    } footer: {
                        Text(t("Logging out of Toledo doesn't remove your timetable, exams, print credit and own notes from this phone. This button does.",
                               "Als je uitlogt bij Toledo, blijven je lessenrooster, examens, printkrediet en eigen notities op deze telefoon staan. Met deze knop wis je alles.",
                               "Quand tu te déconnectes de Toledo, ton horaire, tes examens, ton crédit d'impression et tes notes de cours restent sur ce téléphone. Ce bouton efface tout."))
                    }
                    Section {
                        if let update = model.update {
                            Link(t("Update to version \(update.version)", "Updaten naar versie \(update.version)", "Passer à la version \(update.version)"), destination: URL(string: AppUpdate.help)!)
                        }
                    } footer: {
                        Text(t("You have version \(AppUpdate.installedVersion).", "Je hebt versie \(AppUpdate.installedVersion).", "Tu as la version \(AppUpdate.installedVersion)."))
                    }
                }
            }
            .fullScreenCover(isPresented: $touring) { TourView { touring = false } }
            .alert(t("Erase everything?", "Alles wissen?", "Tout effacer ?"), isPresented: $askingToErase) {
                Button(t("Erase", "Wissen", "Effacer"), role: .destructive) { Task { await model.eraseEverything() } }
                Button(t("Cancel", "Annuleren", "Annuler"), role: .cancel) {}
            } message: {
                Text(t("This removes your logins, timetable, exams, own agenda items, notes, songs, scores and settings from this phone. You can't undo it. Nothing changes in Toledo or your Industria account.",
                       "Dit verwijdert je logins, lessenrooster, examens, eigen agenda-items, notities, liederen, scores en instellingen van deze telefoon. Je kunt het niet ongedaan maken. In Toledo en je Industria-account verandert er niets.",
                       "Cela supprime tes connexions, ton horaire, tes examens, tes propres éléments, tes notes de cours, chansons, scores et réglages de ce téléphone. C'est irréversible. Rien ne change dans Toledo ni dans ton compte Industria."))
            }
            .navigationTitle(agendaOnly ? t("Agenda settings", "Instellingen agenda", "Réglages de l'agenda") : t("Settings", "Instellingen", "Réglages")).navigationBarTitleDisplayMode(.inline)
            .toolbar { ToolbarItem(placement: .confirmationAction) { Button(t("Done", "Klaar", "OK")) { dismiss() } } }
        }
    }
}
