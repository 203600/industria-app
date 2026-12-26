import SwiftUI

/// A version of the app that is newer than the one on this phone.
struct AppUpdate: Decodable, Equatable {
    let build: Int
    let version: String

    /// Changes with each release, together with the files in downloads/.
    private static let versions = "https://raw.githubusercontent.com/203600/industria-app/main/versions.json"
    /// An iPhone can't install the file itself, so this explains how to do it with a computer.
    static let privacy = URL(string: "https://github.com/203600/industria-app#is-it-safe")!
    static let help = "https://github.com/203600/industria-app#update-or-remove-on-iphone"
    static let installed = Bundle.main.object(forInfoDictionaryKey: "CFBundleVersion").flatMap { Int("\($0)") } ?? 0
    static let installedVersion = Bundle.main.object(forInfoDictionaryKey: "CFBundleShortVersionString") as? String ?? ""

    /// The newest version in `json`, or nil when `installed` is that one or newer.
    static func parse(_ json: String, installed: Int) throws -> AppUpdate? {
        struct Versions: Decodable { let iphone: AppUpdate }
        let newest = try JSONDecoder().decode(Versions.self, from: Data(json.utf8)).iphone
        return newest.build > installed ? newest : nil
    }

    static func check() async throws -> AppUpdate? {
        try parse(await Web.text(URL(string: versions)!), installed: installed)
    }
}

struct UpdateCard: View {
    let update: AppUpdate
    let help: () -> Void
    let skip: () -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            Text(t("Version \(update.version) is out", "Versie \(update.version) is er", "La version \(update.version) est là")).font(.headline)
            Text(t("You need your computer to install it. You keep everything in the app. This version keeps working too.",
                   "Je hebt je computer nodig om ze te installeren. Je houdt alles in de app. Deze versie blijft ook werken.",
                   "Tu as besoin de ton ordinateur pour l'installer. Tu gardes tout dans l'appli. Cette version continue aussi de fonctionner."))
            HStack(spacing: 16) {
                Button(action: help) { Text(t("How to update", "Hoe updaten", "Comment faire")).foregroundStyle(Color(.systemBackground)) }.buttonStyle(.borderedProminent)
                Button(t("Not now", "Niet nu", "Pas maintenant"), action: skip)
            }
        }
        .cardStyle()
    }
}
