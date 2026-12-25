import SwiftUI

/// What a widget shows: a title with lines below it, or a picture with a title over it.
struct WidgetInfo {
    struct Line: Hashable {
        let name: String
        let detail: String
    }

    var title: String
    var lines: [Line] = []
    var picture: UIImage?
    var text = ""
    /// Recup's widget is black and yellow.
    var recup = false
    /// The screen that a tap opens.
    var link: WidgetLink

    @MainActor
    static func alma(_ restaurant: String, today: Date) async throws -> WidgetInfo {
        let name = Alma.restaurants.first { $0.0 == restaurant }?.1 ?? "Alma"
        guard let (day, menu) = try await Alma.nextMenu(restaurant, from: today) else {
            return WidgetInfo(title: name, text: t("No menu yet", "Nog geen menu", "Pas encore de menu"), link: .alma)
        }
        return WidgetInfo(title: "\(name), \(day.relative(to: today))", lines: menu.map {
            Line(name: $0.name, detail: ([$0.category] + $0.prices.prefix(1)).joined(separator: " · "))
        }, link: .alma)
    }

    static func activity(now: Date) async throws -> WidgetInfo {
        guard let next = try await Web.events(from: now).first(where: { $0.effectiveEnd > now }) else {
            return WidgetInfo(title: "Industria", text: t("No upcoming activities", "Geen komende activiteiten", "Aucune activité à venir"), link: .events)
        }
        return WidgetInfo(title: next.title, picture: await picture(next.imageURL), text: next.dateText, link: .events)
    }

    static func recup(today: Date) async throws -> WidgetInfo {
        let parties = try await RecupList.load(from: today).0.filter { $0.party != nil }
        return WidgetInfo(title: "Recup", lines: parties.map { Line(name: $0.party!, detail: $0.date.relative(to: today)) },
                          text: parties.isEmpty ? t("No parties planned yet", "Nog geen feestjes gepland", "Pas encore de soirée prévue") : "", recup: true, link: .recup)
    }

    static func magazine() async throws -> WidgetInfo {
        guard let issue = Magazine.issues(try await IndustriaPages.page(t("t-magazine-en", "t-magazine"))).first else { throw Web.Failure() }
        return WidgetInfo(title: "T-magazine", picture: await picture(issue.cover), text: issue.title, link: .magazine)
    }

    /// Made small first, because a widget may only use a little memory.
    private static func picture(_ url: URL?) async -> UIImage? {
        guard let url, let (data, _) = try? await URLSession.shared.data(from: url),
              let source = CGImageSourceCreateWithData(data as CFData, nil),
              let image = CGImageSourceCreateThumbnailAtIndex(source, 0, [
                  kCGImageSourceCreateThumbnailFromImageAlways: true, kCGImageSourceCreateThumbnailWithTransform: true,
                  kCGImageSourceThumbnailMaxPixelSize: 800,
              ] as CFDictionary) else { return nil }
        return UIImage(cgImage: image)
    }
}

/// The links from widgets to screens of the app.
enum WidgetLink: String {
    case alma, events, recup, magazine

    var url: URL { URL(string: "industria://\(rawValue)")! }

    init?(_ url: URL) {
        guard url.scheme == "industria", let host = url.host else { return nil }
        self.init(rawValue: host)
    }
}

struct WidgetContent: View {
    let info: WidgetInfo
    /// How many lines fit.
    var room = 3

    private var accent: Color { info.recup ? Color(hex: 0xE0DE4C) : Color(hex: 0x3B66E0) }

    var body: some View {
        if info.picture != nil {
            VStack(alignment: .leading, spacing: 2) {
                Spacer(minLength: 0)
                Text(info.title).font(.headline).lineLimit(2)
                Text(info.text).font(.caption)
            }
            .foregroundStyle(.white).shadow(radius: 3).frame(maxWidth: .infinity, alignment: .leading)
        } else {
            VStack(alignment: .leading, spacing: 6) {
                Text(info.title).font(.subheadline.bold()).foregroundStyle(info.recup ? accent : .primary).lineLimit(1)
                if !info.text.isEmpty { Text(info.text).font(.footnote) }
                ForEach(info.lines.prefix(room), id: \.self) { line in
                    HStack(spacing: 8) {
                        RoundedRectangle(cornerRadius: 1.5).fill(accent).frame(width: 3)
                        VStack(alignment: .leading, spacing: 0) {
                            Text(line.name).font(.footnote.weight(.semibold)).lineLimit(1)
                            Text(line.detail).font(.caption2).opacity(0.7).lineLimit(1)
                        }
                    }
                    .fixedSize(horizontal: false, vertical: true)
                }
                Spacer(minLength: 0)
            }
            .foregroundStyle(info.recup ? Color.white : .primary).frame(maxWidth: .infinity, alignment: .leading)
        }
    }
}

struct WidgetBackground: View {
    let info: WidgetInfo

    var body: some View {
        if let picture = info.picture {
            Color.black
                .overlay { Image(uiImage: picture).resizable().scaledToFill() }
                .overlay { LinearGradient(colors: [.clear, .black.opacity(0.8)], startPoint: .center, endPoint: .bottom) }
                .clipped()
        } else if info.recup {
            Color.black
        } else {
            Color(.systemBackground)
        }
    }
}
