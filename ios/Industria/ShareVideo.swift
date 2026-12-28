import SwiftUI

/// Downloads a video and hands it to the iPhone's share menu. ShareVideo.kt does the same.
struct ShareVideo: View {
    let video: Video
    @Environment(AppModel.self) private var model
    @Environment(\.dismiss) private var dismiss
    @State private var versions: [VideoFile]?
    @State private var chosen: VideoFile?
    @State private var transfer = Transfer()
    @State private var file: URL?
    @State private var problem: String?

    var body: some View {
        VStack(alignment: .leading, spacing: 14) {
            Text(t("Share this video", "Deze video delen", "Partager cette vidéo")).font(.title2.bold())
            if let problem {
                Text(problem)
            } else if let file {
                Text(t("The video is ready.", "De video is klaar.", "La vidéo est prête."))
                ShareLink(item: file) { Text(t("Share", "Delen", "Partager")).frame(maxWidth: .infinity) }
                    .buttonStyle(.borderedProminent).controlSize(.large)
            } else if let chosen {
                TimelineView(.periodic(from: .now, by: 0.5)) { _ in
                    let bytes = transfer.bytes
                    VStack(alignment: .leading, spacing: 8) {
                        Text(t("Downloading: \(size(bytes)) of \(size(chosen.size))", "Downloaden: \(size(bytes)) van \(size(chosen.size))", "Téléchargement : \(size(bytes)) sur \(size(chosen.size))"))
                        ProgressView(value: chosen.size > 0 ? min(1, Double(bytes) / Double(chosen.size)) : 0)
                    }
                }
            } else {
                Text(t("The app downloads the video first. Lessons are meant for your own study, so only pass one on when the teacher agrees.",
                       "De app downloadt de video eerst. Lessen zijn bedoeld voor je eigen studie, dus geef er enkel een door als de docent akkoord is.",
                       "L'app télécharge d'abord la vidéo. Les cours sont destinés à ton étude personnelle : n'en transmets un qu'avec l'accord de l'enseignant."))
                    .foregroundStyle(.secondary).fixedSize(horizontal: false, vertical: true)
                if let versions {
                    ForEach(versions) { version in
                        Button { chosen = version } label: { Text(label(version, versions)).frame(maxWidth: .infinity) }
                            .buttonStyle(.bordered).controlSize(.large)
                    }
                } else {
                    ProgressView().frame(maxWidth: .infinity)
                }
            }
            Button(file == nil && problem == nil ? t("Cancel", "Annuleren", "Annuler") : t("Close", "Sluiten", "Fermer")) { dismiss() }
                .frame(maxWidth: .infinity)
        }
        .padding(24).frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .top)
        .presentationDetents([.medium, .large])
        // A swipe shouldn't stop a long download.
        .interactiveDismissDisabled(chosen != nil && file == nil && problem == nil)
        .task(id: chosen) { await load() }
    }

    private func label(_ version: VideoFile, _ all: [VideoFile]) -> String {
        let name = all.count == 1 ? version.type : version == all.first ? t("Sharp \(version.type)", "Scherpe \(version.type)", "\(version.type) net") : t("Small \(version.type)", "Kleine \(version.type)", "Petit \(version.type)")
        return version.size > 0 ? "\(name) · \(size(version.size))" : name
    }

    private func size(_ bytes: Int64) -> String { bytes.formatted(.byteCount(style: .file)) }

    private func load() async {
        do {
            if let chosen { file = try await model.toledo.download(chosen, transfer) } else { versions = try await model.toledo.versions(video) }
        } catch {
            if Task.isCancelled { return }
            problem = error is NoRoom ? t("There isn't enough free space on your iPhone.", "Er is niet genoeg vrije ruimte op je iPhone.", "Il n'y a pas assez d'espace libre sur ton iPhone.")
                : error is NotSignedIn ? t("Log in to Toledo again, then share this video.", "Log opnieuw in bij Toledo en deel deze video dan.", "Reconnecte-toi à Toledo, puis partage cette vidéo.")
                : t("Couldn't download this video.", "Kon deze video niet downloaden.", "Impossible de télécharger cette vidéo.")
        }
    }
}

/// A video as a file to share. `name` ends in its type. The `size` is in bytes, or 0 when the site doesn't say.
struct VideoFile: Identifiable, Hashable {
    let url: URL
    let name: String
    let size: Int64
    var id: URL { url }

    var type: String {
        let ending = (name as NSString).pathExtension
        return ending.isEmpty ? "MP4" : ending.uppercased()
    }
}

/// How far a download is. iOS doesn't report this by itself for downloads that a task waits for.
final class Transfer: NSObject, URLSessionTaskDelegate, @unchecked Sendable {
    private let lock = NSLock()
    private var task: URLSessionTask?

    var bytes: Int64 { lock.withLock { task?.countOfBytesReceived ?? 0 } }

    func urlSession(_ session: URLSession, didCreateTask task: URLSessionTask) { lock.withLock { self.task = task } }

    // Toledo follows redirects itself, so that cookies only go to their own site.
    func urlSession(_ session: URLSession, task: URLSessionTask, willPerformHTTPRedirection response: HTTPURLResponse, newRequest request: URLRequest) async -> URLRequest? { nil }
}
