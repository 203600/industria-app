import Foundation
import Observation

/// The language of the app. Screens redraw when it changes.
@Observable
final class Lang {
    static let shared = Lang()
    private(set) var dutch = false

    /// `choice` is "nl", "en", or nil to follow the phone.
    static func use(_ choice: String?) {
        let dutch = (choice ?? Locale.preferredLanguages.first ?? "en").hasPrefix("nl")
        if shared.dutch != dutch { shared.dutch = dutch }
    }
}

func t(_ english: String, _ dutch: String) -> String { Lang.shared.dutch ? dutch : english }
