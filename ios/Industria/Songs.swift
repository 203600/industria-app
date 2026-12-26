import SwiftUI

struct Song: Codable, Equatable, Hashable {
    let title: String
    let text: String
    /// Who wrote it and when. Nil for a song that the student added.
    var origin: String?
}

/// The songs that come with the app, in songs.json, which the Android app uses too. Only add songs there
/// that are no longer under copyright (the writer died more than 70 years ago or nobody knows who it was)
/// or whose owner gave permission, such as Industria for its own songs.
enum Songs {
    static let shipped: [Song] = Bundle.main.url(forResource: "songs", withExtension: "json")
        .flatMap { try? Data(contentsOf: $0) }.flatMap { try? JSONDecoder().decode([Song].self, from: $0) } ?? []
}

struct SongsView: View {
    @Environment(AppModel.self) private var model
    @Environment(\.openURL) private var openURL
    let open: (Song) -> Void
    @State private var query = ""
    @State private var adding = false
    @State private var allKringen = false

    var body: some View {
        let words = Search.plain(query)
        let songs = model.allSongs.filter { words.isEmpty || Search.plain($0.title).contains(words) || Search.plain($0.text).contains(words) }
        let kringen = words.isEmpty ? (allKringen ? KringSong.all : []) : KringSong.all.filter { Search.plain($0.title).contains(words) }
        ScrollView {
            VStack(alignment: .leading, spacing: 10) {
                TextField(t("Search a title or a line", "Zoek een titel of een regel", "Cherche un titre ou une ligne"), text: $query).textFieldStyle(.roundedBorder).autocorrectionDisabled()
                if words.isEmpty {
                    Button { allKringen.toggle() } label: {
                        Text(allKringen ? t("Show fewer", "Minder tonen", "Afficher moins") : t("Songs of other student associations", "Liederen van andere Leuvense kringen", "Chansons des autres cercles de Louvain")).frame(maxWidth: .infinity)
                    }
                    .buttonStyle(.bordered).controlSize(.large)
                }
                ForEach(kringen, id: \.kring) { song in
                    Button { openURL(URL(string: song.url)!) } label: {
                        VStack(alignment: .leading, spacing: 2) {
                            Text(song.title).font(.headline)
                            Text(t("Opens the page with the text", "Opent de pagina met de tekst", "Ouvre la page avec le texte")).font(.subheadline).foregroundStyle(.secondary)
                        }
                        .multilineTextAlignment(.leading).cardStyle()
                    }
                    .buttonStyle(.plain)
                }
                // Newer songs are still under copyright, so those stay on Rondgezang's own site.
                Button { openURL(URL(string: Links.rondgezang)!) } label: { Text(t("More songs on Rondgezang", "Meer liederen op Rondgezang", "Plus de chansons sur Rondgezang")).frame(maxWidth: .infinity) }.buttonStyle(.bordered).controlSize(.large)
                ForEach(songs, id: \.title) { song in
                    Button { open(song) } label: {
                        VStack(alignment: .leading, spacing: 2) {
                            Text(song.title).font(.headline)
                            Text(song.origin ?? t("Added by you", "Door jou toegevoegd", "Ajoutée par toi")).font(.subheadline).foregroundStyle(.secondary)
                        }
                        .multilineTextAlignment(.leading).cardStyle()
                    }
                    .buttonStyle(.plain)
                }
                if songs.isEmpty && kringen.isEmpty { Text(t("No song found.", "Geen lied gevonden.", "Aucune chanson trouvée.")).foregroundStyle(.secondary) }
                Button { adding = true } label: { Text(t("Add your own song", "Eigen lied toevoegen", "Ajouter ta chanson")).frame(maxWidth: .infinity) }.buttonStyle(.bordered).controlSize(.large)
                Text(t("Most of these texts come from Rondgezang. They are no longer under copyright, and Industria gave permission for its own songs. Songs that you add stay on this phone.", "De meeste teksten komen van Rondgezang. Er rust geen auteursrecht meer op, en Industria gaf toestemming voor de eigen liederen. Liederen die je toevoegt, blijven op deze telefoon.", "La plupart des textes viennent de Rondgezang. Ils ne sont plus protégés par le droit d'auteur, et Industria a donné son accord pour ses propres chansons. Les chansons que tu ajoutes restent sur ce téléphone."))
                    .font(.footnote).foregroundStyle(.secondary)
            }
            .frame(maxWidth: .infinity, alignment: .leading).padding(20)
        }
        .background(Color.page)
        .navigationTitle(t("Songbook", "Liederboek", "Chansonnier")).navigationBarTitleDisplayMode(.inline)
        .sheet(isPresented: $adding) { NewSong() }
    }
}

struct SongView: View {
    @Environment(AppModel.self) private var model
    @Environment(\.dismiss) private var dismiss
    let title: String

    var body: some View {
        ScrollView {
            if let song = model.allSongs.first(where: { $0.title == title }) {
                VStack(alignment: .leading, spacing: 20) {
                    if let origin = song.origin { Text(origin).font(.subheadline).foregroundStyle(.secondary) }
                    // Large, because a cantus is dark and loud.
                    Text(song.text).font(.title3).lineSpacing(6)
                    if model.songs.contains(song) {
                        Button(t("Delete this song", "Dit lied verwijderen", "Supprimer cette chanson"), role: .destructive) {
                            dismiss()
                            model.songs.removeAll { $0 == song }
                        }
                    }
                }
                .frame(maxWidth: .infinity, alignment: .leading).padding(20)
            }
        }
        .background(Color.page)
        .navigationTitle(title).navigationBarTitleDisplayMode(.inline)
    }
}

private struct NewSong: View {
    @Environment(AppModel.self) private var model
    @Environment(\.dismiss) private var dismiss
    @State private var title = ""
    @State private var text = ""

    var body: some View {
        let name = title.trimmingCharacters(in: .whitespaces), words = text.trimmingCharacters(in: .whitespacesAndNewlines)
        let taken = model.allSongs.contains { $0.title == name }
        NavigationStack {
            Form {
                Section {
                    TextField(t("Title", "Titel", "Titre"), text: $title)
                } footer: {
                    if taken { Text(t("There is already a song with this title.", "Er is al een lied met deze titel.", "Il y a déjà une chanson avec ce titre.")).foregroundStyle(.red) }
                }
                TextField(t("Text", "Tekst", "Texte"), text: $text, axis: .vertical).lineLimit(8...)
            }
            .navigationTitle(t("Add your own song", "Eigen lied toevoegen", "Ajouter ta chanson")).navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) { Button(t("Cancel", "Annuleren", "Annuler")) { dismiss() } }
                ToolbarItem(placement: .confirmationAction) {
                    Button(t("Save", "Bewaren", "Enregistrer")) {
                        model.songs.append(Song(title: name, text: words))
                        dismiss()
                    }
                    .disabled(name.isEmpty || words.isEmpty || taken)
                }
            }
        }
    }
}
