import SwiftUI
import UniformTypeIdentifiers

var notesName: String { t("My notes", "Mijn notities", "Mes notes de cours") }

/// All notes, or those of one course.
struct NotesView: View {
    @Environment(AppModel.self) private var model
    var course: String?
    @State private var explaining = false
    @State private var importing = false
    @State private var exporting = false
    @State private var shared: SharedFile?

    var body: some View {
        let notes = model.notes.all.filter { course == nil || $0.course == course }
        ScrollView {
            VStack(alignment: .leading, spacing: 12) {
                // Without an iPad there's no Pencil, but a backup can have brought notes here.
                HStack(spacing: 10) {
                    if NoteShelf.fits {
                        Button { model.newNote(course: course) } label: { Label(t("New note", "Nieuwe notitie", "Nouvelle note"), systemImage: "plus").foregroundStyle(Color(.systemBackground)) }.buttonStyle(.borderedProminent)
                        Button(t("Import", "Importeren", "Importer")) { explaining = true }.buttonStyle(.bordered)
                    }
                    if !notes.isEmpty {
                        Button { export() } label: { if exporting { ProgressView() } else { Text(t("Export as zip", "Exporteren als zip", "Exporter en zip")) } }.buttonStyle(.bordered).disabled(exporting)
                    }
                }
                .controlSize(.large)
                if notes.isEmpty { Text(t("No notes yet. A PDF from a course shows up here once you write on it.", "Nog geen notities. Een pdf van een vak komt hier te staan zodra je erop schrijft.", "Pas encore de notes. Un PDF d'un cours apparaît ici dès que tu écris dessus.")).foregroundStyle(.secondary) }
                LazyVGrid(columns: [GridItem(.adaptive(minimum: 300), spacing: 10)], spacing: 10) {
                    ForEach(notes) { NoteCard(note: $0, withCourse: course == nil) }
                }
            }
            .frame(maxWidth: .infinity, alignment: .leading).padding(20)
        }
        .background(Color.page)
        .alert(t("Import notes", "Notities importeren", "Importer des notes"), isPresented: $explaining) {
            Button(t("Choose PDF files", "Pdf's kiezen", "Choisir des PDF")) { importing = true }
            Button(t("Cancel", "Annuleren", "Annuler"), role: .cancel) {}
        } message: {
            Text(t("Save your notes as a PDF in the other app, such as Samsung Notes, Goodnotes or Apple Notes, and choose them here. You can write on the pages, but you can't erase what is already on them.",
                   "Bewaar je notities als pdf in de andere app, zoals Samsung Notes, Goodnotes of Apple Notities, en kies ze hier. Je kunt op de pagina's schrijven, maar wat er al op staat, kun je niet uitgommen.",
                   "Enregistre tes notes en PDF dans l'autre appli, comme Samsung Notes, Goodnotes ou Notes d'Apple, et choisis-les ici. Tu peux écrire sur les pages, mais pas effacer ce qui s'y trouve déjà."))
        }
        .sheet(item: $shared) { ShareSheet(file: $0.url) }
        .fileImporter(isPresented: $importing, allowedContentTypes: [.pdf], allowsMultipleSelection: true) { result in
            if case .success(let files) = result { model.addNotes(files, course: course) }
        }
    }

    private func export() {
        exporting = true
        let notes = model.notes.all, store = model.notes.store, course = course
        Task {
            do {
                let result = try await Task.detached { try await NoteExport.zip(notes, in: store, course: course) }.value
                shared = SharedFile(url: result.zip)
                if !result.missing.isEmpty { model.message = t("Not in the zip: \(result.missing.joined(separator: ", "))", "Niet in de zip: \(result.missing.joined(separator: ", "))", "Pas dans le zip : \(result.missing.joined(separator: ", "))") }
            } catch {
                model.message = t("Couldn't make the zip. Is your iPad full?", "Kon de zip niet maken. Is je iPad vol?", "Impossible de créer le zip. Ton iPad est-il plein ?")
            }
            exporting = false
        }
    }
}

private struct NoteCard: View {
    @Environment(AppModel.self) private var model
    let note: Note
    let withCourse: Bool
    @State private var renaming = false
    @State private var moving = false
    @State private var deleting = false
    @State private var name = ""

    var body: some View {
        HStack(spacing: 14) {
            Button { model.notes.shown = OpenNote(id: note.id, title: note.title, course: note.course) } label: {
                HStack(spacing: 14) {
                    Image(systemName: "pencil.and.scribble").foregroundStyle(Color.accentColor)
                    VStack(alignment: .leading, spacing: 2) {
                        Text(note.title).font(.headline).lineLimit(2)
                        Text([withCourse ? note.course : nil, note.changed.short].compactMap { $0 }.joined(separator: ", ")).font(.caption).foregroundStyle(.secondary)
                    }
                    .multilineTextAlignment(.leading).frame(maxWidth: .infinity, alignment: .leading)
                }
                .contentShape(Rectangle())
            }
            .buttonStyle(.plain)
            Menu {
                Button(t("Rename", "Naam wijzigen", "Renommer")) { name = note.title; renaming = true }
                if !model.courseNames.isEmpty { Button(t("Move to a course", "Naar een vak verplaatsen", "Déplacer vers un cours")) { moving = true } }
                Button(t("Delete", "Verwijderen", "Supprimer"), role: .destructive) { deleting = true }
            } label: { Image(systemName: "ellipsis.circle").font(.title3).padding(6) }
                .accessibilityLabel(t("More", "Meer", "Plus"))
        }
        .cardStyle()
        .alert(t("Name of this note", "Naam van deze notitie", "Nom de cette note"), isPresented: $renaming) {
            TextField("", text: $name)
            Button("OK") {
                let name = name.trimmingCharacters(in: .whitespaces)
                if !name.isEmpty { model.notes.change(note) { $0.title = name; $0.auto = false } }
            }
            Button(t("Cancel", "Annuleren", "Annuler"), role: .cancel) {}
        }
        .alert(t("Delete this note?", "Deze notitie verwijderen?", "Supprimer cette note ?"), isPresented: $deleting) {
            Button(t("Delete", "Verwijderen", "Supprimer"), role: .destructive) { model.notes.delete(note) }
            Button(t("Cancel", "Annuleren", "Annuler"), role: .cancel) {}
        } message: {
            Text(t("Everything you wrote on \"\(note.title)\" goes. You can't undo it. The file on Toledo stays.", "Alles wat je op \"\(note.title)\" schreef, is dan weg. Je kunt het niet ongedaan maken. Het bestand op Toledo blijft.", "Tout ce que tu as écrit sur « \(note.title) » disparaît. C'est irréversible. Le fichier sur Toledo reste."))
        }
        .sheet(isPresented: $moving) {
            NavigationStack {
                List {
                    ForEach(model.courseNames.filter { $0 != note.course }, id: \.self) { course in Button(course) { move(course) } }
                    if note.course != nil { Button(t("No course", "Geen vak", "Aucun cours")) { move(nil) } }
                }
                .navigationTitle(t("Move to a course", "Naar een vak verplaatsen", "Déplacer vers un cours")).navigationBarTitleDisplayMode(.inline)
                .toolbar { ToolbarItem(placement: .cancellationAction) { Button(t("Cancel", "Annuleren", "Annuler")) { moving = false } } }
            }
        }
    }

    private func move(_ course: String?) {
        moving = false
        model.notes.change(note) { $0.course = course }
    }
}
