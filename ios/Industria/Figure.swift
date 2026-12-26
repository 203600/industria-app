import CommonCrypto
import CryptoKit
import SwiftSoup
import SwiftUI
import WebKit

/// The 3D cartoon figures of the praesidium. Each one is locked with the name of its owner, so the app only opens
/// the figure of the person who is logged in. The Android app has the same in Figure.kt; avatars/seal.mjs makes the file.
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
              let look = sealed[secret.prefix(16).map { String(format: "%02x", $0) }.joined()],
              let box = try? AES.GCM.SealedBox(combined: look),
              let text = try? AES.GCM.open(box, using: SymmetricKey(data: secret.suffix(32))) else { return nil }
        return String(decoding: text, as: UTF8.self).trimmingCharacters(in: .whitespaces)
    }

    static var shipped: Data { Bundle.main.url(forResource: "figures", withExtension: "json", subdirectory: "figures").flatMap { try? Data(contentsOf: $0) } ?? Data() }
}

/// The praesidium member's own 3D figure. `look` comes from `Figure.of`.
struct FigureCard: View {
    let look: String

    var body: some View {
        VStack(spacing: 4) {
            Text(t("That's you!", "Dat ben jij!", "C'est toi !")).font(.title2.bold())
            FigureView(look: look)
                .frame(height: 320)
                .accessibilityElement()
                .accessibilityLabel(t("Your 3D figure", "Jouw 3D-figuur", "Ta figurine 3D"))
            Text(t("Drag to turn, tap to wave", "Sleep om te draaien, tik om te zwaaien", "Glisse pour tourner, touche pour saluer"))
                .font(.footnote).foregroundStyle(.secondary)
        }
        .frame(maxWidth: .infinity)
        .cardStyle()
    }
}

private struct FigureView: UIViewRepresentable {
    let look: String

    func makeCoordinator() -> Coordinator { Coordinator(look) }

    func makeUIView(context: Context) -> WKWebView {
        let view = WKWebView()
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

    final class Coordinator: NSObject, WKNavigationDelegate {
        private let look: String

        init(_ look: String) { self.look = look }

        func webView(_ view: WKWebView, didFinish navigation: WKNavigation!) {
            view.evaluateJavaScript("show(\(look))")
        }
    }
}
