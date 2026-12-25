import SwiftUI

/// The photos of one album.
struct AlbumView: View {
    let url: URL
    @State private var album: Album
    @State private var photos: [Photo] = []
    @State private var done = false
    @State private var failed = false
    @State private var loading = false
    @State private var open: Int?
    @State private var page: WebPage?

    init(url: URL) {
        self.url = url
        _album = State(initialValue: Album(url))
    }

    private func more() async {
        if loading || done { return }
        loading = true
        failed = false
        do {
            let part = try await album.next()
            // An album that changes while it is read can repeat a photo.
            photos += part.filter { !photos.contains($0) }
            done = part.isEmpty
        } catch {
            if !Task.isCancelled { failed = true }
        }
        loading = false
    }

    var body: some View {
        ScrollView {
            LazyVGrid(columns: Array(repeating: GridItem(.flexible(), spacing: 3), count: 3), spacing: 3) {
                ForEach(Array(photos.enumerated()), id: \.element) { index, photo in
                    Button { open = index } label: {
                        Color.card.aspectRatio(1, contentMode: .fit)
                            .overlay { AsyncImage(url: photo.small) { $0.resizable().scaledToFill() } placeholder: { Color.clear } }
                            .clipped().contentShape(Rectangle())
                    }
                    .buttonStyle(.plain).accessibilityLabel(t("Photo \(index + 1)", "Foto \(index + 1)", "Photo \(index + 1)"))
                }
            }
            if failed {
                VStack(alignment: .leading, spacing: 10) {
                    Text(t("Couldn't load the photos. Check your connection and try again.", "Kon de foto's niet laden. Controleer je verbinding en probeer opnieuw.", "Impossible de charger les photos. Vérifie ta connexion et réessaie.")).foregroundStyle(.secondary)
                    HStack {
                        Button(t("Try again", "Opnieuw proberen", "Réessayer")) { Task { await more() } }
                        Button(t("Open the website", "Open de website", "Ouvrir le site")) { page = WebPage(url: url) }
                    }
                    .buttonStyle(.bordered)
                }
                .padding(20)
            } else if !done {
                // Lazy, so it asks for more photos only when it comes on screen.
                LazyVStack { ProgressView().padding(24).onAppear { Task { await more() } }.id(photos.count) }
            }
        }
        .background(Color.page)
        .navigationTitle(photos.isEmpty ? "" : album.title).navigationBarTitleDisplayMode(.inline)
        .opens($page)
        .fullScreenCover(isPresented: Binding(get: { open != nil }, set: { if !$0 { open = nil } })) { viewer }
    }

    private var viewer: some View {
        TabView(selection: Binding(get: { open ?? 0 }, set: { if open != nil { open = $0 } })) {
            ForEach(Array(photos.enumerated()), id: \.offset) { index, photo in
                LargePhoto(url: photo.large).ignoresSafeArea().tag(index)
                    .accessibilityElement().accessibilityLabel(t("Photo \(index + 1)", "Foto \(index + 1)", "Photo \(index + 1)"))
            }
        }
        .tabViewStyle(.page(indexDisplayMode: .never))
        .background(Color.black.ignoresSafeArea())
        .overlay(alignment: .topTrailing) {
            Button(t("Close", "Sluiten", "Fermer"), systemImage: "xmark") { open = nil }
                .labelStyle(.iconOnly).font(.title3).foregroundStyle(.white).padding(12).background(.black.opacity(0.5), in: Circle()).padding(16)
        }
        .onChange(of: open) { _, index in
            if let index, index >= photos.count - 3 { Task { await more() } }
        }
    }
}

private struct LargePhoto: View {
    let url: URL
    @State private var image: UIImage?

    var body: some View {
        ZStack {
            Color.black
            if let image { ZoomableImage(image: image) } else { ProgressView().tint(.white) }
        }
        .task {
            if image == nil, let (data, _) = try? await URLSession.shared.data(from: url) { image = UIImage(data: data) }
        }
    }
}

/// Pinch or double-tap to zoom.
private struct ZoomableImage: UIViewRepresentable {
    let image: UIImage

    func makeUIView(context: Context) -> ZoomView { ZoomView(image) }
    func updateUIView(_ view: ZoomView, context: Context) {}

    final class ZoomView: UIScrollView, UIScrollViewDelegate {
        private let picture: UIImageView

        init(_ image: UIImage) {
            picture = UIImageView(image: image)
            super.init(frame: .zero)
            picture.contentMode = .scaleAspectFit
            addSubview(picture)
            delegate = self
            maximumZoomScale = 4
            showsHorizontalScrollIndicator = false
            showsVerticalScrollIndicator = false
            contentInsetAdjustmentBehavior = .never
            let tap = UITapGestureRecognizer(target: self, action: #selector(toggle))
            tap.numberOfTapsRequired = 2
            addGestureRecognizer(tap)
        }

        required init?(coder: NSCoder) { fatalError("Not used") }

        override func layoutSubviews() {
            super.layoutSubviews()
            if zoomScale == 1, picture.frame.size != bounds.size {
                picture.frame = CGRect(origin: .zero, size: bounds.size)
                contentSize = bounds.size
            }
        }

        func viewForZooming(in scrollView: UIScrollView) -> UIView? { picture }

        @objc private func toggle(_ tap: UITapGestureRecognizer) {
            if zoomScale > 1 { return setZoomScale(1, animated: true) }
            let point = tap.location(in: picture), size = CGSize(width: bounds.width / 2.5, height: bounds.height / 2.5)
            zoom(to: CGRect(x: point.x - size.width / 2, y: point.y - size.height / 2, width: size.width, height: size.height), animated: true)
        }
    }
}
