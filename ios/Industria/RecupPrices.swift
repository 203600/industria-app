import SwiftSoup
import SwiftUI

/// A line of Recup's price list. Without a price it is a heading, such as "Gin".
struct RecupPrice: Hashable {
    let name: String
    let price: String?
}

/// One tab of the price list, with the name Recup gives it.
struct RecupPriceGroup: Hashable {
    let title: String
    let lines: [RecupPrice]
}

/// Recup's price list, read from their site. RecupPrices.kt has the same parser.
enum RecupPrices {
    static func load() async throws -> [RecupPriceGroup] {
        let groups = try parse(try await Web.text(URL(string: RecupList.prices)!))
        if groups.isEmpty { throw Web.Failure() }
        return groups
    }

    static func parse(_ html: String) throws -> [RecupPriceGroup] {
        let page = try SwiftSoup.parse(html)
        var titles: [String: String] = [:]
        for tab in try page.select(".sppb-nav a[data-toggle=sppb-tab]").array() {
            titles[String(try tab.attr("href").dropFirst())] = try tab.text()
        }
        return try page.select(".sppb-tab-pane").array().compactMap { pane in
            let found = lines(try pane.select("p").array())
            guard let title = titles[pane.id()], found.contains(where: { $0.price != nil }) else { return nil }
            return RecupPriceGroup(title: title, lines: found)
        }
    }

    /// Sometimes a price stands on its own line, above the drink it belongs to.
    private static func lines(_ paragraphs: [Element]) -> [RecupPrice] {
        var lines: [RecupPrice] = []
        var above: String?
        for line in paragraphs.flatMap({ text($0).components(separatedBy: "\n") }) {
            let parts = line.components(separatedBy: "€")
            let amount = parts.count > 1 ? parts[1].split(whereSeparator: \.isWhitespace).first : nil
            let price = amount.flatMap { $0.first?.isNumber == true ? "€\($0)" : nil }
            let name = parts[0].split(whereSeparator: \.isWhitespace).joined(separator: " ")
            if name.isEmpty {
                if let price { above = price }
            } else {
                lines.append(RecupPrice(name: name, price: price ?? above))
                above = nil
            }
        }
        return lines
    }

    private static func text(_ node: Node) -> String {
        if let text = node as? TextNode { return text.getWholeText().replacingOccurrences(of: "\n", with: " ") }
        if node.nodeName() == "br" { return "\n" }
        return node.getChildNodes().map(text).joined()
    }
}

/// Recup's price list, in the colours of their site.
struct RecupPricesView: View {
    @Environment(AppModel.self) private var model
    @State private var chosen: String?
    @State private var page: WebPage?

    var body: some View {
        ScrollView {
            Loaded(load: RecupPrices.load) { groups in
                LazyVStack(alignment: .leading, spacing: 12) {
                    ScrollView(.horizontal, showsIndicators: false) {
                        HStack(spacing: 8) {
                            RecupChip(label: t("All", "Alles", "Tout"), chosen: chosen == nil) { chosen = nil }
                            ForEach(groups, id: \.self) { group in
                                RecupChip(label: group.title, chosen: chosen == group.title) { chosen = group.title }
                            }
                        }
                    }
                    ForEach(groups.filter { chosen == nil || $0.title == chosen }, id: \.self) { card($0) }
                    Text(t("From Recup's own site. The prices at the bar count.", "Van de site van Recup. De prijzen aan de toog tellen.", "D'après le site de Recup. Les prix au bar font foi."))
                        .font(.footnote).foregroundStyle(.secondary)
                    Button(t("Open on Recup's site", "Openen op de site van Recup", "Ouvrir sur le site de Recup")) { page = WebPage(RecupList.prices) }
                }
            }
            .padding(20)
        }
        .background(Color.black).tint(.recup).environment(\.colorScheme, .dark)
        .navigationTitle(t("Price list", "Prijslijst", "Liste des prix")).navigationBarTitleDisplayMode(.inline)
        .toolbarBackground(.black, for: .navigationBar).toolbarBackground(.visible, for: .navigationBar)
        .toolbarColorScheme(.dark, for: .navigationBar)
        .onAppear { model.blackPages += 1 }
        .onDisappear { model.blackPages -= 1 }
        .opens($page)
    }

    private func card(_ group: RecupPriceGroup) -> some View {
        VStack(alignment: .leading, spacing: 8) {
            Text(group.title).font(.system(.title, design: .serif).bold()).foregroundStyle(.white).padding(.top, 10).accessibilityAddTraits(.isHeader)
            VStack(alignment: .leading, spacing: 12) {
                ForEach(Array(group.lines.enumerated()), id: \.offset) { _, line in
                    if let price = line.price {
                        HStack(alignment: .firstTextBaseline, spacing: 16) {
                            Text(line.name)
                            Spacer(minLength: 0)
                            Text(price).bold()
                        }
                        .foregroundStyle(.white).accessibilityElement(children: .combine)
                    } else {
                        Text(line.name).font(.subheadline.weight(.medium)).foregroundStyle(Color.recup).padding(.top, 6).accessibilityAddTraits(.isHeader)
                    }
                }
            }
            .padding(16).frame(maxWidth: .infinity, alignment: .leading)
            .background(Color(hex: 0x171717), in: RoundedRectangle(cornerRadius: 6))
        }
    }
}

struct RecupChip: View {
    let label: String
    let chosen: Bool
    let action: () -> Void

    var body: some View {
        Button(label, action: action)
            .font(.subheadline.weight(.medium)).foregroundStyle(chosen ? .black : .white)
            .padding(.horizontal, 14).padding(.vertical, 8)
            .background(chosen ? Color.recup : .clear, in: RoundedRectangle(cornerRadius: 6))
            .overlay { RoundedRectangle(cornerRadius: 6).strokeBorder(chosen ? Color.recup : .gray) }
            .buttonStyle(.plain).accessibilityAddTraits(chosen ? .isSelected : [])
    }
}
