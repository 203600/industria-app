import QuickLook
import SwiftUI

/// The screens inside the Toledo tab.
enum ToledoRoute: Hashable {
    case course(Course)
    case folder(Course, ContentItem)
    case alma, libraries, printing, room, exams, notes
    /// A course that only the student's own notes remember.
    case oldNotes(String)
}

struct ToledoView: View {
    @Environment(AppModel.self) private var model
    @Binding var path: [ToledoRoute]
    @State private var page: WebPage?
    @State private var file: URL?
    @State private var problem = false
    @State private var video: Video?
    @State private var query = ""
    @State private var allUpdates = false
    @State private var showOld = false

    private var toledo: ToledoModel { model.toledo }

    var body: some View {
        NavigationStack(path: $path) {
            overview
                .toolbar(.hidden, for: .navigationBar)
                .navigationDestination(for: ToledoRoute.self) { route in
                    switch route {
                    case .course(let course): CourseView(course: course, page: $page)
                    case .folder(let course, let folder):
                        ContentList(course: course, folder: folder, page: $page)
                            .navigationTitle(folder.title).navigationBarTitleDisplayMode(.inline)
                    case .alma: AlmaView()
                    case .libraries: LibrariesView()
                    case .printing: PrintView().navigationBarTitleDisplayMode(.inline)
                    case .room: RoomView()
                    case .exams: ExamsView(page: $page)
                    case .notes: NotesView().navigationTitle(notesName).navigationBarTitleDisplayMode(.inline)
                    case .oldNotes(let course): NotesView(course: course).navigationTitle(course).navigationBarTitleDisplayMode(.inline)
                    }
                }
        }
        // Links in a teacher's text: a Toledo file is downloaded, a web page opens in the app.
        .environment(\.openURL, OpenURLAction { url in
            if Toledo.isFile(url) {
                let course = openCourse, name = toledo.linkCourse ?? course?.name
                toledo.linkCourse = nil
                Task {
                    do {
                        let found = try await toledo.download(url, course: course)
                        if !model.notes.open(found, link: url.absoluteString, course: name) { file = found }
                    } catch let found as IsVideo {
                        video = Video(url: url, name: found.name)
                    } catch {
                        problem = true
                    }
                }
                return .handled
            }
            if Archive.recording(url) != nil {
                video = Video(url: url, name: Gallery.untitled)
                return .handled
            }
            guard url.scheme == "https" || url.scheme == "http" else { return .systemAction }
            page = WebPage(url: url)
            return .handled
        })
        .task { await toledo.check() }
        .quickLookPreview($file)
        .fullScreenCover(item: $video) { VideoView(video: $0) }
        .alert(t("Couldn't download this file", "Kon dit bestand niet downloaden", "Impossible de télécharger ce fichier"), isPresented: $problem) { Button("OK", role: .cancel) {} }
        .opens($page)
    }

    /// The course on the screen.
    private var openCourse: Course? {
        for route in path.reversed() {
            switch route {
            case .course(let course), .folder(let course, _): return course
            default: continue
            }
        }
        return nil
    }

    /// Old courses that the app has no files of, only notes.
    private var onlyNotes: [String] { Set(model.notes.all.compactMap(\.course)).subtracting(toledo.every.map(\.name)).sorted() }

    @ViewBuilder private var oldList: some View {
        if toledo.old.isEmpty && onlyNotes.isEmpty { Text(t("When a course leaves your Toledo, it stays here with your saved files and notes.", "Als een vak van je Toledo verdwijnt, blijft het hier staan met je bewaarde bestanden en notities.", "Quand un cours quitte ton Toledo, il reste ici avec tes fichiers et notes enregistrés.")).foregroundStyle(.secondary) }
        ForEach(toledo.old) { course in
            Button { path.append(.course(course)) } label: { courseLabel(course) }.buttonStyle(.plain)
        }
        ForEach(onlyNotes, id: \.self) { name in
            Button { path.append(.oldNotes(name)) } label: { courseLabel(Course(id: name, name: name, code: "", community: false, lastOpened: nil)) }.buttonStyle(.plain)
        }
    }

