import PencilKit
import PhotosUI
import SwiftUI

/// Writing on a PDF from a course or on empty pages, on an iPad. The pens are Apple's own, see NoteEditor.
struct NoteView: View {
    let open: OpenNote
    let shelf: NoteShelf
    @Environment(\.dismiss) private var dismiss
    @Environment(\.scenePhase) private var phase
    @State private var editor: NoteEditor?

    var body: some View {
        Group {
            if let editor { NoteScreen(editor: editor) { editor.close(); dismiss() } } else { Color.page }
        }
        .onAppear { if editor == nil { editor = NoteEditor(open, shelf: shelf) } }
        .onChange(of: phase) { _, phase in if phase != .active { editor?.save() } }
    }
}

private struct NoteScreen: View {
    @Bindable var editor: NoteEditor
    let close: () -> Void
    @State private var overview = false
    @State private var renaming = false
    @State private var name = ""
    @State private var photo: PhotosPickerItem?
    @State private var shared: SharedFile?
    @State private var problem: String?
    @State private var deleting = false

    var body: some View {
        NavigationStack {
            VStack(spacing: 0) {
                if editor.newer != nil {
                    HStack {
                        Text(t("The file on Toledo has changed. Your notes stay on their page.", "Het bestand op Toledo is veranderd. Je notities blijven op hun pagina staan.", "Le fichier sur Toledo a changé. Tes notes restent sur leur page."))
                        Spacer()
                        Button(t("Use the new file", "Nieuw bestand gebruiken", "Utiliser le nouveau fichier")) { editor.useNewer() }
                    }
                    .font(.subheadline).padding(.horizontal, 20).padding(.vertical, 10).background(Color.accentColor.opacity(0.12))
                }
                if editor.failed {
                    Text(t("Your last changes aren't saved. Make some space on your iPad.", "Je laatste wijzigingen zijn niet bewaard. Maak wat plaats vrij op je iPad.", "Tes dernières modifications ne sont pas enregistrées. Libère de l'espace sur ton iPad."))
                        .font(.subheadline).foregroundStyle(.red).padding(10)
                }
                NoteCanvas(editor: editor)
                    .background(Color(.systemGray5))
                    .overlay(alignment: .bottom) { if editor.arranging { ArrangeBar(editor: editor).padding(20) } }
            }
            .ignoresSafeArea(.keyboard)
            .ignoresSafeArea(.container, edges: .bottom)
            .navigationTitle(editor.note.title).navigationBarTitleDisplayMode(.inline)
            .toolbarBackground(.visible, for: .navigationBar)
            .toolbar {
                ToolbarItemGroup(placement: .topBarLeading) {
                    Button(t("Done", "Klaar", "Terminé"), action: close)
                    Button { name = editor.note.title; renaming = true } label: { Image(systemName: "character.cursor.ibeam") }
                        .accessibilityLabel(t("Rename", "Naam wijzigen", "Renommer"))
                    Button("\(editor.page + 1) / \(editor.note.pages.count)") { overview = true }.accessibilityIdentifier("page number")
                }
                ToolbarItemGroup(placement: .topBarTrailing) {
                    Button { editor.undo() } label: { Image(systemName: "arrow.uturn.backward") }
                        .disabled(!editor.canUndo).accessibilityLabel(t("Undo", "Ongedaan maken", "Annuler"))
                    Button { editor.redo() } label: { Image(systemName: "arrow.uturn.forward") }
                        .disabled(!editor.canRedo).accessibilityLabel(t("Redo", "Opnieuw", "Rétablir"))
                    Button { editor.arranging.toggle() } label: { Image(systemName: editor.arranging ? "pencil.tip.crop.circle" : "character.textbox") }
                        .accessibilityLabel(editor.arranging ? t("Write", "Schrijven", "Écrire") : t("Text and pictures", "Tekst en foto's", "Texte et images"))
                    PhotosPicker(selection: $photo, matching: .images) { Image(systemName: "photo.badge.plus") }
                        .accessibilityLabel(t("Add a picture", "Foto toevoegen", "Ajouter une image"))
                    pagesMenu
                    Button(action: share) { Image(systemName: "square.and.arrow.up") }.accessibilityLabel(t("Share as PDF", "Delen als PDF", "Partager en PDF"))
                }
            }
        }
        .onChange(of: photo) { _, chosen in
            guard let chosen else { return }
            photo = nil
            Task {
                let data = try? await chosen.loadTransferable(type: Data.self)
                guard let data, editor.add(data) else { problem = t("Couldn't add this picture", "Kon deze foto niet toevoegen", "Impossible d'ajouter cette image"); return }
            }
        }
        .sheet(item: $editor.typing) { item in TypingView(item: item) { editor.put($0) } }
        .sheet(isPresented: $overview) { PagesView(editor: editor) }
        .sheet(item: $shared) { file in ShareSheet(file: file.url) }
        .alert(t("Name of this note", "Naam van deze notitie", "Nom de cette note"), isPresented: $renaming) {
            TextField("", text: $name)
            Button("OK") { if !name.trimmingCharacters(in: .whitespaces).isEmpty { editor.rename(name.trimmingCharacters(in: .whitespaces)) } }
            Button(t("Cancel", "Annuleren", "Annuler"), role: .cancel) {}
        }
        .alert(t("Delete this page?", "Deze pagina verwijderen?", "Supprimer cette page ?"), isPresented: $deleting) {
            Button(t("Delete", "Verwijderen", "Supprimer"), role: .destructive) { editor.deletePage() }
            Button(t("Cancel", "Annuleren", "Annuler"), role: .cancel) {}
        } message: {
            Text(t("Everything you wrote on it goes too. You can't undo it.", "Alles wat je erop schreef, is dan ook weg. Je kunt het niet ongedaan maken.", "Tout ce que tu y as écrit disparaît aussi. C'est irréversible."))
        }
        .alert(problem ?? "", isPresented: Binding(get: { problem != nil }, set: { if !$0 { problem = nil } })) { Button("OK", role: .cancel) {} }
    }

