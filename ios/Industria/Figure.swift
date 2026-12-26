import CommonCrypto
import CryptoKit
import SwiftSoup
import SwiftUI
import WebKit

/// The 3D cartoon figures of the praesidium. Each one is locked with the name of its owner, so the app only opens
/// the figure of the person who is logged in. Each figure also has the key of all figures together, for the relay in the
/// game. The Android app has the same in Figure.kt; avatars/seal.mjs makes the file.
enum Figure {
    /// How the figure of the person on this account page looks, for the viewer. Nil for anyone without a figure.
    static func of(_ html: String, figures: Data) throws -> String? {
        let page = try SwiftSoup.parse(html)
        func field(_ name: String) throws -> String { try page.select("input[name=profile-\(name)]").first()?.attr("value") ?? "" }
        return open(try field("first_name") + field("last_name"), figures: figures)
    }

    static func open(_ name: String, figures: Data) -> String? {
        // Accents, spaces and capitals don't matter.
        let key = String(String.UnicodeScalarView(name.decomposedStringWithCanonicalMapping.lowercased().unicodeScalars.filter { ("a"..."z").contains($0) }))
        guard !key.isEmpty, let sealed = try? JSONDecoder().decode([String: Data].self, from: figures), !sealed.isEmpty else { return nil }
        let salt = Array("industria-figure".utf8)
        var secret = [UInt8](repeating: 0, count: 48)
        guard CCKeyDerivationPBKDF(CCPBKDFAlgorithm(kCCPBKDF2), key, key.utf8.count, salt, salt.count,
                                   CCPseudoRandomAlgorithm(kCCPRFHmacAlgSHA256), 100_000, &secret, secret.count) == kCCSuccess,
              let look = sealed[secret.prefix(16).map { String(format: "%02x", $0) }.joined()] else { return nil }
        return unlock(look, key: Data(secret.suffix(32)))?.trimmingCharacters(in: .whitespaces)
    }

    /// How everyone in the praesidium looks, as a list for the viewer. Only for a member, whose own `look` has the key.
    static func team(_ look: String, figures: Data) -> String? {
        struct Key: Decodable { let team: Data }
        guard let key = try? JSONDecoder().decode(Key.self, from: Data(look.utf8)).team,
              let all = try? JSONDecoder().decode([String: Data].self, from: figures)["team"] else { return nil }
        return unlock(all, key: key)
    }

    private static func unlock(_ sealed: Data, key: Data) -> String? {
        guard let box = try? AES.GCM.SealedBox(combined: sealed), let text = try? AES.GCM.open(box, using: SymmetricKey(data: key)) else { return nil }
        return String(decoding: text, as: UTF8.self)
    }

    static var shipped: Data { Bundle.main.url(forResource: "figures", withExtension: "json", subdirectory: "figures").flatMap { try? Data(contentsOf: $0) } ?? Data() }
}

/// The praesidium member's own 3D figure. `look` comes from `Figure.of`.
struct FigureCard: View {
    let look: String
    let run: () -> Void

    var body: some View {
        VStack(spacing: 4) {
            Text(t("That's you!", "Dat ben jij!", "C'est toi !")).font(.title2.bold())
            FigureView(start: "show(\(look))")
                .frame(height: 320)
                .accessibilityElement()
                .accessibilityLabel(t("Your 3D figure", "Jouw 3D-figuur", "Ta figurine 3D"))
            Text(t("Drag to turn, tap to wave", "Sleep om te draaien, tik om te zwaaien", "Glisse pour tourner, touche pour saluer"))
                .font(.footnote).foregroundStyle(.secondary)
            Button(t("Play \(runName)", "Speel \(runName)", "Jouer à \(runName)"), action: run).buttonStyle(.borderedProminent).padding(.top, 8)
        }
        .frame(maxWidth: .infinity)
        .cardStyle()
    }
}

let runName = "Praesidium Run"

/// The running game of a praesidium member with their own figure. The game itself is in avatars/game.js, the same for
/// Android and iPhone.
struct RunView: View {
    let look: String
    @AppStorage("runBest") private var best = 0
    /// The record of the 24-hour run, in tenths of a lap.
    @AppStorage("runLaps") private var laps = 0
    @AppStorage("darkMode") private var darkMode = false

    var body: some View {
        FigureView(start: Self.start(look: look, team: Figure.team(look, figures: Figure.shipped), best: best, laps: laps, night: darkMode)) { name, count in
            if name == "laps" { laps = count } else { best = count }
        }
            .navigationTitle(runName)
            .navigationBarTitleDisplayMode(.inline)
    }

    static func start(look: String, team: String?, best: Int, laps: Int, night: Bool) -> String {
        "play({ look: \(look), team: \(team ?? "[]"), best: \(best), bestLaps: \(laps), lang: '\(Lang.shared.code)', night: \(night) })"
    }
}

/// The page with the 3D figures. `start` is what it does first.
private struct FigureView: UIViewRepresentable {
    let start: String
    /// Hears about a new record: "best" in points or "laps" in tenths of a lap.
    var record: (String, Int) -> Void = { _, _ in }

    func makeCoordinator() -> Coordinator { Coordinator(start, record) }

    func makeUIView(context: Context) -> WKWebView {
        let settings = WKWebViewConfiguration()
        for name in ["best", "laps"] { settings.userContentController.add(context.coordinator, name: name) }
        let view = WKWebView(frame: .zero, configuration: settings)
        view.isOpaque = false
        view.backgroundColor = .clear
        view.scrollView.isScrollEnabled = false
        view.navigationDelegate = context.coordinator
        if let page = Bundle.main.url(forResource: "index", withExtension: "html", subdirectory: "figures") {
            view.loadFileURL(page, allowingReadAccessTo: page.deletingLastPathComponent())
        }
        return view
    }

    func updateUIView(_ view: WKWebView, context: Context) {}

    static func dismantleUIView(_ view: WKWebView, coordinator: Coordinator) {
        view.configuration.userContentController.removeAllScriptMessageHandlers()
    }

    final class Coordinator: NSObject, WKNavigationDelegate, WKScriptMessageHandler {
        private let start: String
        private let record: (String, Int) -> Void

        init(_ start: String, _ record: @escaping (String, Int) -> Void) {
            self.start = start
            self.record = record
        }

        func webView(_ view: WKWebView, didFinish navigation: WKNavigation!) {
            view.evaluateJavaScript(start)
        }

        func userContentController(_ controller: WKUserContentController, didReceive message: WKScriptMessage) {
            if let count = message.body as? Int { record(message.name, count) }
        }
    }
}
