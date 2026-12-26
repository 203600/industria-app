import SwiftUI

/// Something that the search can find. `words` are looked through but not shown.
struct Findable {
    let title: String
    let detail: String
    var words = ""
    let open: () -> Void
}

/// Search.kt has the same rules.
enum Search {
    static func plain(_ text: String) -> String {
        text.folding(options: [.diacriticInsensitive, .caseInsensitive], locale: nil).trimmingCharacters(in: .whitespaces)
    }

    /// Everything that has all words of `query`, with titles that start with it first.
    static func find(_ query: String, _ all: [Findable], most: Int = 40) -> [Findable] {
        let asked = plain(query), words = asked.split(separator: " ")
        if words.isEmpty { return [] }
        var found: [[Findable]] = [[], [], []]
        for item in all {
            let title = plain(item.title), text = plain("\(item.title) \(item.detail) \(item.words)")
            guard words.allSatisfy({ text.contains($0) }) else { continue }
            found[title.hasPrefix(asked) ? 0 : words.allSatisfy { title.contains($0) } ? 1 : 2].append(item)
        }
        return Array(found.joined().prefix(most))
    }
}

struct SearchView: View {
    @Environment(\.dismiss) private var dismiss
    let all: [Findable]
    /// Gets the chosen result, to open once this sheet is gone.
    let onChoose: (Findable) -> Void
    @State private var query = ""
    @FocusState private var typing: Bool

    var body: some View {
        let found = Search.find(query, all)
        NavigationStack {
            ScrollView {
                LazyVStack(alignment: .leading, spacing: 8) {
                    if found.isEmpty, !query.trimmingCharacters(in: .whitespaces).isEmpty { Text(t("Nothing found.", "Niets gevonden.", "Rien trouvé.")).foregroundStyle(.secondary) }
                    ForEach(Array(found.enumerated()), id: \.offset) { _, item in
                        Button { onChoose(item); dismiss() } label: {
                            VStack(alignment: .leading, spacing: 2) {
                                Text(item.title).font(.headline).lineLimit(2)
                                if !item.detail.isEmpty { Text(item.detail).font(.subheadline).foregroundStyle(.secondary).lineLimit(1) }
                            }
                            .multilineTextAlignment(.leading).cardStyle()
                        }
                        .buttonStyle(.plain)
                    }
                }
                .padding(20)
            }
            .safeAreaInset(edge: .top) {
                TextField(t("Courses, activities, classes, rooms…", "Vakken, activiteiten, lessen, lokalen…", "Cours, activités, horaires, locaux…"), text: $query)
                    .textFieldStyle(.roundedBorder).autocorrectionDisabled().focused($typing)
                    .padding(.horizontal, 20).padding(.vertical, 8).background(Color.page)
            }
            .background(Color.page)
            .navigationTitle(t("Search", "Zoeken", "Rechercher")).navigationBarTitleDisplayMode(.inline)
            .toolbar { ToolbarItem(placement: .cancellationAction) { Button(t("Close", "Sluiten", "Fermer")) { dismiss() } } }
            .onAppear { typing = true }
        }
    }
}
