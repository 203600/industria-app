import QuickLook
import SwiftUI

/// Shows a spinner, then the result or what went wrong.
struct Loaded<Value, Content: View>: View {
    let load: () async throws -> Value
    @ViewBuilder let content: (Value) -> Content
    @State private var result: Result<Value, Error>?
    @State private var attempt = 0

    var body: some View {
        Group {
            switch result {
            case nil: ProgressView().frame(maxWidth: .infinity).padding(30)
            case .success(let value): content(value)
            case .failure(let error):
                VStack(alignment: .leading, spacing: 10) {
                    Text(error is NotSignedIn ? t("Your Toledo login has ended. Go back and log in again.", "Je bent uitgelogd bij Toledo. Ga terug en log opnieuw in.", "Ta session Toledo est terminée. Retourne en arrière et reconnecte-toi.")
                         : error is SiteBusy ? t("The website is busy. Wait a minute and try again.", "De website is druk bezet. Wacht een minuut en probeer opnieuw.", "Le site est surchargé. Attends une minute et réessaie.")
                         : t("Couldn't load this. Check your connection and try again.", "Kon dit niet laden. Controleer je verbinding en probeer opnieuw.", "Chargement impossible. Vérifie ta connexion et réessaie.")).foregroundStyle(.secondary)
                    Button(t("Try again", "Opnieuw proberen", "Réessayer")) { result = nil; attempt += 1 }.buttonStyle(.bordered)
                }
            }
        }
        .task(id: attempt) {
            if case .success = result { return }
            do {
                result = .success(try await load())
            } catch {
                if !Task.isCancelled { result = .failure(error) }
            }
        }
    }
}

private struct CardList<Entry: Hashable, Row: View>: View {
    let entries: [Entry]
    let empty: String
    @ViewBuilder let row: (Entry) -> Row

    var body: some View {
        if entries.isEmpty { Text(empty).foregroundStyle(.secondary) }
        ForEach(entries, id: \.self) { row($0) }
    }
}

private struct ScreenBody<Content: View>: View {
    @ViewBuilder let content: Content
    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 10) { content }
                .frame(maxWidth: .infinity, alignment: .leading).padding(20)
        }
        .background(Color.page)
    }
}

struct CourseView: View {
    private enum Part: CaseIterable {
        case content, news, grades, notes

        var label: String {
            switch self {
            case .content: return t("Content", "Inhoud", "Contenu")
            case .news: return t("News", "Nieuws", "Annonces")
            case .grades: return t("Grades", "Punten", "Notes")
            case .notes: return notesName
            }
        }
    }

    @Environment(AppModel.self) private var model
    let course: Course
    @Binding var page: WebPage?
    @State private var part = Part.content
    @State private var message: String?
    @State private var deleting = false
    @Environment(\.dismiss) private var dismiss

    private var hasNotes: Bool { NoteShelf.fits || model.notes.all.contains { $0.course == course.name } }

