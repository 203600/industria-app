import Foundation
import Observation

/// The language of the app. Screens redraw when it changes.
@Observable
final class Lang {
    static let shared = Lang()
    /// "en", "nl" or "fr".
    private(set) var code = "en"

    /// `choice` is a language code, or nil to follow the phone.
    static func use(_ choice: String?, phone: String? = Locale.preferredLanguages.first) {
        let code = String((choice ?? phone ?? "en").prefix(2))
        let known = ["nl", "fr"].contains(code) ? code : "en"
        if shared.code != known { shared.code = known }
    }
}

/// Industria's own pages have no French version, so links to them leave `french` out.
func t(_ english: String, _ dutch: String, _ french: String? = nil) -> String {
    switch Lang.shared.code {
    case "nl": return dutch
    case "fr": return french ?? english
    default: return english
    }
}
