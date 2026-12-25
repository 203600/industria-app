import WebKit

/// What is left to print with, as KU Leuven's print site showed it at `at`. The site only works on
/// KU Leuven's network, so the app keeps the last amount. PrintCredit.kt reads it the same way.
struct PrintCredit: Codable, Equatable {
    let amount: String
    let at: Date

    /// Gives the balance on PaperCut's summary, or the text of the page when it looks different.
    private static let script = "(function(){var e=document.querySelector('.stat-bal .val');"
        + "return e?'Balance '+e.innerText:document.body.innerText})()"

    static func amount(_ text: String) -> String? {
        let money = #"[-−]?\s?€?\s?[-−]?\d[\d.,]*[.,]\d{2}\s?€?"#
        guard let balance = try? NSRegularExpression(pattern: #"(?:balance|saldo|solde)\s*:?\s*("# + money + ")", options: .caseInsensitive),
              let match = balance.firstMatch(in: text, range: NSRange(text.startIndex..., in: text)),
              let range = Range(match.range(at: 1), in: text) else { return nil }
        return text[range].trimmingCharacters(in: .whitespacesAndNewlines)
    }

    @MainActor
    static func read(_ view: WKWebView) async -> String? {
        // Not on a bank's page while topping up.
        guard view.url?.host?.hasSuffix(".kuleuven.be") == true,
              let text = try? await view.evaluateJavaScript(script) as? String else { return nil }
        return amount(text)
    }
}
