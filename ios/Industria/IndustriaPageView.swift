import SwiftUI

/// A page of industria.be, laid out as part of the app.
struct IndustriaPageView: View {
    let slug: String

    var body: some View {
        ScrollView {
            Loaded { try await IndustriaPages.page(slug) } content: { PageContent(page: $0) }
                .frame(maxWidth: .infinity, alignment: .leading).padding(20)
        }
        .background(Color.page)
    }
}

private struct PageContent: View {
    @Environment(AppModel.self) private var model
    let page: IndustriaPage
    @State private var query = ""

    private var words: String { query.trimmingCharacters(in: .whitespaces) }

    private var shown: [PageBlock] {
        page.blocks.filter { block in
            if !words.isEmpty {
                if case .foldout = block { return block.contains(words) }
                return false
            }
            // Members don't need the offer to become one.
            if model.member, case .group(let blocks, _) = block {
                return !blocks.contains { if case .action(_, Links.membership) = $0 { return true } else { return false } }
            }
            return true
        }
    }

    var body: some View {
        let questions = page.blocks.filter { if case .foldout = $0 { return true } else { return false } }
        LazyVStack(alignment: .leading, spacing: 12) {
            if questions.count > 6 {
                TextField(t("Search questions", "Zoek in de vragen", "Chercher dans les questions"), text: $query).textFieldStyle(.roundedBorder).autocorrectionDisabled()
            }
            if shown.isEmpty { Text(t("Nothing matches “\(words)”.", "Niets gevonden voor “\(words)”.", "Aucun résultat pour « \(words) ».")).foregroundStyle(.secondary) }
            ForEach(Array(shown.enumerated()), id: \.element) { BlockView(block: $0.element) }
        }
    }
}

private struct BlockView: View {
    let block: PageBlock
    @Environment(\.openURL) private var openURL
    @State private var open = false

    var body: some View {
        switch block {
        case .heading(let text, let large):
            if large { SectionTitle(text) } else { Text(text).font(.headline).accessibilityAddTraits(.isHeader) }
        case .paragraph(let html):
            Text(teacherText(html))
        case .picture(let url, let description, let ratio):
            Color(.tertiarySystemFill).aspectRatio(min(3, max(0.7, ratio ?? 1.5)), contentMode: .fit)
                .overlay { AsyncImage(url: url) { $0.resizable().scaledToFill() } placeholder: { Color.clear } }
                .clipShape(RoundedRectangle(cornerRadius: 18))
                .accessibilityLabel(description).accessibilityHidden(description.isEmpty)
        case .action(let label, let link):
            Button(label) { if let url = URL(string: link) { openURL(url) } }
                .buttonStyle(.bordered).multilineTextAlignment(.leading)
        case .group(let blocks, let person):
            HStack(spacing: 14) {
                if person, let portrait = portrait(blocks) {
                    AsyncImage(url: portrait) { $0.resizable().scaledToFill() } placeholder: { Color(.tertiarySystemFill) }
                        .frame(width: 64, height: 64).clipShape(Circle()).accessibilityHidden(true)
                }
                VStack(alignment: .leading, spacing: 8) {
                    ForEach(Array(blocks.filter { !person || !isPicture($0) }.enumerated()), id: \.offset) { BlockView(block: $0.element) }
                }
            }
            .cardStyle()
        case .foldout(let title, let blocks):
            DisclosureGroup(isExpanded: $open) {
                VStack(alignment: .leading, spacing: 10) {
                    ForEach(Array(blocks.enumerated()), id: \.offset) { BlockView(block: $0.element) }
                }
                .frame(maxWidth: .infinity, alignment: .leading).padding(.top, 10)
            } label: {
                Text(title).font(.headline).foregroundStyle(.primary).multilineTextAlignment(.leading)
            }
            .cardStyle()
        }
    }

    private func isPicture(_ block: PageBlock) -> Bool {
        if case .picture = block { return true } else { return false }
    }

    private func portrait(_ blocks: [PageBlock]) -> URL? {
        for case .picture(let url, _, _) in blocks { return url }
        return nil
    }
}
