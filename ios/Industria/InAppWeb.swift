import QuickLook
import SwiftUI
import WebKit

/// A web page inside the app. The app uses the login cookies afterwards, but never reads what is
/// typed on the page. The address stays visible, so students can see whose page they log in on.
struct InAppWeb: View {
    let url: URL
    @Environment(AppModel.self) private var model
    @Environment(\.dismiss) private var dismiss
    @State private var host = ""
    @State private var loading = true
    @State private var file: URL?
    @State private var problem = false

    var body: some View {
        NavigationStack {
            WebPageView(url: url, host: $host, loading: $loading, onDone: { dismiss() }, onFile: open,
                            onTimetable: { link in dismiss(); Task { await model.timetableFound(link) } },
                            onPrintCredit: { model.printCreditFound($0) },
                            onExams: { dismiss(); model.examsFound($0, asked: true) })
                .ignoresSafeArea(edges: .bottom)
                .overlay(alignment: .top) { if loading { ProgressView().padding() } }
            .navigationTitle(host).navigationBarTitleDisplayMode(.inline)
            .toolbar { ToolbarItem(placement: .cancellationAction) { Button(t("Close", "Sluiten", "Fermer")) { dismiss() } } }
            .quickLookPreview($file)
            .alert(t("Couldn't download this file", "Kon dit bestand niet downloaden", "Impossible de télécharger ce fichier"), isPresented: $problem) { Button("OK", role: .cancel) {} }
        }
    }

    private func open(_ address: URL) {
        loading = true
        Task {
            do { file = try await model.toledo.download(address, videos: true) } catch { problem = true }
            loading = false
        }
    }

    /// Sites that open here, so that they share one login with the app. Others open in Safari's view.
    static func handles(_ url: URL) -> Bool {
        guard url.scheme == "https", let host = url.host else { return false }
        return ["industria.be", "kuleuven.be", "kuleuven.cloud", "alma.be", "outlook.office.com", "rondgezang.be", "academia-studentica.eu", "atlasleuven.be", "klaleuven.be"]
            .contains { host == $0 || host.hasSuffix("." + $0) }
    }

    /// True when `address` is the page that a login started with `start` ends on.
    static func loginFinished(_ start: URL, _ address: URL) -> Bool {
        switch start.absoluteString {
        case Toledo.login: return address.absoluteString.hasPrefix(Toledo.site + "/ultra")
        case Toledo.portalLogin: return address.absoluteString.hasPrefix(Toledo.portal + "/portal")
        case Archive.login: return address.absoluteString.hasPrefix(Archive.site)
        case Links.accountLogin: return address.absoluteString.hasPrefix(Links.mySignUps)
        default: return false
        }
    }

    /// The cookies a browser would send to `url`.
    static func cookieHeader(for url: URL) async -> String? {
        let found = await cookies(for: url)
        return found.isEmpty ? nil : found.map { "\($0.name)=\($0.value)" }.joined(separator: "; ")
    }

    static func cookies(for url: URL) async -> [HTTPCookie] {
        let host = url.host ?? "", path = url.path.isEmpty ? "/" : url.path
        return await WKWebsiteDataStore.default().httpCookieStore.allCookies().filter {
            let domain = $0.domain.trimmingCharacters(in: ["."])
            let domainFits = host == domain || ($0.domain.hasPrefix(".") && host.hasSuffix("." + domain))
            let folder = $0.path.hasSuffix("/") ? $0.path : $0.path + "/"
            return domainFits && (path == $0.path || path.hasPrefix(folder)) && (!$0.isSecure || url.scheme == "https")
        }
    }

    /// Ends the login for these sites and everything below them, and leaves other sites alone.
    static func eraseEverything() async {
        await WKWebsiteDataStore.default().removeData(ofTypes: WKWebsiteDataStore.allWebsiteDataTypes(), modifiedSince: .distantPast)
    }

    static func logOut(of sites: [String]) async {
        let store = WKWebsiteDataStore.default()
        func belongs(_ domain: String) -> Bool { sites.contains { domain == $0 || domain.hasSuffix("." + $0) } }
        for cookie in await store.httpCookieStore.allCookies() where belongs(cookie.domain.trimmingCharacters(in: ["."])) {
            await store.httpCookieStore.deleteCookie(cookie)
        }
        let types = WKWebsiteDataStore.allWebsiteDataTypes()
        await store.removeData(ofTypes: types, for: store.dataRecords(ofTypes: types).filter { belongs($0.displayName) })
    }
}

