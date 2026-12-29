import AVKit
import QuickLook
import SwiftUI

struct Video: Identifiable {
    let url: URL
    let name: String
    var id: URL { url }
}

/// Where the student stopped in each video, and how fast they like to watch. VideoActivity.kt has the same.
enum Watched {
    private static let edge = 10.0
    private static var defaults: UserDefaults { .standard }

    static var speed: Float {
        get { defaults.object(forKey: "videoSpeed") as? Float ?? 1 }
        set { defaults.set(newValue, forKey: "videoSpeed") }
    }

    private static var positions: [String: Double] {
        get { defaults.dictionary(forKey: "videoPositions") as? [String: Double] ?? [:] }
        set { defaults.set(newValue, forKey: "videoPositions") }
    }

    /// In seconds.
    static func position(_ url: URL) -> Double { positions[url.absoluteString] ?? 0 }

    /// A video that was hardly started or almost finished starts from the beginning the next time.
    static func stopped(_ url: URL, at position: Double, of duration: Double) {
        guard position.isFinite, duration.isFinite, duration > 0 else { return }
        let unfinished = position > edge && position < duration - max(edge, duration / 50)
        positions[url.absoluteString] = unfinished ? position : nil
    }

    static func clear() {
        defaults.removeObject(forKey: "videoSpeed")
        defaults.removeObject(forKey: "videoPositions")
    }
}

/// The media player. It plays a video without downloading it first. VideoScreen.kt does the same.
struct VideoView: View {
    let video: Video
    @Environment(AppModel.self) private var model
    @Environment(\.dismiss) private var dismiss
    @Environment(\.scenePhase) private var phase
    @State private var player: AVPlayer?
    @State private var failed = false
    @State private var downloading = false
    @State private var problem = false
    @State private var file: URL?
    @State private var attempt = 0
    @State private var signedOut = false
    @State private var sharing = false

    private var isRecording: Bool { Archive.recording(video.url) != nil }

    var body: some View {
        ZStack {
            Color.black.ignoresSafeArea()
            if failed {
                VStack(spacing: 12) {
                    if signedOut { Text(t("Log in to Toledo again, then open this video.", "Log opnieuw in bij Toledo en open deze video dan.", "Reconnecte-toi à Toledo, puis ouvre cette vidéo.")) } else {
                        Text(t("This video doesn't play here.", "Deze video speelt hier niet af.", "Cette vidéo ne se lit pas ici."))
                    }
                    Button(t("Try again", "Probeer opnieuw", "Réessayer")) { failed = false; attempt += 1 }.buttonStyle(.borderedProminent)
                    if isRecording {
                        Button(t("Open it in the browser", "Openen in de browser", "Ouvrir dans le navigateur")) { UIApplication.shared.open(video.url) }
                    } else if downloading { ProgressView().tint(.white) } else {
                        Button(t("Download and open it", "Downloaden en openen", "Télécharger et ouvrir")) { Task { await download() } }
                    }
                }
                .foregroundStyle(.white).multilineTextAlignment(.center).padding(24)
            } else if let player {
                PlayerView(player: player)
            } else {
                ProgressView().tint(.white).accessibilityIdentifier("loading")
            }
        }
        .safeAreaInset(edge: .top) {
            HStack {
                button(t("Close", "Sluiten", "Fermer"), "xmark") { dismiss() }
                Text(video.name).lineLimit(1).frame(maxWidth: .infinity, alignment: .leading)
                if player != nil { button(t("Share as MP4", "Delen als MP4", "Partager en MP4"), "square.and.arrow.up") { sharing = true } }
                // The site can show the teacher and the slides next to each other.
                if isRecording && !failed { button(t("Open it in the browser", "Openen in de browser", "Ouvrir dans le navigateur"), "arrow.up.right.square") { UIApplication.shared.open(video.url) } }
                button(t("Turn the screen", "Scherm draaien", "Tourner l'écran"), "rotate.right") { Orientation.turn() }
            }
            .foregroundStyle(.white).padding(.horizontal, 12).background(.black)
        }
        .task(id: attempt) { await load() }
        .onAppear { Orientation.allow(.allButUpsideDown) }
        .onChange(of: phase) { if phase != .active { stopped() } }
        .onDisappear {
            stopped()
            player?.pause()
            Orientation.allow(.portrait)
        }
        .sheet(isPresented: $sharing) { ShareVideo(video: video) }
        .quickLookPreview($file)
        .alert(t("Couldn't download this file", "Kon dit bestand niet downloaden", "Impossible de télécharger ce fichier"), isPresented: $problem) { Button("OK", role: .cancel) {} }
    }

