import BackgroundTasks
import Observation
import UserNotifications

/// Notifications for what is new on Toledo. Only when the student turned them on. The iPhone decides
/// when the app may look, which can be much later than asked. The Android app has the same in ToledoNews.kt.
@MainActor
enum ToledoNews {
    /// Also in project.yml, because an iPhone only allows tasks that are listed there.
    nonisolated static let task = "be.industriaapp.toledo"
    /// With more updates than this at once, there is one notification for all of them.
    private static let maxSeparate = 3

    /// The updates that the student has seen or heard about, or nil before the first time.
    static var known: Set<String>? {
        get { (UserDefaults.standard.array(forKey: "toledoKnown") as? [String]).map(Set.init) }
        set { UserDefaults.standard.set(newValue.map(Array.init), forKey: "toledoKnown") }
    }

    /// When the app last asked to log in again.
    private static var loginAsked: Date? {
        get { UserDefaults.standard.object(forKey: "toledoLoginAsked") as? Date }
        set { UserDefaults.standard.set(newValue, forKey: "toledoLoginAsked") }
    }

    nonisolated static func fresh(_ updates: [ToledoUpdate], known: Set<String>?, now: Date) -> [ToledoUpdate] {
        guard let known else { return [] }
        // An old update can come back into the list when others disappear from it.
        let since = now.addingTimeInterval(-2 * 86_400)
        return updates.filter { !known.contains($0.id) && !$0.read && ($0.posted ?? .distantPast) > since }
    }

    static func schedule(_ on: Bool) {
        guard on else { return BGTaskScheduler.shared.cancel(taskRequestWithIdentifier: task) }
        let request = BGAppRefreshTaskRequest(identifier: task)
        request.earliestBeginDate = Date(timeIntervalSinceNow: 3600)
        try? BGTaskScheduler.shared.submit(request)
    }

    /// The iPhone starts this while the app is closed.
    static func check() async {
        let settings = Settings.saved
        guard settings.toledoNews else { return }
        schedule(true)
        Lang.use(settings.language)
        do {
            let updates = try await Toledo(cookies: { await InAppWeb.cookieHeader(for: $0) }).portal().updates
            // The student can have logged out or erased everything in the meantime.
            guard Settings.saved.toledoNews, let known, !Task.isCancelled else { return }
            show(fresh(updates, known: known, now: .now))
            self.known = Set(updates.map(\.id))
        } catch is NotSignedIn {
            // An iPhone can forget the login each time it closes the app, so not more than once a week.
            guard known != nil, (loginAsked ?? .distantPast) < Date(timeIntervalSinceNow: -7 * 86_400) else { return }
            loginAsked = .now
            notify("toledo-login", t("Log in to Toledo again", "Log opnieuw in bij Toledo", "Reconnecte-toi à Toledo"),
                   t("Then the app can tell you about new updates.", "Dan kan de app je nieuwe updates melden.", "L'appli pourra alors te signaler les nouveautés."))
        } catch {
            // No answer now. The app looks again later.
        }
    }

    private static func show(_ updates: [ToledoUpdate]) {
        if updates.count > maxSeparate {
            let courses = Set(updates.map(\.course)).filter { !$0.isEmpty }.sorted().joined(separator: ", ")
            notify("toledo-many", t("\(updates.count) new updates on Toledo", "\(updates.count) nieuwe updates op Toledo", "\(updates.count) nouveautés sur Toledo"), courses)
        } else {
            for update in updates { notify("toledo-\(update.id)", update.title, update.course) }
        }
    }

    private static func notify(_ id: String, _ title: String, _ text: String) {
        let content = UNMutableNotificationContent()
        content.title = title
        content.body = text
        content.sound = .default
        content.threadIdentifier = task
        UNUserNotificationCenter.current().add(UNNotificationRequest(identifier: id, content: content, trigger: nil))
    }
}

/// Notices that the student tapped a notification about Toledo.
@Observable
final class NotificationTaps: NSObject, UNUserNotificationCenterDelegate {
    static let shared = NotificationTaps()
    var toledo = false

    func userNotificationCenter(_ center: UNUserNotificationCenter, didReceive response: UNNotificationResponse,
                                withCompletionHandler done: @escaping () -> Void) {
        let toledo = response.notification.request.content.threadIdentifier == ToledoNews.task
        DispatchQueue.main.async {
            if toledo { self.toledo = true }
            done()
        }
    }
}