    var body: some View {
        let archive = Archive.has(course.id), old = model.toledo.old.contains(course)
        VStack(alignment: archive ? .leading : .center, spacing: 0) {
            // The archive only has files.
            if archive {
                note(t("From Toledo's temporary archive. The files can be up to 4 weeks old.", "Uit het tijdelijke archief van Toledo. De bestanden kunnen tot 4 weken oud zijn.", "Des archives temporaires de Toledo. Les fichiers peuvent dater de 4 semaines."))
                Button {
                    Task { message = await model.toledo.save(course) }
                } label: {
                    if let saving = model.toledo.saving, saving.course == course.id {
                        Text(t("Saving files: \(saving.files)", "Bestanden bewaren: \(saving.files)", "Fichiers enregistrés : \(saving.files)"))
                    } else {
                        Text(t("Save all files of this course", "Alle bestanden van dit vak bewaren", "Enregistrer tous les fichiers de ce cours"))
                    }
                }
                .disabled(model.toledo.saving != nil).padding(.horizontal, 20).padding(.vertical, 6)
            }
            if !archive || hasNotes {
                Picker(t("Part of the course", "Deel van het vak", "Partie du cours"), selection: $part) { ForEach(Part.allCases.filter { $0 == .notes ? hasNotes : !archive || $0 == .content }, id: \.self) { Text($0.label) } }
                    .pickerStyle(.segmented).padding(.horizontal, 20).padding(.vertical, 8)
                if old {
                    HStack {
                        note(t("This course is no longer on your Toledo. These are the files and answers that your phone kept.", "Dit vak staat niet meer op je Toledo. Dit zijn de bestanden en gegevens die je telefoon bewaarde.", "Ce cours n'est plus sur ton Toledo. Voici les fichiers et réponses que ton téléphone a gardés."))
                        Spacer()
                        Button(role: .destructive) { deleting = true } label: { Image(systemName: "trash") }.accessibilityLabel(t("Delete this course", "Dit vak verwijderen", "Supprimer ce cours")).padding(.trailing, 20)
                    }
                } else if !archive, model.toledo.offline, let date = model.toledo.keptAt {
                    note(t("Kept on your phone on \(date.short)", "Op je telefoon bewaard op \(date.short)", "Gardé sur ton téléphone le \(date.short)"))
                }
            }
            switch part {
            case .content: ContentList(course: course, folder: nil, page: $page)
            case .news:
                ScreenBody {
                    Loaded { try await model.toledo.announcements(course) } content: {
                        CardList(entries: $0, empty: t("No announcements in this course.", "Geen aankondigingen in dit vak.", "Aucune annonce dans ce cours.")) {
                            AnnouncementCard(announcement: $0, showCourse: false)
                        }
                    }
                }
            case .notes: NotesView(course: course.name)
            case .grades:
                ScreenBody {
                    Loaded { try await model.toledo.grades(course) } content: {
                        CardList(entries: $0, empty: t("No grades in this course yet.", "Nog geen punten in dit vak.", "Pas encore de notes dans ce cours.")) { GradeRow(grade: $0) }
                    }
                }
            }
        }
        .background(Color.page)
        .alert(message ?? "", isPresented: Binding(get: { message != nil }, set: { if !$0 { message = nil } })) { Button("OK", role: .cancel) {} }
        .alert(t("Delete this course?", "Dit vak verwijderen?", "Supprimer ce cours ?"), isPresented: $deleting) {
            Button(t("Delete", "Verwijderen", "Supprimer"), role: .destructive) {
                dismiss()
                Task { await model.toledo.deleteOld(course) }
            }
            Button(t("Cancel", "Annuleren", "Annuler"), role: .cancel) {}
        } message: {
            Text(t("Its saved files go, and you can't download them again. Your own notes stay.", "De bewaarde bestanden zijn dan weg en je kunt ze niet opnieuw downloaden. Je eigen notities blijven.", "Ses fichiers enregistrés disparaissent, et tu ne peux plus les télécharger. Tes propres notes restent."))
        }
        .navigationTitle(course.name).navigationBarTitleDisplayMode(.inline)
    }

    private func note(_ text: String) -> some View {
        Text(text).font(.caption).foregroundStyle(.secondary).padding(.horizontal, 20).padding(.vertical, 4)
    }
}

/// The top level of a course, or the inside of a folder.
struct ContentList: View {
    @Environment(AppModel.self) private var model
    let course: Course
    let folder: ContentItem?
    @Binding var page: WebPage?

    var body: some View {
        ScreenBody {
            let recordings = folder?.kind == .recordings
            if recordings && !model.toledo.old.contains(course) {
                Button(t("Open this list on Toledo", "Deze lijst op Toledo openen", "Ouvrir cette liste sur Toledo")) { page = WebPage(Gallery.link(course.id)) }
            }
            Loaded { recordings ? try await model.toledo.recordings(course) : try await model.toledo.contents(course, folder) } content: {
                CardList(entries: $0, empty: recordings ? t("No recordings found here.", "Geen opnames gevonden.", "Aucun enregistrement trouvé.") : t("This folder is empty.", "Deze map is leeg.", "Ce dossier est vide.")) { item in
                    if let url = item.url.flatMap({ URL(string: $0) }), let recording = Archive.recording(url) {
                        RecordingCard(item: item, video: Video(url: url, name: item.title), recording: recording)
                    } else {
                        ContentCard(course: course, item: item, folder: folder, page: $page)
                    }
                }
            }
        }
    }
}

private struct RecordingCard: View {
    let item: ContentItem
    let video: Video
    let recording: String
    @State private var playing: Video?

    var body: some View {
        Button { playing = video } label: {
            HStack(spacing: 14) {
                Color.accentColor.aspectRatio(16 / 9, contentMode: .fit).frame(width: 136)
                    .overlay { AsyncImage(url: Gallery.picture(recording)) { $0.resizable().scaledToFill() } placeholder: { Color.clear } }
                    .overlay { Image(systemName: "play.fill").foregroundStyle(.white).padding(10).background(.black.opacity(0.55), in: Circle()) }
                    .overlay(alignment: .bottomTrailing) {
                        if let length = item.length {
                            Text(length).font(.caption2.weight(.medium)).foregroundStyle(.white).padding(.horizontal, 5).padding(.vertical, 1)
                                .background(.black.opacity(0.7), in: RoundedRectangle(cornerRadius: 4)).padding(6)
                        }
                    }
                    .clipShape(RoundedRectangle(cornerRadius: 12))
                VStack(alignment: .leading, spacing: 4) {
                    Text(item.title).font(.headline).lineLimit(3)
                    if !item.html.isEmpty { TeacherContent(html: item.html).font(.subheadline).foregroundStyle(.secondary) }
                }
                .multilineTextAlignment(.leading).frame(maxWidth: .infinity, alignment: .leading)
            }
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain).cardStyle()
        .accessibilityLabel([item.title, item.length].compactMap { $0 }.joined(separator: ", "))
        .fullScreenCover(item: $playing) { VideoView(video: $0) }
    }
}