    private var overview: some View {
        let deadlines = Array(toledo.calendar.filter { $0.end > model.now }.prefix(5))
        let words = query.trimmingCharacters(in: .whitespaces)
        let courses = toledo.courses.filter {
            words.isEmpty || $0.name.localizedCaseInsensitiveContains(words) || $0.code.localizedCaseInsensitiveContains(words)
        }
        return Page(title: "Toledo", subtitle: "") {
            if !toledo.signedIn && !(toledo.known && toledo.loading) { loginCard }
            HStack(spacing: 10) {
                Tile(label: t("Alma menu", "Alma-menu", "Menu Alma"), icon: "fork.knife") { path.append(.alma) }
                Tile(label: "Mail", icon: "envelope.fill", badge: toledo.portal?.unreadMail ?? 0) { openMail($page) }
                Tile(label: "KU Loket", icon: "person.text.rectangle.fill") { page = WebPage(Links.kuLoket) }
            }
            HStack(spacing: 10) {
                Tile(label: t("Libraries", "Bibliotheken", "Bibliothèques"), icon: "books.vertical.fill") { path.append(.libraries) }
                Tile(label: t("Print", "Printen", "Imprimer"), icon: "printer.fill") { path.append(.printing) }
                Tile(label: t("Find a room", "Zoek een lokaal", "Trouver un local"), icon: "mappin.and.ellipse") { path.append(.room) }
            }
            Button { path.append(.exams) } label: {
                HStack(spacing: 12) {
                    Image(systemName: "pencil.line").font(.title3).foregroundStyle(Color.accentColor)
                    VStack(alignment: .leading, spacing: 2) {
                        Text(t("Exams", "Examens", "Examens")).font(.headline)
                        Text(model.exams.first.map { "\($0.title), \($0.countdown(model.today))" } ?? t("Your schedule and a countdown", "Je rooster en hoelang je nog hebt", "Ton horaire et un compte à rebours"))
                    }
                }
                .multilineTextAlignment(.leading).cardStyle()
            }
            .buttonStyle(.plain)
            if NoteShelf.fits || !model.notes.all.isEmpty {
                Button { path.append(.notes) } label: {
                    HStack(spacing: 12) {
                        Image(systemName: "pencil.and.scribble").font(.title3).foregroundStyle(Color.accentColor)
                        VStack(alignment: .leading, spacing: 2) {
                            Text(notesName).font(.headline)
                            Text(t("Write on your slides or on empty pages", "Schrijf op je slides of op lege pagina's", "Écris sur tes slides ou sur des pages vides"))
                        }
                    }
                    .multilineTextAlignment(.leading).cardStyle()
                }
                .buttonStyle(.plain)
            }
            if !toledo.archived.isEmpty {
                SectionTitle(t("Toledo archive", "Toledo-archief", "Archives de Toledo"))
                Text(t("The files and lesson recordings of your courses. KU Leuven offers these while Toledo is down, and asks to only open what you need now. Files can be up to 4 weeks old.", "De bestanden en lesopnames van je vakken. KU Leuven biedt ze aan zolang Toledo plat ligt, en vraagt om enkel te openen wat je nu nodig hebt. Bestanden kunnen tot 4 weken oud zijn.", "Les fichiers et enregistrements de tes cours. KU Leuven les propose tant que Toledo est en panne, et demande de n'ouvrir que ce qu'il te faut maintenant. Les fichiers peuvent dater de 4 semaines.")).foregroundStyle(.secondary)
                ForEach(toledo.archived) { course in
                    Button { path.append(.course(course)) } label: { courseLabel(course) }.buttonStyle(.plain)
                }
                Button(t("Log in to the archive again", "Log opnieuw in bij het archief", "Se reconnecter aux archives")) { page = WebPage(Archive.login) }
            }
            if toledo.known {
                if toledo.signedIn && toledo.failed { Text(toledo.down ? downTitle + ". " + downText : t("Couldn't refresh Toledo. Pull down to try again.", "Kon Toledo niet vernieuwen. Trek omlaag om opnieuw te proberen.", "Impossible d'actualiser Toledo. Tire vers le bas pour réessayer.")).foregroundStyle(.secondary) }
                SectionTitle("Deadlines")
                if toledo.calendarFailed {
                    Text(t("Couldn't get your deadlines from Toledo. Pull down to try again.", "Kon je deadlines niet ophalen uit Toledo. Trek omlaag om opnieuw te proberen.", "Impossible de récupérer tes échéances de Toledo. Tire vers le bas pour réessayer.")).foregroundStyle(.secondary)
                } else if deadlines.isEmpty { Text(t("Nothing due in the coming weeks.", "De komende weken hoef je niets in te dienen.", "Rien à remettre dans les prochaines semaines.")).foregroundStyle(.secondary) }
                ForEach(Array(deadlines.enumerated()), id: \.element.id) { index, entry in
                    if index == 0 || entry.start.daysAfter(deadlines[index - 1].start) != 0 {
                        Text(entry.start.relative(to: model.today)).font(.subheadline).foregroundStyle(.secondary)
                    }
                    DayRow(item: .entry(entry), day: entry.start)
                }
                if toledo.portal != nil { updateList }
                SectionTitle(t("Courses", "Vakken", "Cours"))
                Picker(t("Courses", "Vakken", "Cours"), selection: $showOld) {
                    Text(t("Current", "Huidige", "Actuels")).tag(false)
                    Text(t("Old", "Oude", "Anciens")).tag(true)
                }
                .pickerStyle(.segmented)
                if showOld {
                    oldList
                } else {
                    if toledo.courses.count > 6 {
                        TextField(t("Search courses", "Zoek vakken", "Chercher un cours"), text: $query).textFieldStyle(.roundedBorder).autocorrectionDisabled()
                    }
                    if courses.isEmpty && !toledo.loading { Text(t("No courses found.", "Geen vakken gevonden.", "Aucun cours trouvé.")).foregroundStyle(.secondary) }
                    ForEach(courses) { course in
                        Button { path.append(.course(course)) } label: { courseLabel(course) }.buttonStyle(.plain)
                    }
                }
                if !toledo.news.isEmpty {
                    SectionTitle(t("Announcements", "Aankondigingen", "Annonces"))
                    ForEach(toledo.news, id: \.self) { AnnouncementCard(announcement: $0, showCourse: true) }
                }
            }
            if !toledo.known, toledo.archived.isEmpty, let portal = toledo.portal {
                updateList
                SectionTitle(t("Courses", "Vakken", "Cours"))
                // Its files are in the archive, which has its own login.
                ForEach(portal.courses) { course in
                    if toledo.down { Button { page = WebPage(Archive.login) } label: { courseLabel(course) }.buttonStyle(.plain) } else { courseLabel(course) }
                }
            }
            SectionTitle(t("Class timetable", "Lessenrooster", "Horaire de cours"))
            TimetableCard()
            if toledo.known || toledo.portal != nil || toledo.archive != nil { Button(t("Log out of Toledo", "Uitloggen bij Toledo", "Se déconnecter de Toledo")) { Task { await toledo.logOut() } }.padding(.top, 8) }
        }
        .refreshable { await toledo.refresh() }
    }