    private var pagesMenu: some View {
        Menu {
            Section(t("Add an empty page", "Lege pagina toevoegen", "Ajouter une page vide")) {
                ForEach(Paper.allCases, id: \.self) { paper in Button(paper.label) { editor.addPage(paper) } }
            }
            Section(t("This page", "Deze pagina", "Cette page")) {
                if editor.note.pages[editor.page].pdf == nil {
                    Menu(t("Change the paper", "Papier veranderen", "Changer le papier")) {
                        ForEach(Paper.allCases, id: \.self) { paper in Button(paper.label) { editor.setPaper(paper) } }
                    }
                }
                Button(t("Clear this page", "Pagina leegmaken", "Vider cette page")) { editor.clearPage() }
                if editor.canDeletePage { Button(t("Delete", "Verwijderen", "Supprimer"), role: .destructive) { deleting = true } }
            }
        } label: { Image(systemName: "doc.badge.plus") }
            .accessibilityLabel(t("Pages", "Pagina's", "Pages"))
    }

    private func share() {
        Task {
            do { shared = SharedFile(url: try await editor.export()) } catch { problem = t("Couldn't make the PDF", "Kon de PDF niet maken", "Impossible de créer le PDF") }
        }
    }
}

private struct NoteCanvas: UIViewRepresentable {
    let editor: NoteEditor

    func makeUIView(context: Context) -> Holder { Holder(editor) }
    func updateUIView(_ view: Holder, context: Context) {}

    final class Holder: UIView {
        private let editor: NoteEditor

        init(_ editor: NoteEditor) {
            self.editor = editor
            super.init(frame: .zero)
            clipsToBounds = true
            addSubview(editor.canvas)
        }

        required init?(coder: NSCoder) { nil }

        override func layoutSubviews() {
            super.layoutSubviews()
            editor.layout(bounds.size)
        }

        override func didMoveToWindow() {
            super.didMoveToWindow()
            if window != nil { DispatchQueue.main.async { self.editor.start() } }
        }
    }
}

/// What can happen to the chosen text or picture.
private struct ArrangeBar: View {
    static let colors: [UInt32] = [0x111111, 0x2747A8, 0xD23850, 0x15803D, 0x9333EA]
    let editor: NoteEditor

