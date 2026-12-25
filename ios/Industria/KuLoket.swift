import SwiftUI
import WebKit

/// KU Loket gives each student a personal calendar link for their class timetable, on its page
/// "Agenda Sync". That page reads the link from `feed`, which needs the KU Leuven login.
/// The Android app has the same in KuLoket.kt.
enum KuLoket {
    private static let host = "https://webwsp.aps.kuleuven.be"
    static let feed = host + "/sap/opu/odata/sap/ZC_EP_ICAL_SRV/StudentSet?sap-client=200&$format=json"
    /// Where a student without a link can turn it on.
    static let agendaSync = host + "/sap/bc/ui2/flp?sap-language=EN#zr_1014-display"

    /// The link in the answer of `feed`, or an empty text when there is none yet. Nil while `answer` is a login page.
    static func link(_ answer: String) -> String? {
        guard let json = try? JSONSerialization.jsonObject(with: Data(answer.utf8)) as? [String: Any],
              let students = (json["d"] as? [String: Any])?["results"] as? [[String: Any]] else { return nil }
        return students.compactMap { $0["Schedulelink"] as? String }.first { $0.hasPrefix("https://") } ?? ""
    }

    /// The student's timetable link once `view` shows KU Loket's answer.
    @MainActor
    static func readLink(_ view: WKWebView) async -> String? {
        guard view.url?.absoluteString.hasPrefix(host + "/sap/opu/odata/") == true,
              let answer = try? await view.evaluateJavaScript("document.body.innerText") as? String else { return nil }
        return link(answer)
    }
}

/// Looks up the timetable link out of sight. KU Loket logs in by itself when the student has just
/// logged in to KU Leuven.
struct TimetableImport: UIViewRepresentable {
    /// Gets nil when it didn't work in time.
    let onDone: (String?) -> Void

    func makeCoordinator() -> Coordinator { Coordinator(onDone) }

    func makeUIView(context: Context) -> WKWebView {
        let view = WKWebView()
        view.navigationDelegate = context.coordinator
        view.load(URLRequest(url: URL(string: KuLoket.feed)!))
        context.coordinator.giveUpLater()
        return view
    }

    func updateUIView(_ view: WKWebView, context: Context) {}

    static func dismantleUIView(_ view: WKWebView, coordinator: Coordinator) { coordinator.timeout?.cancel() }

    @MainActor
    final class Coordinator: NSObject, WKNavigationDelegate {
        private let onDone: (String?) -> Void
        var timeout: Task<Void, Never>?

        init(_ onDone: @escaping (String?) -> Void) { self.onDone = onDone }

        func giveUpLater() {
            timeout = Task {
                try? await Task.sleep(for: .seconds(45))
                if !Task.isCancelled { onDone(nil) }
            }
        }

        func webView(_ webView: WKWebView, didFinish navigation: WKNavigation!) {
            Task { if let link = await KuLoket.readLink(webView) { onDone(link) } }
        }
    }
}