    private func courseLabel(_ course: Course) -> some View {
        Label(course.name, systemImage: course.community ? "person.3.fill" : "book.fill")
            .font(.headline).multilineTextAlignment(.leading).foregroundStyle(.white)
            .padding(16).frame(maxWidth: .infinity, alignment: .leading)
            .background(model.courseColors[course.name] ?? .navyBright, in: RoundedRectangle(cornerRadius: 18))
    }

    /// What is new according to the start page, which only gives titles.
    @ViewBuilder private var updateList: some View {
        let updates = toledo.updates
        SectionTitle(t("What's new on Toledo", "Nieuw op Toledo", "Nouveautés sur Toledo"))
        if updates.isEmpty { Text(t("No updates right now.", "Geen updates op dit moment.", "Aucune nouveauté pour le moment.")).foregroundStyle(.secondary) }
        ForEach(allUpdates ? updates : Array(updates.prefix(5))) { update in
            if let course = toledo.course(of: update) {
                Button { path.append(.course(course)) } label: { updateRow(update) }.buttonStyle(.plain)
            } else {
                updateRow(update)
            }
        }
        if !allUpdates && updates.count > 5 {
            Button(t("Show all \(updates.count)", "Alle \(updates.count) tonen", "Tout afficher (\(updates.count))")) { withAnimation { allUpdates = true } }
        }
    }

    private func updateRow(_ update: ToledoUpdate) -> some View {
        VStack(alignment: .leading, spacing: 4) {
            Text(update.title).font(.headline)
            Text([update.kind.label, update.course.isEmpty ? nil : update.course, update.posted?.short].compactMap { $0 }.joined(separator: " · "))
                .font(.caption).foregroundStyle(.secondary)
        }
        .multilineTextAlignment(.leading).cardStyle()
        .overlay(alignment: .leading) {
            if let color = model.courseColors[update.course] { Capsule().fill(color).frame(width: 5).padding(.vertical, 12) }
        }
    }

    private var downTitle: String { t("Your courses can't be reached right now", "Je vakken zijn even niet bereikbaar", "Tes cours sont inaccessibles pour le moment") }
    private var downText: String { t("The part of Toledo with your courses isn't answering. Its start page, with your updates, may still work.", "Het deel van Toledo met je vakken antwoordt niet. De startpagina met je updates werkt misschien nog wel.", "La partie de Toledo avec tes cours ne répond pas. Sa page d'accueil, avec tes nouveautés, fonctionne peut-être encore.") }

