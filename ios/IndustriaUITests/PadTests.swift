import XCTest

/// Notes, and how the app looks on an iPad. The workflow runs these on one.
final class PadTests: XCTestCase {
    private let app = XCUIApplication()

    override func setUpWithError() throws {
        try XCTSkipUnless(UIDevice.current.userInterfaceIdiom == .pad)
        continueAfterFailure = false
        app.launchArguments = ["-demo", "-toledo"]
        app.launch()
    }

    override func tearDown() { XCUIDevice.shared.orientation = .portrait }

    private func shot(_ name: String) {
        let attachment = XCTAttachment(screenshot: XCUIScreen.main.screenshot())
        attachment.name = name
        attachment.lifetime = .keepAlways
        add(attachment)
    }

    /// A button in the bar at the top. For the menu there, the usual way to tap says that it can't be seen.
    private func press(_ label: String) {
        let button = app.navigationBars.buttons[label]
        XCTAssertTrue(button.waitForExistence(timeout: 5), label)
        button.coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0.5)).tap()
    }

    /// Apple's tools have one too.
    private var undo: XCUIElement { app.navigationBars.buttons["Undo"] }

    private func openCourse() {
        app.buttons["tab toledo"].tap()
        let course = app.buttons["Example course A"].firstMatch
        XCTAssertTrue(course.waitForExistence(timeout: 20))
        for _ in 0..<4 where !course.isHittable { app.swipeUp() }
        course.tap()
    }

    func testTabs() {
        XCTAssertTrue(app.staticTexts["Tuesday 9 February"].waitForExistence(timeout: 20))
        shot("ipad-home")
        for tab in ["toledo", "agenda", "events", "games", "industria"] {
            app.buttons["tab \(tab)"].tap()
            sleep(1)
            shot("ipad-\(tab)")
        }
        XCUIDevice.shared.orientation = .landscapeLeft
        sleep(2)
        shot("ipad-wide")
        app.buttons["tab toledo"].tap()
        sleep(1)
        shot("ipad-wide-toledo")
    }

    func testWriteOnSlides() {
        openCourse()
        app.buttons["Practical information"].tap()
        XCTAssertTrue(app.buttons["example.pdf"].waitForExistence(timeout: 5))
        app.buttons["example.pdf"].tap()
        let canvas = app.descendants(matching: .any)["canvas"].firstMatch
        XCTAssertTrue(canvas.waitForExistence(timeout: 20))
        XCTAssertTrue(app.buttons["1 / 3"].exists)
        sleep(2)
        func point(_ x: CGFloat, _ y: CGFloat) -> XCUICoordinate { canvas.coordinate(withNormalizedOffset: CGVector(dx: x, dy: y)) }
        point(0.2, 0.25).press(forDuration: 0.05, thenDragTo: point(0.7, 0.3))
        point(0.2, 0.32).press(forDuration: 0.05, thenDragTo: point(0.5, 0.2))
        sleep(1)
        shot("ipad-write")
        XCTAssertTrue(undo.isEnabled)
        undo.tap()
        XCTAssertTrue(app.navigationBars.buttons["Redo"].isEnabled)
        app.navigationBars.buttons["Redo"].tap()

        press("Pages")
        app.buttons["Squared"].tap()
        XCTAssertTrue(app.buttons["2 / 4"].waitForExistence(timeout: 5))

        press("Text and pictures")
        point(0.3, 0.3).tap()
        let text = app.textViews["note text"]
        XCTAssertTrue(text.waitForExistence(timeout: 5))
        text.typeText("Moments of forces")
        app.buttons["OK"].tap()
        XCTAssertTrue(app.buttons["Change text"].waitForExistence(timeout: 5))
        app.buttons["Red"].tap()
        app.buttons["Larger"].tap()
        sleep(1)
        shot("ipad-text")
        press("Write")
        app.buttons["page number"].tap()
        XCTAssertTrue(app.buttons["Page 4"].waitForExistence(timeout: 5))
        sleep(2)
        shot("ipad-pages")
        app.buttons["Page 1"].tap()
        XCTAssertTrue(app.buttons["1 / 4"].waitForExistence(timeout: 5))
        XCUIDevice.shared.orientation = .landscapeLeft
        sleep(3)
        shot("ipad-write-wide")
        press("Share as PDF")
        sleep(3)
        shot("ipad-share")
        app.terminate()
    }

    func testNotesOfACourse() {
        openCourse()
        app.buttons["My notes"].tap()
        app.buttons["New note"].tap()
        let canvas = app.descendants(matching: .any)["canvas"].firstMatch
        XCTAssertTrue(canvas.waitForExistence(timeout: 20))
        XCTAssertTrue(app.staticTexts["Example course A, Tue 9 Feb"].exists)
        sleep(2)
        // On a new simulator, the first touch may only scroll.
        for _ in 0..<3 where !undo.isEnabled {
            canvas.coordinate(withNormalizedOffset: CGVector(dx: 0.2, dy: 0.3)).press(forDuration: 0.05, thenDragTo: canvas.coordinate(withNormalizedOffset: CGVector(dx: 0.7, dy: 0.4)))
            sleep(1)
        }
        XCTAssertTrue(undo.isEnabled)
        shot("ipad-new-note")
        app.buttons["Done"].tap()
        let note = app.buttons.matching(NSPredicate(format: "label BEGINSWITH 'Example course A, Tue 9 Feb'")).firstMatch
        XCTAssertTrue(note.waitForExistence(timeout: 10))
        shot("ipad-notes")
        app.buttons["More"].tap()
        app.buttons["Move to a course"].tap()
        XCTAssertTrue(app.buttons["Example community"].waitForExistence(timeout: 5))
        app.buttons["Example community"].firstMatch.tap()
        XCTAssertTrue(note.waitForNonExistence(timeout: 5))
        app.buttons["Import"].tap()
        XCTAssertTrue(app.buttons["Choose PDF files"].waitForExistence(timeout: 5))
        shot("ipad-import")
    }
}
