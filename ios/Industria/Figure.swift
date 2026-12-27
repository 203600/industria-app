import CommonCrypto
import CoreLocation
import CryptoKit
import SwiftSoup
import SwiftUI
import WebKit

/// The 3D cartoon figures of the praesidium and the team of Fakbar Recup. Everyone can play with them, with only their first names. Each one is also
/// locked with the full name of its owner, so the app finds the figure of the person who is logged in without a readable
/// list of names. avatars/seal.mjs makes the file; the Android app has the same in Figure.kt.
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
        guard !key.isEmpty, let sealed = content(of: figures), !sealed.isEmpty else { return nil }
        let salt = Array("industria-figure".utf8)
        var secret = [UInt8](repeating: 0, count: 48)
        guard CCKeyDerivationPBKDF(CCPBKDFAlgorithm(kCCPBKDF2), key, key.utf8.count, salt, salt.count,
                                   CCPseudoRandomAlgorithm(kCCPRFHmacAlgSHA256), 100_000, &secret, secret.count) == kCCSuccess,
              let look = (sealed[secret.prefix(16).map { String(format: "%02x", $0) }.joined()] as? String).flatMap({ Data(base64Encoded: $0) }) else { return nil }
        return unlock(look, key: Data(secret.suffix(32)))?.trimmingCharacters(in: .whitespaces)
    }

    /// How everyone in the praesidium looks, as a list for the games.
    static func team(_ figures: Data) -> String {
        guard let team = content(of: figures)?["team"] as? [Any], let list = try? JSONSerialization.data(withJSONObject: team) else { return "[]" }
        return String(decoding: list, as: UTF8.self)
    }

    private static func content(of figures: Data) -> [String: Any]? { (try? JSONSerialization.jsonObject(with: figures)) as? [String: Any] }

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
    @Environment(\.tabShown) private var shown

    var body: some View {
        VStack(spacing: 4) {
            Text(t("That's you!", "Dat ben jij!", "C'est toi !")).font(.title2.bold())
            // Behind another tab the figure would keep drawing, so it's only there when you can see it.
            Group { if shown { FigureView(start: "show(\(look))") } else { Color.clear } }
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
let skiName = "Les Sybelles"

/// A game with the figures of the praesidium: Praesidium Run or skiing. The games themselves are in avatars/, the same for
/// Android and iPhone. `look` is the own figure of a praesidium member.
struct FigureGameView: View {
    let skiing: Bool
    let look: String?
    @AppStorage("runBest") private var best = 0
    /// The record of the 24-hour run, in tenths of a lap.
    @AppStorage("runLaps") private var laps = 0
    /// The best time on each slope in milliseconds, as JSON.
    @AppStorage("skiTimes") private var times = "{}"
    /// Who was last chosen to play with.
    @AppStorage("character") private var character = -1
    @AppStorage("darkMode") private var darkMode = false

    var body: some View {
        FigureView(page: skiing ? "ski" : "index", start: start) { name, value in
            switch (name, value) {
            case ("best", let points as Int): best = points
            case ("laps", let tenths as Int): laps = tenths
            case ("who", let id as Int): character = id
            case ("ski", let all as String): times = all
            default: break
            }
        }
        .navigationTitle(skiing ? skiName : runName)
        .navigationBarTitleDisplayMode(.inline)
    }

    private var start: String {
        Self.start(skiing ? "ski" : "play", look: look, team: Figure.team(Figure.shipped), records: skiing ? "times: \(times)" : "best: \(best), bestLaps: \(laps)", who: character, night: darkMode)
    }

    static func start(_ game: String, look: String?, team: String, records: String, who: Int, night: Bool) -> String {
        "\(game)({ look: \(look ?? "null"), team: \(team), who: \(who), \(records), lang: '\(Lang.shared.code)', night: \(night) })"
    }
}

/// A page with 3D figures. `start` is what it does first.
private struct FigureView: UIViewRepresentable {
    var page = "index"
    let start: String
    /// Hears what a game wants to remember: "best" in points, "laps" in tenths of a lap, "ski" times or "who" plays.
    var remember: (String, Any) -> Void = { _, _ in }

    func makeCoordinator() -> Coordinator { Coordinator(start, remember) }

    func makeUIView(context: Context) -> WKWebView {
        let settings = WKWebViewConfiguration()
        for name in ["best", "laps", "ski", "who", "locate", "web"] { settings.userContentController.add(context.coordinator, name: name) }
        let view = WKWebView(frame: .zero, configuration: settings)
        view.isOpaque = false
        view.backgroundColor = .clear
        view.scrollView.isScrollEnabled = false
        view.navigationDelegate = context.coordinator
        context.coordinator.view = view
        if let file = Bundle.main.url(forResource: page, withExtension: "html", subdirectory: "figures") {
            view.loadFileURL(file, allowingReadAccessTo: file.deletingLastPathComponent())
        }
        return view
    }

    func updateUIView(_ view: WKWebView, context: Context) {}

    static func dismantleUIView(_ view: WKWebView, coordinator: Coordinator) {
        coordinator.locate(false)
        view.configuration.userContentController.removeAllScriptMessageHandlers()
    }

    final class Coordinator: NSObject, WKNavigationDelegate, WKScriptMessageHandler, CLLocationManagerDelegate {
        weak var view: WKWebView?
        /// Where this iPhone is, for the ski navigator. It only goes to the page in the app, and is never kept or sent.
        private lazy var places = CLLocationManager()
        private var locating = false
        private let start: String
        private let remember: (String, Any) -> Void

        init(_ start: String, _ remember: @escaping (String, Any) -> Void) {
            self.start = start
            self.remember = remember
        }

        func webView(_ view: WKWebView, didFinish navigation: WKNavigation!) {
            view.evaluateJavaScript(start)
        }

        func userContentController(_ controller: WKUserContentController, didReceive message: WKScriptMessage) {
            switch (message.name, message.body) {
            case ("locate", let want as String): locate(want == "on")
            // The only site that a game may open: that of the ski resort.
            case ("web", let address as String):
                if address.hasPrefix("https://www.sybelles.ski/"), let url = URL(string: address) { UIApplication.shared.open(url) }
            default: remember(message.name, message.body)
            }
        }

        func locate(_ want: Bool) {
            guard want || locating else { return }
            locating = want
            UIApplication.shared.isIdleTimerDisabled = want
            guard want else { return places.stopUpdatingLocation() }
            places.delegate = self
            places.desiredAccuracy = kCLLocationAccuracyBest
            places.distanceFilter = 3
            begin()
        }

        private func begin() {
            switch places.authorizationStatus {
            case .notDetermined: places.requestWhenInUseAuthorization()
            case .authorizedWhenInUse, .authorizedAlways: places.startUpdatingLocation()
            default: view?.evaluateJavaScript("located(null, 'no')")
            }
        }

        func locationManagerDidChangeAuthorization(_ manager: CLLocationManager) {
            if locating, manager.authorizationStatus != .notDetermined { begin() }
        }

        func locationManager(_ manager: CLLocationManager, didUpdateLocations locations: [CLLocation]) {
            guard locating, let last = locations.last, last.horizontalAccuracy >= 0, last.timestamp.timeIntervalSinceNow > -60 else { return }
            view?.evaluateJavaScript("located(\(last.coordinate.latitude), \(last.coordinate.longitude), \(last.horizontalAccuracy))")
        }

        // iOS keeps trying by itself when it doesn't know the place yet.
        func locationManager(_ manager: CLLocationManager, didFailWithError error: Error) {}
    }
}