    private var loginText: String {
        if !toledo.archived.isEmpty { return t("Below are your files, from KU Leuven's temporary archive.", "Hieronder staan je bestanden, uit het tijdelijke archief van KU Leuven.", "Voici tes fichiers, des archives temporaires de KU Leuven.") }
        if toledo.known, let date = toledo.keptAt {
            return t("What you opened before is still here, as it was on \(date.short).", "Wat je eerder opende, staat hier nog, zoals op \(date.short).", "Ce que tu as déjà ouvert est encore là, tel que le \(date.short).")
        }
        if toledo.down && toledo.portal != nil {
            return t("Below are your courses and what's new, from Toledo's start page. Tap a course to log in to the temporary archive with your files.", "Hieronder staan je vakken en wat er nieuw is, van de startpagina van Toledo. Tik op een vak om in te loggen bij het tijdelijke archief met je bestanden.", "Voici tes cours et les nouveautés, depuis la page d'accueil de Toledo. Touche un cours pour te connecter aux archives temporaires avec tes fichiers.")
        }
        if toledo.down { return downText }
        if toledo.failed {
            return t("Couldn't reach Toledo. Check your connection and try again.", "Kon Toledo niet bereiken. Controleer je verbinding en probeer opnieuw.", "Impossible de joindre Toledo. Vérifie ta connexion et réessaie.")
        }
        return t("See your courses, files, announcements, grades and deadlines here. You log in on KU Leuven's own page.", "Zie hier je vakken, bestanden, aankondigingen, punten en deadlines. Je logt in op de pagina van KU Leuven zelf.", "Vois ici tes cours, fichiers, annonces, notes et échéances. Tu te connectes sur la page de KU Leuven même.")
    }

    private func loginButton(_ color: Color) -> some View {
        Button { if toledo.failed { Task { await toledo.refresh() } } else { page = WebPage(Toledo.login) } } label: {
            Group {
                if toledo.loading { ProgressView() } else { Text(toledo.failed ? t("Try again", "Opnieuw proberen", "Réessayer") : t("Log in with KU Leuven", "Inloggen met KU Leuven", "Se connecter avec KU Leuven")) }
            }
            .frame(maxWidth: .infinity).foregroundStyle(color)
        }
        .controlSize(.large).disabled(toledo.loading)
    }

    private var loginCard: some View {
        let archive = toledo.down && toledo.archive == nil
        return VStack(alignment: .leading, spacing: 10) {
            Text(toledo.down ? downTitle : toledo.known && toledo.failed ? t("Toledo can't be reached", "Toledo is niet bereikbaar", "Toledo est inaccessible") : toledo.expired ? t("Log in to Toledo again", "Log opnieuw in bij Toledo", "Reconnecte-toi à Toledo") : t("Log in to Toledo", "Log in bij Toledo", "Connecte-toi à Toledo")).font(.headline)
            Text(loginText)
            if archive { Button { page = WebPage(Archive.login) } label: { Text(t("Open my files in the Toledo archive", "Open mijn bestanden in het Toledo-archief", "Ouvrir mes fichiers dans les archives")).frame(maxWidth: .infinity).foregroundStyle(Color(.systemBackground)) }.buttonStyle(.borderedProminent).controlSize(.large) }
            // The login on this phone may still be fine when only the connection failed.
            if archive { loginButton(.accentColor).buttonStyle(.bordered) } else { loginButton(Color(.systemBackground)).buttonStyle(.borderedProminent) }
            if toledo.down && toledo.portal == nil { Button { page = WebPage(Toledo.portalLogin) } label: { Text(t("Show my courses and updates", "Toon mijn vakken en updates", "Afficher mes cours et nouveautés")).frame(maxWidth: .infinity) }.buttonStyle(.bordered).controlSize(.large) }
            if toledo.down { Button { page = WebPage(Toledo.portal) } label: { Text(t("Open Toledo's start page", "Startpagina van Toledo openen", "Ouvrir la page d'accueil de Toledo")).frame(maxWidth: .infinity) }.buttonStyle(.bordered).controlSize(.large) }
            if toledo.failed && toledo.portal == nil { Button(t("Log in with KU Leuven", "Inloggen met KU Leuven", "Se connecter avec KU Leuven")) { page = WebPage(Toledo.login) }.frame(maxWidth: .infinity) }
        }
        .cardStyle()
    }
}

/// Opens the Outlook app, or the student mail website when it isn't installed.
@MainActor
func openMail(_ page: Binding<WebPage?>) {
    UIApplication.shared.open(URL(string: "ms-outlook://")!) { opened in
        if !opened { page.wrappedValue = WebPage(Links.mail) }
    }
}