/// Opens a link only when an installed app has claimed it, such as KU Leuven Authenticator.
@MainActor
private func openInItsApp(_ url: URL) async -> Bool {
    await UIApplication.shared.open(url, options: [.universalLinksOnly: true])
}

private struct WebPageView: UIViewRepresentable {
    let url: URL
    @Binding var host: String
    @Binding var loading: Bool
    let onDone: () -> Void
    let onFile: (URL) -> Void
    let onTimetable: (String) -> Void
    let onPrintCredit: (String) -> Void
    let onExams: ([Exam]) -> Void

    func makeCoordinator() -> Coordinator { Coordinator(self) }

    func makeUIView(context: Context) -> WKWebView {
        let view = WKWebView()
        view.navigationDelegate = context.coordinator
        view.allowsBackForwardNavigationGestures = true
        view.load(URLRequest(url: url))
        return view
    }

    func updateUIView(_ view: WKWebView, context: Context) {}

    final class Coordinator: NSObject, WKNavigationDelegate {
        private let parent: WebPageView
        init(_ parent: WebPageView) { self.parent = parent }

        func webView(_ webView: WKWebView, decidePolicyFor action: WKNavigationAction) async -> WKNavigationActionPolicy {
            guard let url = action.request.url else { return .cancel }
            // The login page's link to the Authenticator.
            if action.navigationType == .linkActivated, webView.url?.host == "idp.kuleuven.be", url.scheme == "https",
               url.host != webView.url?.host, await openInItsApp(url) { return .cancel }
            if ["https", "about", "blob"].contains(url.scheme) {
                // Links that ask for a new window have no frame to load in.
                if action.targetFrame == nil { webView.load(action.request); return .cancel }
                return .allow
            }
            // Email links, bank apps and the authenticator. Plain http pages go to Safari.
            if action.targetFrame?.isMainFrame != false { await UIApplication.shared.open(url) }
            return .cancel
        }

        func webView(_ webView: WKWebView, decidePolicyFor response: WKNavigationResponse) async -> WKNavigationResponsePolicy {
            let header = (response.response as? HTTPURLResponse)?.value(forHTTPHeaderField: "Content-Disposition") ?? ""
            let download = !response.canShowMIMEType || header.lowercased().hasPrefix("attachment")
            guard download, response.isForMainFrame, let url = response.response.url, url.scheme == "https" else { return .allow }
            parent.onFile(url)
            return .cancel
        }

        func webView(_ webView: WKWebView, didStartProvisionalNavigation navigation: WKNavigation!) { parent.loading = true }

        func webView(_ webView: WKWebView, didCommit navigation: WKNavigation!) { parent.host = webView.url?.host ?? "" }

        func webView(_ webView: WKWebView, didFinish navigation: WKNavigation!) {
            parent.loading = false
            if let address = webView.url, InAppWeb.loginFinished(parent.url, address) {
                let checks = [Toledo.login: Toledo.signedInScript, Toledo.portalLogin: Toledo.portalSignedInScript, Archive.login: Archive.signedInScript]
                if let check = checks[parent.url.absoluteString] {
                    webView.evaluateJavaScript(check) { [parent] status, _ in if (status as? Int) == 200 { parent.onDone() } }
                } else {
                    parent.onDone()
                }
            }
            Task { if let link = await KuLoket.readLink(webView) { parent.onTimetable(link) } }
            Task { if let exams = await KuLoket.readExams(webView) { parent.onExams(exams) } }
            if parent.url.absoluteString == Links.print { Task { if let amount = await PrintCredit.read(webView) { parent.onPrintCredit(amount) } } }
        }

        func webView(_ webView: WKWebView, didFail navigation: WKNavigation!, withError error: Error) { parent.loading = false }

        func webView(_ webView: WKWebView, didFailProvisionalNavigation navigation: WKNavigation!, withError error: Error) {
            parent.loading = false
        }
    }
}