    var body: some View {
        HStack(spacing: 18) {
            if let item = editor.selectedItem {
                if item.text != nil {
                    Button(t("Change text", "Tekst wijzigen", "Modifier le texte")) { editor.typing = item }
                    ForEach(Self.colors, id: \.self) { color in
                        Button { editor.restyle { $0.color = color } } label: {
                            Circle().fill(Color(hex: Int(color))).frame(width: 26, height: 26)
                                .overlay { if item.color == color { Circle().stroke(Color.accentColor, lineWidth: 3).padding(-4) } }
                        }
                        .accessibilityLabel(Self.name(color))
                    }
                    Button { editor.restyle { $0.size = max(10, $0.size - 4) } } label: { Image(systemName: "textformat.size.smaller") }.accessibilityLabel(t("Smaller", "Kleiner", "Plus petit"))
                    Button { editor.restyle { $0.size = min(90, $0.size + 4) } } label: { Image(systemName: "textformat.size.larger") }.accessibilityLabel(t("Larger", "Groter", "Plus grand"))
                } else {
                    Text(t("Drag to move, or drag the dot to resize.", "Sleep om te verplaatsen, of sleep het bolletje om de grootte te veranderen.", "Glisse pour déplacer, ou glisse le point pour redimensionner."))
                }
                Button(role: .destructive) { editor.deleteSelected() } label: { Image(systemName: "trash") }.accessibilityLabel(t("Delete", "Verwijderen", "Supprimer"))
            } else {
                Text(t("Tap the page to type. Tap text or a picture to change or move it.", "Tik op de pagina om te typen. Tik op tekst of een foto om die te veranderen of verplaatsen.", "Touche la page pour taper. Touche un texte ou une image pour les modifier ou déplacer."))
            }
        }
        .padding(.horizontal, 22).padding(.vertical, 14).background(.bar, in: Capsule()).shadow(radius: 6, y: 2)
    }

    static func name(_ color: UInt32) -> String {
        switch color {
        case 0x111111: return t("Black", "Zwart", "Noir")
        case 0x2747A8: return t("Blue", "Blauw", "Bleu")
        case 0xD23850: return t("Red", "Rood", "Rouge")
        case 0x15803D: return t("Green", "Groen", "Vert")
        default: return t("Purple", "Paars", "Violet")
        }
    }
}

private struct TypingView: View {
    @State var item: NoteItem
    let done: (NoteItem) -> Void
    @Environment(\.dismiss) private var dismiss
    @FocusState private var typing: Bool

    var body: some View {
        NavigationStack {
            TextEditor(text: Binding(get: { item.text ?? "" }, set: { item.text = $0 })).font(.title3).padding().focused($typing)
                .accessibilityIdentifier("note text")
                .navigationTitle(t("Type text", "Tekst typen", "Taper du texte")).navigationBarTitleDisplayMode(.inline)
                .toolbar {
                    ToolbarItem(placement: .cancellationAction) { Button(t("Cancel", "Annuleren", "Annuler")) { dismiss() } }
                    ToolbarItem(placement: .confirmationAction) { Button("OK") { done(item); dismiss() } }
                }
        }
        .presentationDetents([.medium, .large])
        .onAppear { typing = true }
    }
}

struct SharedFile: Identifiable {
    let url: URL
    var id: URL { url }
}

/// All pages, small, to go to one.
private struct PagesView: View {
    let editor: NoteEditor
    @Environment(\.dismiss) private var dismiss

    var body: some View {
        NavigationStack {
            ScrollView {
                LazyVGrid(columns: [GridItem(.adaptive(minimum: 150), spacing: 16)], spacing: 16) {
                    ForEach(Array(editor.note.pages.enumerated()), id: \.element.id) { index, page in
                        Button { dismiss(); editor.go(to: index) } label: { Thumbnail(editor: editor, index: index, page: page) }
                            .buttonStyle(.plain).accessibilityLabel(t("Page \(index + 1)", "Pagina \(index + 1)", "Page \(index + 1)"))
                    }
                }
                .padding(20)
            }
            .background(Color.page)
            .navigationTitle(t("Pages", "Pagina's", "Pages")).navigationBarTitleDisplayMode(.inline)
            .toolbar { ToolbarItem(placement: .confirmationAction) { Button(t("Close", "Sluiten", "Fermer")) { dismiss() } } }
        }
    }

    private struct Thumbnail: View {
        let editor: NoteEditor
        let index: Int
        let page: NotePage
        @State private var picture: UIImage?

        var body: some View {
            VStack(spacing: 6) {
                Color.white.aspectRatio(1 / page.ratio, contentMode: .fit)
                    .overlay { if let picture { Image(uiImage: picture).resizable() } }
                    .overlay { Rectangle().stroke(index == editor.page ? Color.accentColor : .gray.opacity(0.4), lineWidth: index == editor.page ? 3 : 1) }
                Text("\(index + 1)").font(.caption)
            }
            .task { picture = await editor.thumbnail(index) }
        }
    }
}

struct ShareSheet: UIViewControllerRepresentable {
    let file: URL
    func makeUIViewController(context: Context) -> UIActivityViewController { UIActivityViewController(activityItems: [file], applicationActivities: nil) }
    func updateUIViewController(_ controller: UIActivityViewController, context: Context) {}
}