struct AnnouncementCard: View {
    @Environment(AppModel.self) private var model
    @Environment(\.openURL) private var openURL
    let announcement: Announcement
    let showCourse: Bool
    @State private var open = false

    var body: some View {
        VStack(alignment: .leading, spacing: 4) {
            Button { withAnimation { open.toggle() } } label: {
                VStack(alignment: .leading, spacing: 4) {
                    Text(announcement.title).font(.headline).multilineTextAlignment(.leading)
                    Text([showCourse ? announcement.course : nil, announcement.posted?.short].compactMap { $0 }.joined(separator: " · "))
                        .font(.caption).foregroundStyle(.secondary)
                }
                .frame(maxWidth: .infinity, alignment: .leading).contentShape(Rectangle())
            }
            .buttonStyle(.plain)
            if open {
                TeacherContent(html: announcement.html).padding(.top, 8)
                    .environment(\.openURL, OpenURLAction { url in
                        // So that notes on a file end up in its course.
                        model.toledo.linkCourse = announcement.course
                        openURL(url)
                        return .handled
                    })
            }
        }
        .cardStyle()
        .overlay(alignment: .leading) {
            if showCourse, let color = model.courseColors[announcement.course] {
                Capsule().fill(color).frame(width: 5).padding(.vertical, 12)
            }
        }
    }
}

private struct TimetableCard: View {
    @Environment(AppModel.self) private var model
    @State private var open = false
    @State private var link = ""
    @State private var page: WebPage?

    private var loading: Bool { !model.hasTimetable && (model.timetableImport == .loading || model.connecting == .timetable) }

    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            HStack {
                Text(model.hasTimetable ? t("In your agenda", "In je agenda", "Dans ton agenda") : loading ? t("Loading from KU Loket…", "Laden uit KU Loket…", "Chargement depuis KU Loket…") : t("Not in your agenda yet", "Nog niet in je agenda", "Pas encore dans ton agenda")).font(.headline)
                Spacer()
                if model.hasTimetable { Button(t("Remove", "Verwijderen", "Retirer"), role: .destructive) { model.disconnect(.timetable) } }
                if loading { ProgressView() }
            }
            if !model.hasTimetable && !loading {
                if model.timetableImport == .noLink {
                    Text(t("KU Loket has no calendar for you yet. Turn on Agenda Sync there, then close the page.", "KU Loket heeft nog geen agenda voor jou. Zet daar Agenda Sync aan en sluit dan de pagina.", "KU Loket n'a pas encore d'agenda pour toi. Active Agenda Sync là-bas, puis ferme la page."))
                    main(t("Turn on in KU Loket", "Aanzetten in KU Loket", "Activer dans KU Loket"), KuLoket.agendaSync)
                } else {
                    if model.timetableImport == .failed { Text(t("KU Loket needs you to log in once more.", "Je moet nog eens inloggen bij KU Loket.", "Tu dois te connecter encore une fois à KU Loket.")) }
                    main(t("Load my timetable", "Mijn lessenrooster laden", "Charger mon horaire"), KuLoket.feed)
                }
                Button(open ? t("Close", "Sluiten", "Fermer") : t("Use a calendar link instead", "Gebruik een agendalink", "Utiliser un lien d'agenda")) { withAnimation { open.toggle() } }
            }
            if open && !model.hasTimetable {
                TextField(t("Calendar link", "Agendalink", "Lien d'agenda"), text: $link).textFieldStyle(.roundedBorder)
                    .keyboardType(.URL).textInputAutocapitalization(.never).autocorrectionDisabled()
                Text(t("The link stays on this phone. Anyone who has it can read your timetable, so don't share it.", "De link blijft op deze telefoon. Wie de link heeft, kan je rooster lezen, dus deel hem niet.", "Le lien reste sur ce téléphone. Toute personne qui l'a peut lire ton horaire, donc ne le partage pas."))
                    .font(.caption).foregroundStyle(.secondary)
                Button(t("Save link", "Link bewaren", "Enregistrer le lien")) {
                    Task {
                        await model.connect(.timetable, link)
                        if model.hasTimetable { link = ""; open = false }
                    }
                }
                .buttonStyle(.bordered).disabled(link.isEmpty || loading)
            }
        }
        .cardStyle()
        .opens($page)
    }

    private func main(_ label: String, _ link: String) -> some View {
        Button { page = WebPage(link) } label: {
            Text(label).frame(maxWidth: .infinity).foregroundStyle(Color(.systemBackground))
        }
        .buttonStyle(.borderedProminent).controlSize(.large)
    }
}
