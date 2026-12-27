import AVKit
import QuickLook
import SwiftUI

struct Video: Identifiable {
    let url: URL
    let name: String
    var id: URL { url }
}

/// Plays a video from Toledo without downloading it first. VideoScreen.kt does the same.
struct VideoView: View {
    let video: Video
    @Environment(AppModel.self) private var model
    @Environment(\.dismiss) private var dismiss
    @State private var player: AVPlayer?
    @State private var failed = false
    @State private var downloading = false
    @State private var problem = false
    @State private var file: URL?

    var body: some View {
        ZStack {
            Color.black.ignoresSafeArea()
            if failed {
                VStack(spacing: 12) {
                    Text(video.name).font(.headline)
                    Text(t("This video doesn't play here.", "Deze video speelt hier niet af.", "Cette vidéo ne se lit pas ici."))
                    if downloading { ProgressView().tint(.white) } else {
                        Button(t("Download and open it", "Downloaden en openen", "Télécharger et ouvrir")) { Task { await download() } }.buttonStyle(.borderedProminent)
                    }
                }
                .foregroundStyle(.white).multilineTextAlignment(.center).padding(24)
            } else if let player {
                VideoPlayer(player: player)
            } else {
                ProgressView().tint(.white)
            }
        }
        .safeAreaInset(edge: .top) {
            HStack {
                Button { dismiss() } label: { Label(t("Close", "Sluiten", "Fermer"), systemImage: "xmark").labelStyle(.iconOnly).font(.title2).padding(8) }
                Spacer()
            }
            .foregroundStyle(.white).padding(.horizontal, 12).background(.black)
        }
        .task { await load() }
        .onDisappear { player?.pause() }
        .quickLookPreview($file)
        .alert(t("Couldn't download this file", "Kon dit bestand niet downloaden", "Impossible de télécharger ce fichier"), isPresented: $problem) { Button("OK", role: .cancel) {} }
    }

    private func load() async {
        guard player == nil else { return }
        do {
            let url = try await model.toledo.stream(video.url)
            let asset = AVURLAsset(url: url, options: [AVURLAssetHTTPCookiesKey: await InAppWeb.cookies(for: url)])
            guard try await asset.load(.isPlayable) else { throw Web.Failure() }
            // Also with the iPhone on silent.
            try? AVAudioSession.sharedInstance().setCategory(.playback)
            let player = AVPlayer(playerItem: AVPlayerItem(asset: asset))
            self.player = player
            player.play()
        } catch {
            failed = !Task.isCancelled
        }
    }

    private func download() async {
        downloading = true
        do { file = try await model.toledo.download(video.url, name: video.name, videos: true) } catch { problem = true }
        downloading = false
    }
}
