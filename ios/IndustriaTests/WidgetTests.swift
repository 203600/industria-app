import SwiftUI
import XCTest
@testable import Industria

final class WidgetTests: XCTestCase {
    func testLinks() {
        XCTAssertEqual(WidgetLink(WidgetLink.recup.url), .recup)
        XCTAssertNil(WidgetLink(URL(string: "https://alma")!))
        XCTAssertNil(WidgetLink(URL(string: "industria://other")!))
    }

    /// Loads each widget from the real sites and keeps a picture of it.
    @MainActor
    func testLoadsTheRealWidgets() async throws {
        let now = Date(), today = leuvenCalendar.startOfDay(for: now)
        let infos = [
            try await WidgetInfo.alma("groep-t", today: today), try await WidgetInfo.activity(now: now),
            try await WidgetInfo.recup(today: today), try await WidgetInfo.magazine(),
        ]
        for info in infos {
            print("LIVE widget", info.title, info.text, info.lines.count)
            XCTAssertFalse(info.title.isEmpty)
        }
        let view = VStack(spacing: 16) {
            ForEach(infos, id: \.title) { info in
                WidgetContent(info: info).padding(16).frame(width: 338, height: 158)
                    .background { WidgetBackground(info: info) }.clipShape(RoundedRectangle(cornerRadius: 22))
            }
        }
        .padding().background(Color.gray)
        let renderer = ImageRenderer(content: view)
        renderer.scale = 2
        let attachment = XCTAttachment(data: try XCTUnwrap(renderer.uiImage?.pngData()), uniformTypeIdentifier: "public.png")
        attachment.name = "widgets"
        attachment.lifetime = .keepAlways
        add(attachment)
    }
}