private struct ContentCard: View {
    /// The child that holds the text of an Ultra page.
    private static let pageBody = "ultraDocumentBody"

    @Environment(AppModel.self) private var model
    @Environment(\.openURL) private var openURL
    let course: Course
    let item: ContentItem
    let folder: ContentItem?
    @Binding var page: WebPage?
    @State private var open: Bool
    @State private var file: URL?
    @State private var opening: String?
    @State private var problem = false
    @State private var video: Video?

    init(course: Course, item: ContentItem, folder: ContentItem?, page: Binding<WebPage?>) {
        self.course = course
        self.item = item
        self.folder = folder
        _page = page
        _open = State(initialValue: item.title == Self.pageBody)
    }

    private var isBody: Bool { item.title == Self.pageBody }
    /// The text of an Ultra page is stored inside the page.
    private var pageInToledo: String { Archive.has(course.id) ? Archive.link(course.id) : Toledo.pageURL(course.id, isBody ? folder?.id ?? item.id : item.id) }
    private var expands: Bool { item.kind == .document || item.kind == .file }

    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            if item.title != Self.pageBody {
                if item.kind == .folder || item.kind == .recordings {
                    NavigationLink(value: ToledoRoute.folder(course, item)) { title }.buttonStyle(.plain)
                } else {
                    Button(action: tap) { title }.buttonStyle(.plain)
                }
            }
            if !item.html.isEmpty && (open || !expands) { TeacherContent(html: item.html, page: pageInToledo) }
            if open && expands {
                Loaded { try await model.toledo.attachments(course, item) } content: { files in
                    ForEach(files) { attachment in
                        FileRow(name: opening == attachment.id ? t("Opening…", "Openen…", "Ouverture…") : attachment.name) { download(attachment) }
                        .disabled(opening != nil)
                    }
                    if isBody || files.isEmpty && item.html.isEmpty {
                        Button(t("Open this in Toledo", "Open dit in Toledo", "Ouvrir dans Toledo")) { page = WebPage(pageInToledo) }
                    }
                }
            }
        }
        .cardStyle()
        .quickLookPreview($file)
        .fullScreenCover(item: $video) { VideoView(video: $0) }
        .alert(t("Couldn't download this file", "Kon dit bestand niet downloaden", "Impossible de télécharger ce fichier"), isPresented: $problem) { Button("OK", role: .cancel) {} }
    }

    private var title: some View {
        Label(item.title, systemImage: item.kind.icon).font(.headline).multilineTextAlignment(.leading)
            .frame(maxWidth: .infinity, alignment: .leading).contentShape(Rectangle())
    }

    private func tap() {
        if expands {
            withAnimation { open.toggle() }
        } else if item.kind == .link, let url = item.url.flatMap({ URL(string: $0) }) {
            openURL(url)
        } else {
            // Tests, assignments and discussions need Toledo itself.
            page = WebPage(Toledo.courseURL(course.id))
        }
    }

    private func download(_ attachment: Attachment) {
        guard let url = model.toledo.link(attachment, course, item) else { return }
        opening = attachment.id
        Task {
            do {
                let found = try await model.toledo.download(url, name: attachment.name, course: course)
                if !model.notes.open(found, link: url.absoluteString, course: course.name) { file = found }
            } catch let found as IsVideo {
                video = Video(url: url, name: found.name)
            } catch is NotSignedIn {
                page = WebPage(Archive.has(course.id) ? Archive.login : Toledo.login)
            } catch {
                problem = true
            }
            opening = nil
        }
    }
}

private extension ContentKind {
    var icon: String {
        switch self {
        case .folder: return "folder.fill"
        case .document: return "doc.text.fill"
        case .file: return "paperclip"
        case .link: return "link"
        case .task: return "checklist"
        case .recordings: return "play.rectangle.on.rectangle.fill"
        case .other: return "puzzlepiece.fill"
        }
    }
}

private struct GradeRow: View {
    let grade: Grade

    var body: some View {
        HStack {
            VStack(alignment: .leading, spacing: 2) {
                Text(grade.title).font(.headline)
                if let due = grade.due { Text(t("Due \(due.short)", "In te dienen op \(due.short)", "À remettre pour le \(due.short)")).font(.caption).foregroundStyle(.secondary) }
            }
            Spacer()
            if let score = grade.score {
                Text(score).font(.headline).foregroundStyle(Color.accentColor)
            } else {
                Text(t("No grade yet", "Nog geen punt", "Pas encore de note")).font(.caption).foregroundStyle(.secondary)
            }
        }
        .cardStyle()
        .accessibilityElement(children: .combine)
    }
}
