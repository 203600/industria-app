import UIKit
import WebKit

/// The lesson recordings of a course, which KU Leuven keeps at Kaltura. Blackboard only links to their list, so
/// `GalleryReader` opens that page and gallery.js reads it. The Android app has the same in Gallery.kt.
enum Gallery {
    static let host = "kaltura-kaf.edu.kuleuven.cloud"

    /// What gallery.js gives back.
    struct Answer: Decodable {
        struct Item: Decodable { let id, title, length: String }
        let items: [Item]
        /// The page has more recordings to load.
        let more: Bool

        var recordings: [ContentItem] {
            items.map { item in
                let url = Archive.playerPage + item.id
                return ContentItem(id: url, title: item.title.isEmpty ? Gallery.untitled : item.title, html: "", kind: .link, url: url,
                                   length: item.length.isEmpty ? nil : item.length.hasPrefix("0") ? String(item.length.dropFirst()) : item.length)
            }
        }
    }

    static var untitled: String { t("Lesson recording", "Lesopname", "Enregistrement de cours") }

    /// Blackboard's place for the gallery, the same in every course. This passes the student's login on to Kaltura.
    static func link(_ courseId: String) -> String {
        "\(Toledo.site)/webapps/blackboard/execute/blti/launchPlacement?blti_placement_id=_83_1&course_id=\(courseId)&from_ultra=true"
    }

    static func answer(_ data: Data) -> Answer? { try? JSONDecoder().decode(Answer.self, from: data) }

    /// The player for the recording that a link or its settings lead to.
    static func player(_ link: String) -> String? {
        let entry = #/kaltura[^"'\s]*?(?:\/entryid\/|entry_id[=\/]|\/media\/(?:[^"'\s?#]*\/)?)([01]_[a-z0-9]{8})(?![a-z0-9])/#.ignoresCase()
        return link.replacingOccurrences(of: "\\/", with: "/").firstMatch(of: entry).map { Archive.playerPage + $0.1 }
    }

    static func picture(_ recording: String) -> URL? {
        URL(string: "https://cfvod.kaltura.com/p/2375821/sp/237582100/thumbnail/entry_id/\(recording)/width/480")
    }
}

/// Reads the lesson recordings of a course on a page that isn't shown, because only a browser gets past its login.
@MainActor
final class GalleryReader: NSObject, WKNavigationDelegate {
    private let kept: Kept
    private var problem: Error?

    init(kept: Kept) { self.kept = kept }

    /// What was read before.
    func saved(_ courseId: String) -> [ContentItem] { kept.data(Gallery.link(courseId)).flatMap(Gallery.answer)?.recordings ?? [] }

    func recordings(_ courseId: String) async throws -> [ContentItem] {
        let link = Gallery.link(courseId)
        let saved = kept.data(link).flatMap(Gallery.answer)
        if let saved, let date = kept.date(link), Date.now.timeIntervalSince(date) < 600 { return saved.recordings }
        do {
            let data = try await read(link)
            let recordings = Gallery.answer(data)?.recordings ?? []
            if !recordings.isEmpty { kept.keep(link, data) }
            return recordings
        } catch {
            if let saved, !Task.isCancelled { return saved.recordings }
            throw error
        }
    }

    private func read(_ link: String) async throws -> Data {
        guard let url = URL(string: link), let file = Bundle.main.url(forResource: "gallery", withExtension: "js") else { throw URLError(.badURL) }
        let script = try String(contentsOf: file, encoding: .utf8)
        let page = WKWebView(frame: CGRect(x: 0, y: 0, width: 390, height: 844))
        page.navigationDelegate = self
        page.isUserInteractionEnabled = false
        page.accessibilityElementsHidden = true
        // Outside a window, iOS can pause the page. Here it's behind the app.
        let window = UIApplication.shared.connectedScenes.compactMap { ($0 as? UIWindowScene)?.keyWindow }.first
        window?.insertSubview(page, at: 0)
        defer {
            page.stopLoading()
            page.removeFromSuperview()
        }
        page.load(URLRequest(url: url))

        var best: Data?, count = 0
        // How many seconds the list stayed the same, and how long the login page was there.
        var same = 0, login = 0
        for _ in 0..<60 {
            try await Task.sleep(for: .seconds(1))
            if let problem { throw problem }
            // KU Leuven often logs in again by itself, so the login page gets some time.
            if page.url?.host == "idp.kuleuven.be" {
                login += 1
                if login > 8 { throw NotSignedIn() }
            }
            guard page.url?.host == Gallery.host, let text = try? await page.evaluateJavaScript(script) as? String,
                  let answer = Gallery.answer(Data(text.utf8)) else { continue }
            if best == nil || answer.items.count > count {
                (best, count, same) = (Data(text.utf8), answer.items.count, 0)
            } else {
                same += 1
            }
            if let best, same >= (count == 0 ? 8 : answer.more ? 5 : 2) { return best }
        }
        guard let best, count > 0 else { throw SiteBusy() }
        return best
    }

    func webView(_ webView: WKWebView, didFailProvisionalNavigation navigation: WKNavigation!, withError error: Error) {
        // One page that makes way for the next is no problem.
        if (error as? URLError)?.code != .cancelled && (error as NSError).domain != "WebKitErrorDomain" { problem = error }
    }
}
