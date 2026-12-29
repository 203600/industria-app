import Observation
import PDFKit
import PencilKit
import SwiftUI

/// The pages of one note on the screen. Apple's PencilKit does the writing: one canvas covers all pages, which are
/// below each other. Typed text and pictures lie under the ink.
@MainActor
@Observable
final class NoteEditor: NSObject, PKCanvasViewDelegate, UIGestureRecognizerDelegate {
    private static let gap: CGFloat = 16

    private(set) var note: Note
    /// The number of the page in view.
    private(set) var page = 0
    private(set) var canUndo = false
    private(set) var canRedo = false
    /// Nothing was written yet.
    private(set) var empty: Bool
    private(set) var failed = false
    /// The student places text and pictures instead of writing.
    var arranging = false { didSet { if arranging != oldValue { arrange() } } }
    private(set) var selected: UUID?
    /// The text that the student is typing, new or not.
    var typing: NoteItem?
    /// Toledo has another version of the file.
    private(set) var newer: URL?

    @ObservationIgnored let canvas = PKCanvasView()
    @ObservationIgnored private let picker = PKToolPicker()
    @ObservationIgnored private let sheet = UIView()
    @ObservationIgnored private let shelf: NoteShelf
    @ObservationIgnored private var source: URL?
    @ObservationIgnored private var pdf: PDFDocument?
    @ObservationIgnored private var views: [Int: PageView] = [:]
    @ObservationIgnored private var pictures: [String: UIImage] = [:]
    @ObservationIgnored private var written: [Int: Data] = [:]
    /// It's in the list of notes. Opening a file doesn't make it a note yet.
    @ObservationIgnored private var kept: Bool
    @ObservationIgnored private var changed = false
    /// The app itself put this on the canvas, which PencilKit may tell later.
    @ObservationIgnored private var composed: PKDrawing?
    @ObservationIgnored private var saving: Task<Void, Never>?
    @ObservationIgnored private var size = CGSize.zero
    @ObservationIgnored private var dragged: (item: NoteItem, page: Int, start: CGPoint, resizing: Bool)?
    @ObservationIgnored private lazy var tap = UITapGestureRecognizer(target: self, action: #selector(tapped))
    @ObservationIgnored private lazy var drag = UIPanGestureRecognizer(target: self, action: #selector(dragging))
    @ObservationIgnored private let art = DispatchQueue(label: "pages")

    private var store: NoteStore { shelf.store }

    init(_ open: OpenNote, shelf: NoteShelf) {
        self.shelf = shelf
        let store = shelf.store, saved = store.find(open.id)
        kept = saved != nil
        let own = store.file(open.id)
        source = FileManager.default.fileExists(atPath: own.path) ? own : open.file
        pdf = source.flatMap { PDFDocument(url: $0) }
        var note = saved ?? Note(id: open.id, title: open.title, course: open.course, auto: open.auto, pages: pdf.map(PageArt.pages) ?? [NotePage(id: 0)])
        // Notes from before the app knew the course of every file.
        if note.course == nil { note.course = open.course }
        self.note = note
        empty = saved == nil
        super.init()
        if saved != nil, let file = open.file, source == own, !FileManager.default.contentsEqual(atPath: file.path, andPath: own.path) { newer = file }

        canvas.delegate = self
        canvas.backgroundColor = .clear
        canvas.isOpaque = false
        // On white paper, black ink has to stay black in dark mode.
        canvas.overrideUserInterfaceStyle = .light
        picker.colorUserInterfaceStyle = .light
        // The iPad's own setting says whether a finger also writes.
        canvas.drawingPolicy = .default
        canvas.alwaysBounceVertical = true
        canvas.contentInsetAdjustmentBehavior = .never
        canvas.accessibilityIdentifier = "canvas"
        sheet.isUserInteractionEnabled = false
        sheet.layer.anchorPoint = .zero
        canvas.insertSubview(sheet, at: 0)
        for gesture in [tap, drag] as [UIGestureRecognizer] {
            gesture.delegate = self
            gesture.isEnabled = false
            canvas.addGestureRecognizer(gesture)
        }
        drag.maximumNumberOfTouches = 1
        canvas.panGestureRecognizer.require(toFail: drag)
        for page in note.pages {
            let data = store.drawingData(note.id, page.id)
            written[page.id] = data
        }
        compose { [written] page in written[page].flatMap { try? PKDrawing(data: $0) } ?? PKDrawing() }
    }

    // MARK: Where the pages are

    private var frames: [CGRect] {
        var y: CGFloat = 0
        return note.pages.map { page in
            defer { y += PageArt.height(page) + Self.gap }
            return CGRect(x: 0, y: y, width: PageArt.width, height: PageArt.height(page))
        }
    }

    /// Puts the drawings of the pages below each other on the canvas.
    private func compose(_ drawing: (Int) -> PKDrawing) {
        var all = PKDrawing()
        for (page, frame) in zip(note.pages, frames) { all.append(drawing(page.id).transformed(using: CGAffineTransform(translationX: 0, y: frame.minY))) }
        composed = all
        canvas.drawing = all
    }

    /// The strokes of each page, by its id. A stroke belongs to the page where its middle is.
    private nonisolated static func split(_ drawing: PKDrawing, _ pages: [NotePage], _ frames: [CGRect]) -> [Int: PKDrawing] {
        var strokes = [[PKStroke]](repeating: [], count: frames.count)
        for stroke in drawing.strokes {
            let y = stroke.renderBounds.midY
            strokes[frames.firstIndex { y < $0.maxY + gap / 2 } ?? frames.count - 1].append(stroke)
        }
        var result: [Int: PKDrawing] = [:]
        for (i, page) in pages.enumerated() { result[page.id] = PKDrawing(strokes: strokes[i]).transformed(using: CGAffineTransform(translationX: 0, y: -frames[i].minY)) }
        return result
    }

    /// The view has this size now, also after turning the iPad.
    func layout(_ size: CGSize) {
        guard size.width > 0, size.height > 0, size != self.size else { return }
        let first = self.size == .zero, page = self.page, wider = size.width != self.size.width
        self.size = size
        canvas.frame = CGRect(origin: .zero, size: size)
        let fit = max(0.2, (size.width - 24) / PageArt.width)
        canvas.minimumZoomScale = fit * 0.4
        canvas.maximumZoomScale = fit * 6
        if wider {
            canvas.zoomScale = fit
            measure()
            go(to: first ? 0 : page, animated: false)
        }
        measure()
    }

    private func measure() {
        let zoom = canvas.zoomScale, height = frames.last?.maxY ?? 0
        canvas.contentSize = CGSize(width: PageArt.width * zoom, height: height * zoom)
        let side = max(0, (size.width - PageArt.width * zoom) / 2)
        // The tools float over the bottom of the screen.
        canvas.contentInset = UIEdgeInsets(top: 12, left: side, bottom: 140, right: side)
        sheet.transform = CGAffineTransform(scaleX: zoom, y: zoom)
        sheet.layer.position = .zero
        show()
    }

    func go(to page: Int, animated: Bool = true) {
        guard frames.indices.contains(page) else { return }
        canvas.setContentOffset(CGPoint(x: -canvas.contentInset.left, y: frames[page].minY * canvas.zoomScale - canvas.contentInset.top), animated: animated)
    }

    func scrollViewDidScroll(_ view: UIScrollView) { show() }
    func scrollViewDidZoom(_ view: UIScrollView) { measure() }
    func scrollViewDidEndZooming(_ view: UIScrollView, with child: UIView?, atScale scale: CGFloat) { show(sharp: true) }

    /// Has views for the pages that are in sight, or almost.
    private func show(sharp: Bool = false) {
        guard size != .zero else { return }
        let zoom = canvas.zoomScale, frames = frames
        let seen = CGRect(x: canvas.contentOffset.x / zoom, y: canvas.contentOffset.y / zoom, width: size.width / zoom, height: size.height / zoom)
        let near = seen.insetBy(dx: -PageArt.width, dy: -seen.height / 2)
        var shown = Set<Int>()
        for (page, frame) in zip(note.pages, frames) where frame.intersects(near) {
            shown.insert(page.id)
            let view = views[page.id] ?? PageView()
            if views[page.id] == nil {
                views[page.id] = view
                sheet.addSubview(view)
            }
            if view.frame != frame { view.frame = frame }
            view.show(page.items, selected: arranging ? selected : nil, picture: picture)
            // A sharper picture only comes once the zooming stops.
            let scale = min(4, max(1, zoom) * max(2, canvas.traitCollection.displayScale))
            if view.page?.pdf != page.pdf || view.page?.paper != page.paper || view.page?.ratio != page.ratio || view.source != source || (sharp || view.scale == 0) && view.scale != scale {
                (view.page, view.scale, view.source) = (page, scale, source)
                let pdf = pdf
                art.async {
                    let format = UIGraphicsImageRendererFormat()
                    format.scale = scale
                    let image = UIGraphicsImageRenderer(size: frame.size, format: format).image { PageArt.background(page, pdf, in: $0.cgContext) }
                    DispatchQueue.main.async { if view.page == page && view.scale == scale { view.paper.image = image } }
                }
            }
        }
        for (id, view) in views where !shown.contains(id) {
            view.removeFromSuperview()
            views[id] = nil
        }
        let middle = seen.minY + seen.height / 3
        let now = frames.firstIndex { middle < $0.maxY + Self.gap } ?? frames.count - 1
        if now != page { page = now }
    }

    // MARK: Writing

    /// The tools appear once the canvas is on the screen.
    func start() {
        guard !arranging, canvas.window != nil else { return }
        picker.addObserver(canvas)
        picker.setVisible(true, forFirstResponder: canvas)
        canvas.becomeFirstResponder()
    }

    func canvasViewDrawingDidChange(_ view: PKCanvasView) {
        if view.drawing == composed { return }
        composed = nil
        touch()
    }

    /// Something changed, so it has to be saved.
    private func touch() {
        changed = true
        empty = false
        saving?.cancel()
        saving = Task { [weak self] in
            try? await Task.sleep(for: .seconds(1))
            if !Task.isCancelled { self?.save() }
        }
        // PencilKit only tells its undo manager afterwards.
        DispatchQueue.main.async { self.updateUndo() }
    }

    private func updateUndo() {
        canUndo = canvas.undoManager?.canUndo == true
        canRedo = canvas.undoManager?.canRedo == true
    }

    func undo() {
        canvas.undoManager?.undo()
        updateUndo()
    }

    func redo() {
        canvas.undoManager?.redo()
        updateUndo()
    }

    func save() {
        guard changed else { return }
        changed = false
        note.changed = .now
        note.rename()
        do {
            try store.save(note, pdf: source)
            for (id, drawing) in Self.split(canvas.drawing, note.pages, frames) {
                let data = drawing.dataRepresentation()
                if data == written[id] || drawing.strokes.isEmpty && written[id] == nil { continue }
                try store.save(note.id, page: id, data)
                written[id] = data
            }
            kept = true
            failed = false
        } catch {
            changed = true
            failed = true
        }
        shelf.load()
    }

    func close() {
        saving?.cancel()
        save()
        picker.setVisible(false, forFirstResponder: canvas)
        canvas.resignFirstResponder()
        canvas.undoManager?.removeAllActions()
    }

    func rename(_ title: String) {
        note.title = title
        note.auto = false
        if kept { changed = true; save() } else { touch() }
    }

    // MARK: Pages

    /// Changing the pages moves the ink, so there's no way back with undo.
    private func pages(_ change: (inout Note) -> Void) {
        let drawings = Self.split(canvas.drawing, note.pages, frames)
        change(&note)
        compose { drawings[$0] ?? PKDrawing() }
        canvas.undoManager?.removeAllActions()
        selected = nil
        measure()
        touch()
    }

    func addPage(_ paper: Paper) {
        let at = page
        pages { $0.addPage(after: at, paper) }
        go(to: at + 1)
    }

    func setPaper(_ paper: Paper) {
        note.pages[page].paper = paper
        show()
        touch()
    }

    var canDeletePage: Bool { note.pages.count > 1 }

    func deletePage() {
        guard canDeletePage else { return }
        let at = page
        pages { $0.pages.remove(at: at) }
    }

    /// Takes everything off the page in view.
    func clearPage() {
        let frame = frames[page], id = note.pages[page].id
        let kept = canvas.drawing.strokes.filter { !($0.renderBounds.midY >= frame.minY - Self.gap / 2 && $0.renderBounds.midY < frame.maxY + Self.gap / 2) }
        if kept.count != canvas.drawing.strokes.count {
            let before = canvas.drawing
            replace(PKDrawing(strokes: kept), before)
        }
        change(id) { $0 = [] }
    }

    /// Changes the ink in a way that undo can take back.
    private func replace(_ drawing: PKDrawing, _ before: PKDrawing) {
        canvas.undoManager?.registerUndo(withTarget: self) { editor in MainActor.assumeIsolated { editor.replace(before, drawing) } }
        canvas.drawing = drawing
        touch()
    }

    func useNewer() {
        guard let file = newer, let pdf = PDFDocument(url: file) else { return }
        let written = Set(Self.split(canvas.drawing, note.pages, frames).filter { !$0.value.strokes.isEmpty }.keys)
        do {
            try store.replaceFile(note.id, with: file)
        } catch {
            failed = true
            return
        }
        self.pdf = pdf
        newer = nil
        views.values.forEach { $0.removeFromSuperview() }
        views = [:]
        pages { $0.fit(PageArt.ratios(pdf), written: written) }
    }

    // MARK: Text and pictures

    private func arrange() {
        // One finger scrolls then, also for students who write with it.
        canvas.drawingPolicy = arranging ? .pencilOnly : .default
        canvas.drawingGestureRecognizer.isEnabled = !arranging
        (tap.isEnabled, drag.isEnabled) = (arranging, arranging)
        if arranging {
            picker.setVisible(false, forFirstResponder: canvas)
        } else {
            selected = nil
            start()
        }
        show()
    }

    func picture(_ name: String) -> UIImage? {
        if let picture = pictures[name] { return picture }
        pictures[name] = UIImage(contentsOfFile: store.picture(note.id, name).path)
        return pictures[name]
    }

    /// Changes the text and pictures of the pages, in a way that undo can take back.
    private func set(_ items: [Int: [NoteItem]]) {
        let before = Dictionary(uniqueKeysWithValues: note.pages.map { ($0.id, $0.items) })
        canvas.undoManager?.registerUndo(withTarget: self) { editor in MainActor.assumeIsolated { editor.set(before) } }
        for i in note.pages.indices { note.pages[i].items = items[note.pages[i].id] ?? [] }
        if let selected, !note.pages.contains(where: { $0.items.contains { $0.id == selected } }) { self.selected = nil }
        note.rename()
        show()
        touch()
    }

    private func change(_ page: Int, _ change: (inout [NoteItem]) -> Void) {
        var all = Dictionary(uniqueKeysWithValues: note.pages.map { ($0.id, $0.items) })
        change(&all[page, default: []])
        set(all)
    }

    var selectedItem: NoteItem? { note.pages.lazy.flatMap(\.items).first { $0.id == self.selected } }

    private func owner(_ item: UUID) -> Int? { note.pages.first { $0.items.contains { $0.id == item } }?.id }

    /// Puts the typed text on the page, or changes it. An empty text goes away.
    func put(_ item: NoteItem) {
        guard let page = owner(item.id) ?? typingPage else { return }
        var item = item
        item.frame.size = PageArt.textSize(item)
        let blank = item.text?.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty != false
        change(page) { items in
            if let i = items.firstIndex(where: { $0.id == item.id }) {
                if blank { items.remove(at: i) } else { items[i] = item }
            } else if !blank { items.append(item) }
        }
        if !blank { selected = item.id }
        show()
    }

    @ObservationIgnored private var typingPage: Int?

    /// Adds a photo to the page in view.
    func add(_ data: Data) -> Bool {
        guard let whole = UIImage(data: data) else { return false }
        let smaller = max(1, max(whole.size.width, whole.size.height) / 1600)
        let size = CGSize(width: whole.size.width / smaller, height: whole.size.height / smaller), format = UIGraphicsImageRendererFormat()
        format.scale = 1
        let image = UIGraphicsImageRenderer(size: size, format: format).image { _ in whole.draw(in: CGRect(origin: .zero, size: size)) }
        let name = "picture-\(UUID().uuidString)"
        do {
            try store.save(note, pdf: source)
            guard let png = image.pngData() else { return false }
            try png.write(to: store.picture(note.id, name), options: .atomic)
        } catch { return false }
        pictures[name] = image
        let width = size.width >= size.height ? PageArt.width / 2 : PageArt.width / 3
        let item = NoteItem(picture: name, frame: CGRect(x: (PageArt.width - width) / 2, y: 80, width: width, height: width * size.height / size.width))
        change(note.pages[page].id) { $0.append(item) }
        arranging = true
        selected = item.id
        show()
        return true
    }

    func deleteSelected() {
        guard let selected, let page = owner(selected) else { return }
        change(page) { $0.removeAll { $0.id == selected } }
    }

    /// Another colour or size for the selected text.
    func restyle(_ style: (inout NoteItem) -> Void) {
        guard var item = selectedItem, item.text != nil, let page = owner(item.id) else { return }
        style(&item)
        item.frame.size = PageArt.textSize(item)
        change(page) { items in items = items.map { $0.id == item.id ? item : $0 } }
    }

    private func spot(_ gesture: UIGestureRecognizer) -> (page: Int, at: CGPoint)? {
        let at = gesture.location(in: sheet)
        return frames.firstIndex { $0.contains(at) }.map { ($0, CGPoint(x: at.x, y: at.y - frames[$0].minY)) }
    }

    private func item(_ page: Int, _ at: CGPoint) -> NoteItem? { note.pages[page].items.last { $0.frame.insetBy(dx: -10, dy: -10).contains(at) } }

    private func onHandle(_ item: NoteItem, _ at: CGPoint) -> Bool {
        item.picture != nil && item.id == selected && hypot(at.x - item.frame.maxX, at.y - item.frame.maxY) < 30
    }

    @objc private func tapped() {
        guard let (page, at) = spot(tap) else { return }
        typingPage = note.pages[page].id
        if let item = item(page, at) {
            // The second tap on a text changes it.
            if item.id == selected, item.text != nil { typing = item }
            selected = item.id
        } else if selected != nil {
            selected = nil
        } else {
            let last = note.pages.flatMap(\.items).last { $0.text != nil }
            typing = NoteItem(text: "", frame: CGRect(x: min(at.x, PageArt.width - 120), y: at.y - 14, width: 0, height: 0), size: last?.size ?? 22, color: last?.color ?? 0x111111)
        }
        show()
    }

    func gestureRecognizerShouldBegin(_ gesture: UIGestureRecognizer) -> Bool {
        guard gesture === drag else { return true }
        guard let (page, at) = spot(drag) else { return false }
        return item(page, at) != nil || note.pages[page].items.contains { onHandle($0, at) }
    }

    @objc private func dragging() {
        let at = drag.location(in: sheet)
        switch drag.state {
        case .began:
            guard let (page, place) = spot(drag) else { return }
            let held = note.pages[page].items.last { onHandle($0, place) }
            guard let item = held ?? item(page, place) else { return }
            selected = item.id
            dragged = (item, note.pages[page].id, at, held != nil)
        case .changed, .ended:
            guard let dragged, let page = note.pages.first(where: { $0.id == dragged.page }) else { return }
            var item = dragged.item
            let dx = at.x - dragged.start.x, dy = at.y - dragged.start.y
            if dragged.resizing {
                let width = min(max(40, item.frame.width + dx), PageArt.width - item.frame.minX)
                item.frame.size = CGSize(width: width, height: width * item.frame.height / item.frame.width)
            } else {
                // Some of it always stays on the page.
                item.frame.origin.x = min(max(item.frame.minX + dx, 30 - item.frame.width), PageArt.width - 30)
                item.frame.origin.y = min(max(item.frame.minY + dy, 30 - item.frame.height), PageArt.height(page) - 30)
            }
            if drag.state == .ended {
                self.dragged = nil
                change(dragged.page) { items in items = items.map { $0.id == item.id ? item : $0 } }
            } else {
                views[dragged.page]?.show(page.items.map { $0.id == item.id ? item : $0 }, selected: selected, picture: picture)
            }
        default:
            dragged = nil
            show()
        }
    }

    // MARK: Pictures of the pages

    /// What is on the pages now, for another thread.
    private func copy() -> (Note, URL?, [Int: PKDrawing], [String: UIImage]) {
        for name in note.pages.flatMap(\.items).compactMap(\.picture) { _ = picture(name) }
        return (note, source, Self.split(canvas.drawing, note.pages, frames), pictures)
    }

    func thumbnail(_ number: Int) async -> UIImage? {
        let (note, source, drawings, pictures) = copy()
        guard note.pages.indices.contains(number) else { return nil }
        return await Task.detached {
            PageArt.thumbnail(note.pages[number], source.flatMap { PDFDocument(url: $0) }, drawings[note.pages[number].id] ?? PKDrawing(), width: 180) { pictures[$0] }
        }.value
    }

    /// The note as a PDF, to share.
    func export() async throws -> URL {
        let (note, source, drawings, pictures) = copy()
        return try await Task.detached {
            let folder = URL.cachesDirectory.appending(path: "downloads/note-\(note.id)")
            try? FileManager.default.removeItem(at: folder)
            try FileManager.default.createDirectory(at: folder, withIntermediateDirectories: true)
            let target = folder.appending(path: Toledo.safeName(note.title) + ".pdf")
            try PageArt.write(note, source.flatMap { PDFDocument(url: $0) }, to: target, drawing: { drawings[$0] ?? PKDrawing() }) { pictures[$0] }
            return target
        }.value
    }
}

/// The paper of one page, with its typed text and pictures.
private final class PageView: UIView {
    let paper = UIImageView()
    var page: NotePage?
    var scale: CGFloat = 0
    var source: URL?
    private let front = ItemsView()

    init() {
        super.init(frame: .zero)
        backgroundColor = .white
        paper.contentMode = .scaleToFill
        front.backgroundColor = .clear
        front.isOpaque = false
        front.contentMode = .redraw
        front.isHidden = true
        for view in [paper, front] as [UIView] {
            view.autoresizingMask = [.flexibleWidth, .flexibleHeight]
            addSubview(view)
        }
    }

    required init?(coder: NSCoder) { nil }

    func show(_ items: [NoteItem], selected: UUID?, picture: @escaping (String) -> UIImage?) {
        guard front.items != items || front.selected != selected else { return }
        (front.items, front.selected, front.picture) = (items, selected, picture)
        front.isAccessibilityElement = items.contains { $0.text != nil }
        front.accessibilityLabel = items.compactMap(\.text).joined(separator: "\n")
        // An empty one takes no memory.
        front.isHidden = items.isEmpty
        front.setNeedsDisplay()
    }

    private final class ItemsView: UIView {
        var items: [NoteItem] = []
        var selected: UUID?
        var picture: (String) -> UIImage? = { _ in nil }

        override init(frame: CGRect) {
            super.init(frame: frame)
            // Sharp enough to zoom in on.
            contentScaleFactor = 3
        }

        required init?(coder: NSCoder) { nil }

        override func draw(_ area: CGRect) {
            PageArt.draw(items, picture: picture)
            guard let item = items.first(where: { $0.id == selected }) else { return }
            UIColor.systemBlue.setStroke()
            let box = UIBezierPath(rect: item.frame.insetBy(dx: -4, dy: -4))
            box.lineWidth = 1.5
            box.setLineDash([6, 4], count: 2, phase: 0)
            box.stroke()
            guard item.picture != nil else { return }
            UIColor.systemBlue.setFill()
            UIBezierPath(ovalIn: CGRect(x: item.frame.maxX - 9, y: item.frame.maxY - 9, width: 18, height: 18)).fill()
        }
    }
}