    private func button(_ name: String, _ icon: String, _ action: @escaping () -> Void) -> some View {
        Button(action: action) { Label(name, systemImage: icon).labelStyle(.iconOnly).font(.title2).padding(8) }
    }

    private func stopped() {
        guard let player, let item = player.currentItem else { return }
        Watched.stopped(video.url, at: player.currentTime().seconds, of: item.duration.seconds)
        Watched.speed = player.defaultRate
    }

    /// Plays from the first address that works.
    private func load() async {
        guard player == nil else { return }
        var addresses: [URL] = []
        signedOut = false
        do { addresses = try await model.toledo.streams(video.url) } catch { signedOut = error is NotSignedIn }
        for url in addresses {
            guard let item = await ready(url) else { continue }
            if Task.isCancelled { return }
            // Also with the iPhone on silent.
            try? AVAudioSession.sharedInstance().setCategory(.playback, mode: .moviePlayback)
            try? AVAudioSession.sharedInstance().setActive(true)
            let start = Watched.position(video.url)
            if start > 0 { _ = await item.player.seek(to: CMTime(seconds: start, preferredTimescale: 600)) }
            item.player.defaultRate = Watched.speed
            player = item.player
            item.player.play()
            return
        }
        failed = !Task.isCancelled
    }

    /// A player that can start, or nil when the video doesn't play from `url`.
    private func ready(_ url: URL) async -> (player: AVPlayer, item: AVPlayerItem)? {
        let cookies = isRecording ? [] : await InAppWeb.cookies(for: url)
        let item = AVPlayerItem(asset: AVURLAsset(url: url, options: [AVURLAssetHTTPCookiesKey: cookies]))
        let title = AVMutableMetadataItem()
        title.identifier = .commonIdentifierTitle
        title.value = video.name as NSString
        title.extendedLanguageTag = "und"
        item.externalMetadata = [title]
        let player = AVPlayer(playerItem: item)
        // The screen can be off while a lecture goes on.
        player.audiovisualBackgroundPlaybackPolicy = .continuesIfPossible
        return await Self.starts(item) ? (player, item) : nil
    }

    /// Whether the player of `item` can start. Gives up after a while, so the next address gets a chance.
    /// An async sequence of the status misses the change to ready, so this looks at it now and then.
    static func starts(_ item: AVPlayerItem, within seconds: TimeInterval = 20) async -> Bool {
        let end = Date.now + seconds
        while item.status == .unknown, Date.now < end, !Task.isCancelled { try? await Task.sleep(for: .milliseconds(100)) }
        return item.status == .readyToPlay
    }

    private func download() async {
        downloading = true
        do { file = try await model.toledo.download(video.url, name: video.name, videos: true) } catch { problem = true }
        downloading = false
    }
}

/// Apple's own player, with its speeds, subtitles, AirPlay and small window over other apps.
private struct PlayerView: UIViewControllerRepresentable {
    let player: AVPlayer

    func makeUIViewController(context: Context) -> AVPlayerViewController {
        let view = AVPlayerViewController()
        view.player = player
        view.allowsPictureInPicturePlayback = true
        view.canStartPictureInPictureAutomaticallyFromInline = true
        return view
    }

    func updateUIViewController(_ view: AVPlayerViewController, context: Context) {}
}

/// The app only turns with the iPhone while a video is open.
@MainActor
enum Orientation {
    /// An iPad always turns.
    private static let usual: UIInterfaceOrientationMask = UIDevice.current.userInterfaceIdiom == .pad ? .all : .portrait
    fileprivate(set) static var allowed = usual

    private static var scene: UIWindowScene? { UIApplication.shared.connectedScenes.compactMap { $0 as? UIWindowScene }.first }

    static func allow(_ orientations: UIInterfaceOrientationMask) {
        guard usual == .portrait else { return }
        allowed = orientations
        update()
        if orientations == .portrait { scene?.requestGeometryUpdate(.iOS(interfaceOrientations: .portrait)) }
    }

    /// Also for students who keep their iPhone from turning by itself.
    static func turn() {
        guard let scene else { return }
        scene.requestGeometryUpdate(.iOS(interfaceOrientations: scene.interfaceOrientation.isLandscape ? .portrait : .landscapeRight))
    }

    private static func update() {
        for window in scene?.windows ?? [] {
            var shown = window.rootViewController
            while let view = shown {
                view.setNeedsUpdateOfSupportedInterfaceOrientations()
                shown = view.presentedViewController
            }
        }
    }
}

final class AppDelegate: NSObject, UIApplicationDelegate {
    func application(_ application: UIApplication, supportedInterfaceOrientationsFor window: UIWindow?) -> UIInterfaceOrientationMask { Orientation.allowed }
}
