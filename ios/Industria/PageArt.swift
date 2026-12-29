import PDFKit
import PencilKit
import UIKit

/// Draws the pages of a note: for the screen, for the overview and for a PDF to share. All places on a page are in
/// units of which `width` fit next to each other.
struct PageArt {
    static let width: CGFloat = 768

    static func height(_ page: NotePage) -> CGFloat { width * page.ratio }

    /// The size of a page as people see it, also when it is turned.
    static func size(_ page: PDFPage) -> CGSize {
        let box = page.bounds(for: .cropBox).size
        return page.rotation % 180 == 0 ? box : CGSize(width: box.height, height: box.width)
    }

    static func ratios(_ pdf: PDFDocument) -> [Double] {
        (0..<pdf.pageCount).map { number in
            guard let size = pdf.page(at: number).map(Self.size), size.width > 0, size.height > 0 else { return NotePage.a4 }
            return size.height / size.width
        }
    }

    static func pages(_ pdf: PDFDocument) -> [NotePage] { ratios(pdf).enumerated().map { NotePage(id: $0, pdf: $0, ratio: $1) } }

    /// The page of the file, or the lines of an empty page, in a context whose units are those of the page.
    static func background(_ page: NotePage, _ pdf: PDFDocument?, in context: CGContext) {
        let height = height(page)
        context.setFillColor(UIColor.white.cgColor)
        context.fill(CGRect(x: 0, y: 0, width: width, height: height))
        if let number = page.pdf {
            guard let source = pdf?.page(at: number) else { return }
            let size = size(source)
            context.saveGState()
            context.translateBy(x: 0, y: height)
            context.scaleBy(x: width / size.width, y: -height / size.height)
            source.draw(with: .cropBox, to: context)
            context.restoreGState()
            return
        }
        let color = UIColor(red: 0.72, green: 0.78, blue: 0.88, alpha: 1).cgColor
        context.setStrokeColor(color)
        context.setFillColor(color)
        context.setLineWidth(0.8)
        let step: CGFloat = page.paper == .lined ? 30 : 24
        let rows = stride(from: page.paper == .lined ? step * 3 : step, to: height - 1, by: step), columns = stride(from: step, to: width - 1, by: step)
        switch page.paper {
        case .plain: break
        case .dotted:
            for y in rows { for x in columns { context.fillEllipse(in: CGRect(x: x - 1.2, y: y - 1.2, width: 2.4, height: 2.4)) } }
        case .lined, .squared:
            for y in rows { context.strokeLineSegments(between: [CGPoint(x: 0, y: y), CGPoint(x: width, y: y)]) }
            if page.paper == .squared { for x in columns { context.strokeLineSegments(between: [CGPoint(x: x, y: 0), CGPoint(x: x, y: height)]) } }
        }
    }

    static func font(_ item: NoteItem) -> UIFont { .systemFont(ofSize: item.size) }

    static func color(_ value: UInt32) -> UIColor {
        UIColor(red: CGFloat(value >> 16 & 255) / 255, green: CGFloat(value >> 8 & 255) / 255, blue: CGFloat(value & 255) / 255, alpha: 1)
    }

    /// How much room a text needs when it starts at `x`.
    static func textSize(_ item: NoteItem) -> CGSize {
        let room = max(60, width - item.frame.minX - 10)
        let size = NSString(string: item.text ?? "").boundingRect(with: CGSize(width: room, height: .greatestFiniteMagnitude), options: [.usesLineFragmentOrigin, .usesFontLeading], attributes: [.font: font(item)], context: nil).size
        return CGSize(width: ceil(size.width) + 2, height: ceil(size.height) + 2)
    }

    /// Typed text and pictures, in the current UIKit context.
    static func draw(_ items: [NoteItem], picture: (String) -> UIImage?) {
        for item in items {
            if let text = item.text {
                NSString(string: text).draw(with: item.frame, options: [.usesLineFragmentOrigin, .usesFontLeading], attributes: [.font: font(item), .foregroundColor: color(item.color)], context: nil)
            } else if let name = item.picture {
                picture(name)?.draw(in: item.frame)
            }
        }
    }

    /// The ink keeps the colours that it has on white paper.
    static func ink(_ drawing: PKDrawing, _ area: CGRect, scale: CGFloat) -> UIImage {
        var image = UIImage()
        UITraitCollection(userInterfaceStyle: .light).performAsCurrent { image = drawing.image(from: area, scale: scale) }
        return image
    }

    /// A small picture of a whole page.
    static func thumbnail(_ page: NotePage, _ pdf: PDFDocument?, _ drawing: PKDrawing, width small: CGFloat, picture: (String) -> UIImage?) -> UIImage {
        let scale = small / width
        return UIGraphicsImageRenderer(size: CGSize(width: small, height: height(page) * scale)).image { image in
            image.cgContext.scaleBy(x: scale, y: scale)
            background(page, pdf, in: image.cgContext)
            draw(page.items, picture: picture)
            if !drawing.strokes.isEmpty {
                let area = CGRect(x: 0, y: 0, width: width, height: height(page))
                ink(drawing, area, scale: max(1, scale * 2)).draw(in: area)
            }
        }
    }

    /// A PDF of the note with everything on it. The text of the file can still be selected and searched.
    static func write(_ note: Note, _ pdf: PDFDocument?, to target: URL, drawing: (Int) -> PKDrawing, picture: (String) -> UIImage?) throws {
        let first = CGRect(x: 0, y: 0, width: 595, height: 595 * (note.pages.first?.ratio ?? NotePage.a4))
        try UIGraphicsPDFRenderer(bounds: first).writePDF(to: target) { context in
            for page in note.pages {
                autoreleasepool {
                    // As wide as in the file, or A4.
                    let wide = page.pdf.flatMap { pdf?.page(at: $0) }.map { size($0).width } ?? 595
                    let scale = wide / width
                    context.beginPage(withBounds: CGRect(x: 0, y: 0, width: wide, height: height(page) * scale), pageInfo: [:])
                    context.cgContext.scaleBy(x: scale, y: scale)
                    background(page, pdf, in: context.cgContext)
                    draw(page.items, picture: picture)
                    let marks = drawing(page.id)
                    let area = marks.bounds.intersection(CGRect(x: 0, y: 0, width: width, height: height(page)))
                    if !marks.strokes.isEmpty, !area.isEmpty { ink(marks, area, scale: 3).draw(in: area) }
                }
            }
        }
    }
}
