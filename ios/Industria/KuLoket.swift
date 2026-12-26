import SwiftUI
import WebKit

/// KU Loket gives each student a personal calendar link for their class timetable, on its page
/// "Agenda Sync". That page reads the link from `feed`, which needs the KU Leuven login.
/// The Android app has the same in KuLoket.kt.
enum KuLoket {
    private static let host = "https://webwsp.aps.kuleuven.be"
    static let feed = host + "/sap/opu/odata/sap/ZC_EP_ICAL_SRV/StudentSet?sap-client=200&$format=json"
    /// The student's own exam schedule. It is empty until KU Leuven publishes it.
    static let exams = host + "/sap/opu/odata/sap/ZC_IER_SRV/EvaluationSet?sap-client=200&$format=json&$expand=toLocation"
    /// Without the rooms, in case KU Loket refuses to add them.
    private static let examsPlain = host + "/sap/opu/odata/sap/ZC_IER_SRV/EvaluationSet?sap-client=200&$format=json"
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
    static func readLink(_ view: WKWebView) async -> String? { await readAnswer(view, "ZC_EP_ICAL_SRV").flatMap(link) }

    /// The student's exams. Asks again without the rooms when KU Loket's answer has no exams in it.
    @MainActor
    static func readExams(_ view: WKWebView) async -> [Exam]? {
        guard let answer = await readAnswer(view, "ZC_IER_SRV") else { return nil }
        if let exams = Exam.parse(answer) { return exams }
        if view.url?.absoluteString.contains("expand") == true, answer.trimmingCharacters(in: .whitespacesAndNewlines).hasPrefix("{") {
            view.load(URLRequest(url: URL(string: examsPlain)!))
        }
        return nil
    }

    /// The text of KU Loket's answer once `view` shows one, and not a login page.
    @MainActor
    private static func readAnswer(_ view: WKWebView, _ service: String) async -> String? {
        guard view.url?.absoluteString.hasPrefix(host + "/sap/opu/odata/sap/" + service) == true else { return nil }
        return try? await view.evaluateJavaScript("document.body.innerText") as? String
    }
}

/// Looks up the timetable link. `onDone` gets nil when that didn't work in time.
struct TimetableImport: View {
    let onDone: (String?) -> Void
    var body: some View { HiddenPage(url: KuLoket.feed, read: KuLoket.readLink, onDone: onDone) }
}

/// Looks up the exams. `onDone` gets nil when that didn't work in time.
struct ExamImport: View {
    let onDone: ([Exam]?) -> Void
    var body: some View { HiddenPage(url: KuLoket.exams, read: KuLoket.readExams, onDone: onDone) }
}

/// Logs in to Toledo's start page. `onDone` gets true when that worked.
struct PortalImport: View {
    let onDone: (Bool) -> Void
    var body: some View { HiddenPage(url: Toledo.portalLogin, read: Self.loggedIn) { onDone($0 == true) } }

    @MainActor
    private static func loggedIn(_ view: WKWebView) async -> Bool? {
        guard view.url?.absoluteString.hasPrefix(Toledo.portal + "/portal") == true else { return nil }
        return try? await view.evaluateJavaScript(Toledo.portalSignedInScript) as? Int == 200 ? true : nil
    }
}

/// Loads a page of KU Leuven out of sight. The site logs in by itself when the student has just
/// logged in to KU Leuven.
private struct HiddenPage<Value>: UIViewRepresentable {
    let url: String
    /// Gives nil while the page isn't the answer yet.
    let read: @MainActor (WKWebView) async -> Value?
    let onDone: (Value?) -> Void

    func makeCoordinator() -> Coordinator { Coordinator(read, onDone) }

    func makeUIView(context: Context) -> WKWebView {
        let view = WKWebView()
        view.navigationDelegate = context.coordinator
        view.load(URLRequest(url: URL(string: url)!))
        context.coordinator.giveUpLater()
        return view
    }

    func updateUIView(_ view: WKWebView, context: Context) {}

    static func dismantleUIView(_ view: WKWebView, coordinator: Coordinator) { coordinator.timeout?.cancel() }

    @MainActor
    final class Coordinator: NSObject, WKNavigationDelegate {
        private let read: @MainActor (WKWebView) async -> Value?
        private let onDone: (Value?) -> Void
        var timeout: Task<Void, Never>?

        init(_ read: @escaping @MainActor (WKWebView) async -> Value?, _ onDone: @escaping (Value?) -> Void) {
            self.read = read
            self.onDone = onDone
        }

        func giveUpLater() {
            timeout = Task {
                try? await Task.sleep(for: .seconds(45))
                if !Task.isCancelled { onDone(nil) }
            }
        }

        func webView(_ webView: WKWebView, didFinish navigation: WKNavigation!) {
            Task { if let value = await read(webView) { onDone(value) } }
        }
    }
}
