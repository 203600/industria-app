import XCTest

/// Walks through the app with fixed example content and keeps a picture of each screen.
final class ScreensTests: XCTestCase {
    private let app = XCUIApplication()

    override func setUp() {
        continueAfterFailure = false
        app.launchArguments = ["-demo"]
        app.launch()
    }

    private func shot(_ name: String) {
        let attachment = XCTAttachment(screenshot: app.screenshot())
        attachment.name = name
        attachment.lifetime = .keepAlways
        add(attachment)
    }

    /// A button in a web page that can be on or off. An iPhone sees it as a switch.
    private func toggle(_ name: String) -> XCUIElement { app.webViews.descendants(matching: .any)[name].firstMatch }

    func testEveryTab() {
        XCTAssertTrue(app.staticTexts["Tuesday 9 February"].waitForExistence(timeout: 20))
        shot("home")
        app.buttons["Switch to dark mode"].tap()
        XCTAssertTrue(app.buttons["Switch to light mode"].waitForExistence(timeout: 5))
        shot("home-dark")
        app.buttons["Switch to light mode"].tap()

        app.buttons["tab games"].tap()
        XCTAssertTrue(app.staticTexts["Finger picker"].waitForExistence(timeout: 5))
        shot("games")

        app.buttons["tab toledo"].tap()
        app.buttons["Print"].tap()
        XCTAssertTrue(app.buttons["Print a document"].waitForExistence(timeout: 5))
        XCTAssertTrue(app.staticTexts["€2.35"].exists)
        shot("print")
        app.navigationBars.buttons.firstMatch.tap()

        app.buttons["tab events"].tap()
        XCTAssertTrue(app.staticTexts["Croque bevraging"].waitForExistence(timeout: 5))
        shot("events")
        let search = app.textFields["Search activities"]
        search.tap()
        search.typeText("brabant")
        XCTAssertTrue(app.staticTexts["Croque bevraging"].waitForNonExistence(timeout: 10))
        app.buttons["Save Group T Jobfair by Industria 2027"].tap()
        XCTAssertTrue(app.buttons["Remove Group T Jobfair by Industria 2027 from saved"].waitForExistence(timeout: 5))
        app.staticTexts["Group T Jobfair by Industria 2027"].firstMatch.tap()
        XCTAssertTrue(app.buttons["Details and sign-up on Industria"].waitForExistence(timeout: 5))
        shot("event")
        app.buttons["Done"].tap()

        app.buttons["tab agenda"].tap()
        XCTAssertTrue(app.buttons["Tuesday 9 February, 3 planned"].waitForExistence(timeout: 5))
        shot("agenda")
        app.buttons["Wednesday 10 February, 0 planned"].tap()
        XCTAssertTrue(app.staticTexts["Nothing planned."].waitForExistence(timeout: 5))

        app.buttons["Add"].tap()
        let what = app.textFields["What"]
        XCTAssertTrue(what.waitForExistence(timeout: 5))
        XCTAssertFalse(app.buttons["Save"].isEnabled)
        what.tap()
        what.typeText("Example training")
        shot("personal")
        app.buttons["Save"].tap()
        XCTAssertTrue(app.buttons["Wednesday 10 February, 1 planned"].waitForExistence(timeout: 5))
        shot("agenda-personal")
        app.buttons.matching(NSPredicate(format: "label CONTAINS 'Example training'")).firstMatch.tap()
        XCTAssertTrue(app.buttons["Delete"].waitForExistence(timeout: 5))
        app.buttons["Delete"].tap()
        XCTAssertTrue(app.staticTexts["Nothing planned."].waitForExistence(timeout: 5))

        app.buttons["tab toledo"].tap()
        XCTAssertTrue(app.buttons["Log in with KU Leuven"].waitForExistence(timeout: 5))
        shot("toledo-login")
        // KU Leuven's real login page opens inside the app.
        app.buttons["Log in with KU Leuven"].tap()
        let password = app.webViews.descendants(matching: .any).matching(NSPredicate(format: "label CONTAINS 'Log in with password' OR label CONTAINS 'Inloggen met wachtwoord'")).firstMatch
        // While Toledo is down, its own error page shows instead.
        let loaded = password.waitForExistence(timeout: 60) || app.webViews.staticTexts.matching(NSPredicate(format: "label BEGINSWITH '503'")).firstMatch.exists
        shot("kuleuven")
        XCTAssertTrue(loaded)
        app.buttons["Close"].tap()
        // The login page has to be gone before the tab under it can be used.
        let closed = expectation(for: NSPredicate(format: "isHittable == true"), evaluatedWith: app.buttons["Alma menu"])
        wait(for: [closed], timeout: 15)
        app.buttons["Alma menu"].tap()
        XCTAssertTrue(app.staticTexts["Prices for KU Leuven students and staff. Source: alma.be"].waitForExistence(timeout: 30)
            || app.staticTexts["No menu planned yet."].exists)
        shot("alma")

        app.buttons["tab industria"].tap()
        XCTAssertTrue(app.buttons["Log in"].waitForExistence(timeout: 5))
        shot("industria")
        // Industria's real login page opens inside the app.
        app.buttons["Log in"].tap()
        let form = app.webViews.textFields.firstMatch.waitForExistence(timeout: 60)
        shot("login")
        XCTAssertTrue(form)
        app.buttons["Close"].tap()
        XCTAssertTrue(app.buttons["Log in"].waitForExistence(timeout: 5))
    }

    func testIndustriaTab() {
        app.buttons["tab industria"].tap()
        app.buttons["I'm already a member"].tap()
        XCTAssertTrue(app.staticTexts["You're a member"].waitForExistence(timeout: 5))
        XCTAssertFalse(app.buttons["Become a member"].exists)
        shot("member")
        app.swipeUp()
        app.buttons["PAL sessions, Free help with first-year courses"].tap()
        // The real page of industria.be.
        let loaded = app.buttons["Email onderwijs@industria.be"].waitForExistence(timeout: 30)
        shot("page")
        XCTAssertTrue(loaded)
        app.buttons["Become a PAL tutor yourself"].tap()
        XCTAssertTrue(app.navigationBars["Pal Tutor"].waitForExistence(timeout: 10))
    }

    func testRecup() {
        app.buttons["tab industria"].tap()
        let recup = app.buttons["Recup, Free shifts, prices and parties"]
        for _ in 0..<4 where !recup.isHittable { app.swipeUp() }
        recup.tap()
        // Recup's real shift list.
        let loaded = app.staticTexts["Free shifts"].waitForExistence(timeout: 40)
        sleep(3) // The photos of Recup's site.
        shot("recup")
        XCTAssertTrue(loaded)
        app.swipeUp()
        app.buttons["DJ"].firstMatch.tap()
        shot("recup-shifts")
        app.swipeDown()
        app.swipeDown()
        app.buttons.matching(NSPredicate(format: "label CONTAINS 'Our prices'")).firstMatch.tap()
        // Recup's real price list.
        XCTAssertTrue(app.buttons["Frisdrank"].waitForExistence(timeout: 30))
        shot("recup-prices")
        app.buttons["Frisdrank"].tap()
        XCTAssertTrue(app.buttons["Open on Recup's site"].waitForExistence(timeout: 5))
    }

    func testHomeCards() {
        let recup = app.buttons.matching(NSPredicate(format: "label BEGINSWITH 'Recup, '")).firstMatch
        XCTAssertTrue(app.staticTexts["Tuesday 9 February"].waitForExistence(timeout: 20))
        for _ in 0..<7 { app.swipeUp() }
        // The newest real album.
        let album = app.buttons.matching(NSPredicate(format: "label MATCHES '.* 20[0-9][0-9]'")).firstMatch
        XCTAssertTrue(album.waitForExistence(timeout: 30))
        sleep(5) // The pictures and Recup's list.
        shot("home-cards")
        album.tap()
        XCTAssertTrue(app.buttons["Photo 5"].waitForExistence(timeout: 40))
        sleep(4) // The photos.
        shot("album")
        app.buttons["Photo 5"].tap()
        XCTAssertTrue(app.buttons["Close"].waitForExistence(timeout: 5))
        sleep(4) // The large photo.
        shot("photo")
        app.buttons["Close"].tap()
        app.navigationBars.buttons.firstMatch.tap()
        // Back to the same place on Home.
        XCTAssertTrue(app.staticTexts["Photos"].waitForExistence(timeout: 5))
        XCTAssertTrue(album.isHittable)
        for _ in 0..<4 where !recup.isHittable { app.swipeDown() }
        recup.tap()
        XCTAssertTrue(app.navigationBars["Recup"].waitForExistence(timeout: 10))
    }

    func testMagazine() {
        app.buttons["tab industria"].tap()
        let tile = app.buttons["T-magazine, Read all the issues"]
        for _ in 0..<6 where !tile.isHittable { app.swipeUp() }
        tile.tap()
        // The real issues.
        let newest = app.buttons.matching(NSPredicate(format: "label BEGINSWITH 'Week '")).firstMatch
        XCTAssertTrue(newest.waitForExistence(timeout: 30))
        sleep(3) // The covers.
        shot("magazine")
        newest.tap()
        sleep(8) // The pages.
        shot("reader")
        XCTAssertFalse(app.buttons["Try again"].exists)
    }

    func testWalkthrough() {
        app.terminate()
        app.launchArguments = ["-demo", "-tour"]
        app.launch()
        XCTAssertTrue(app.staticTexts["Welcome to Industria"].waitForExistence(timeout: 20))
        shot("tour")
        app.buttons["Next"].tap()
        XCTAssertTrue(app.buttons["Log in with KU Leuven"].waitForExistence(timeout: 5))
        sleep(1) // The page slides in.
        shot("tour-toledo")
        for _ in 0..<4 {
            app.buttons["Next"].tap()
            sleep(1)
        }
        app.buttons["Get started"].tap()
        XCTAssertTrue(app.buttons["tab home"].waitForExistence(timeout: 5))
        XCTAssertTrue(app.buttons["Settings"].isHittable)
    }

    func testSettings() {
        app.buttons["Settings"].tap()
        XCTAssertTrue(app.switches["Classes"].waitForExistence(timeout: 5))
        shot("settings")
        let space = app.switches["Save all my courses"]
        for _ in 0..<5 where !(space.exists && space.isHittable) { app.swipeUp() }
        XCTAssertTrue(app.staticTexts.matching(NSPredicate(format: "label BEGINSWITH 'Now in use'")).firstMatch.waitForExistence(timeout: 5))
        shot("settings-toledo")
        // Below the reminders and calendars.
        let today = app.buttons["Move Today up"]
        for _ in 0..<5 where !(today.exists && today.isHittable) { app.swipeUp() }
        today.tap()
        let dutch = app.buttons["Nederlands"]
        for _ in 0..<5 where !(dutch.exists && dutch.isHittable) { app.swipeDown() }
        dutch.tap()
        XCTAssertTrue(app.navigationBars["Instellingen"].waitForExistence(timeout: 5))
        app.buttons["Klaar"].tap()
        XCTAssertTrue(app.staticTexts["Dinsdag 9 februari"].waitForExistence(timeout: 5) || app.staticTexts["dinsdag 9 februari"].exists)
        shot("home-dutch")
        app.buttons["tab industria"].tap()
        XCTAssertTrue(app.buttons["Inloggen"].waitForExistence(timeout: 5))
        app.buttons["tab toledo"].tap()
        app.buttons["Zoek een lokaal"].tap()
        XCTAssertTrue(app.buttons["Pagina van het gebouw openen"].waitForExistence(timeout: 5))
        shot("room-dutch")
        app.navigationBars.buttons.firstMatch.tap()
        app.buttons["tab home"].tap()
        app.buttons["Instellingen"].tap()
        app.buttons["Français"].tap()
        XCTAssertTrue(app.navigationBars["Réglages"].waitForExistence(timeout: 5))
        app.buttons["OK"].tap()
        XCTAssertTrue(app.staticTexts["Aujourd'hui"].waitForExistence(timeout: 5))
        shot("home-french")
        app.buttons["tab industria"].tap()
        XCTAssertTrue(app.buttons["Se connecter"].waitForExistence(timeout: 5))
    }

    func testGames() {
        app.buttons["tab games"].tap()
        app.buttons.matching(NSPredicate(format: "label BEGINSWITH 'Finger picker'")).firstMatch.tap()
        let hint = app.staticTexts["Everyone puts one finger here and holds it still"]
        XCTAssertTrue(hint.waitForExistence(timeout: 5))
        // Two fingers that stay long enough to be picked, moving a little.
        app.buttons["Order"].tap()
        // The simulator sometimes lifts the fingers too early.
        let done = app.staticTexts["Touch the screen to go again"]
        for _ in 0..<3 where !done.exists {
            app.pinch(withScale: 1.3, velocity: 0.05)
            _ = done.waitForExistence(timeout: 5)
        }
        XCTAssertTrue(done.exists)
        shot("picker")
        app.navigationBars.buttons.firstMatch.tap()

        app.buttons.matching(NSPredicate(format: "label BEGINSWITH 'Wiezen'")).firstMatch.tap()
        XCTAssertTrue(app.buttons["Add a round"].waitForExistence(timeout: 5))
        app.buttons["Add a round"].tap()
        XCTAssertTrue(app.buttons["Player 1"].waitForExistence(timeout: 5))
        app.buttons["Player 1"].tap()
        app.buttons["Player 3"].tap()
        shot("wiezen-add")
        app.buttons["Save"].tap()
        XCTAssertTrue(app.staticTexts["1. Ask and join 8: Player 1, Player 3"].waitForExistence(timeout: 5))
        shot("wiezen")
        app.buttons["Names and points"].tap()
        XCTAssertTrue(app.textFields["Player 1"].waitForExistence(timeout: 5))
        shot("wiezen-points")
    }

    private func openGame(_ name: String) {
        let card = app.buttons.matching(NSPredicate(format: "label BEGINSWITH %@", name)).firstMatch
        XCTAssertTrue(card.waitForExistence(timeout: 5))
        for _ in 0..<3 where !card.isHittable { app.swipeUp() }
        card.tap()
    }

    func testNewGames() {
        app.buttons["tab games"].tap()
        openGame("Mexico")
        XCTAssertTrue(app.buttons["Throw"].waitForExistence(timeout: 5))
        let name = app.textFields["Player 1"]
        for _ in 0..<3 where !name.isHittable { app.swipeUp() }
        name.tap()
        name.typeText("Example A\n")
        shot("mexico-names")
        for _ in 0..<3 where !app.buttons["Throw"].isHittable { app.swipeDown() }
        app.buttons["Throw"].tap()
        let end = app.buttons["End turn"]
        wait(for: [expectation(for: NSPredicate(format: "isEnabled == true"), evaluatedWith: end)], timeout: 10)
        app.buttons.matching(NSPredicate(format: "label BEGINSWITH 'Die '")).firstMatch.tap()
        XCTAssertTrue(app.buttons.matching(NSPredicate(format: "label ENDSWITH ', kept'")).firstMatch.waitForExistence(timeout: 5))
        XCTAssertTrue(app.staticTexts["Example A"].firstMatch.exists)
        shot("mexico")
        end.tap()
        app.navigationBars.buttons.firstMatch.tap()

        openGame("Undercover")
        XCTAssertTrue(app.buttons["Start"].waitForExistence(timeout: 5))
        app.buttons["Start"].tap()
        XCTAssertTrue(app.buttons["Show my word"].waitForExistence(timeout: 5))
        for player in 1...5 {
            app.buttons["Show my word"].tap()
            if player == 1 { shot("undercover") }
            app.buttons["Hide it and pass on"].tap()
        }
        XCTAssertTrue(app.buttons["Player 1"].waitForExistence(timeout: 5))
        shot("undercover-vote")
        app.navigationBars.buttons.firstMatch.tap()

        openGame("Oh Hell")
        XCTAssertTrue(app.buttons["Start"].waitForExistence(timeout: 5))
        shot("poepen-setup")
        app.buttons["Start"].tap()
        XCTAssertTrue(app.buttons["Play this round"].waitForExistence(timeout: 5))
        app.buttons["Play this round"].tap()
        XCTAssertTrue(app.buttons["Save round"].waitForExistence(timeout: 5))
        app.steppers.firstMatch.buttons.element(boundBy: 1).tap()
        shot("poepen")
        app.buttons["Save round"].tap()
        XCTAssertTrue(app.buttons["Play this round"].waitForExistence(timeout: 5))
        app.navigationBars.buttons.firstMatch.tap()

        openGame("Ticking bomb")
        XCTAssertTrue(app.buttons["Light the fuse"].waitForExistence(timeout: 5))
        app.buttons["Light the fuse"].tap()
        XCTAssertTrue(app.staticTexts["Name one and pass it on!"].waitForExistence(timeout: 5))
        shot("bomb")
        XCTAssertTrue(app.staticTexts["BOOM!"].waitForExistence(timeout: 60))
        shot("bomb-boom")
    }

    func testPartyGames() {
        app.buttons["tab games"].tap()
        XCTAssertTrue(app.buttons["Pimpampet"].waitForExistence(timeout: 5))
        shot("games")
        openGame("Pimpampet")
        XCTAssertTrue(app.buttons["Start"].waitForExistence(timeout: 5))
        app.buttons["Start"].tap()
        XCTAssertTrue(app.buttons["Spin"].waitForExistence(timeout: 5))
        XCTAssertFalse(app.buttons["Player 1: 0"].isEnabled)
        app.buttons["Spin"].tap()
        XCTAssertTrue(app.staticTexts["Who was first?"].waitForExistence(timeout: 10))
        shot("pimpampet")
        app.buttons["Player 1: 0"].tap()
        XCTAssertTrue(app.buttons["Player 1: 1"].waitForExistence(timeout: 5))
        app.navigationBars.buttons.firstMatch.tap()

        openGame("Circle of Death")
        XCTAssertTrue(app.buttons["Start"].waitForExistence(timeout: 5))
        shot("circle-rules")
        app.buttons["Start"].tap()
        for player in 1...4 {
            let take = app.buttons["Player \(player) takes a card"]
            XCTAssertTrue(take.waitForExistence(timeout: 5))
            take.tap()
        }
        XCTAssertTrue(app.buttons["Player 1 takes a card"].waitForExistence(timeout: 5))
        shot("circle")
    }

    func testEraseEverything() {
        app.buttons["Settings"].tap()
        let erase = app.buttons["Erase all my data"]
        for _ in 0..<8 where !(erase.exists && erase.isHittable) { app.swipeUp() }
        shot("erase")
        erase.tap()
        // A tap while the page still scrolls only stops the scrolling.
        if !app.alerts.buttons["Cancel"].waitForExistence(timeout: 5) { erase.tap() }
        XCTAssertTrue(app.alerts.buttons["Cancel"].waitForExistence(timeout: 5))
        app.alerts.buttons["Cancel"].tap()
        erase.tap()
        XCTAssertTrue(app.alerts.buttons["Erase"].waitForExistence(timeout: 5))
        app.alerts.buttons["Erase"].tap()
        // The app starts again on Home.
        wait(for: [XCTNSPredicateExpectation(predicate: NSPredicate(format: "exists == false"), object: app.navigationBars["Settings"])], timeout: 10)
        XCTAssertTrue(app.buttons["Settings"].waitForExistence(timeout: 5))
    }

    func testAgendaSettings() {
        app.buttons["tab agenda"].tap()
        app.buttons["Agenda settings"].tap()
        XCTAssertTrue(app.navigationBars["Agenda settings"].waitForExistence(timeout: 5))
        XCTAssertTrue(app.switches["Classes"].exists)
        XCTAssertFalse(app.staticTexts["Language"].exists)
        shot("agenda-settings")
        app.buttons["Done"].tap()
        XCTAssertTrue(app.buttons["Agenda settings"].waitForExistence(timeout: 5))
    }

    func testBoardGames() {
        func square(_ name: String) -> XCUIElement { app.buttons.matching(NSPredicate(format: "label BEGINSWITH %@", name)).firstMatch }
        app.buttons["tab games"].tap()
        openGame("Four in a row")
        XCTAssertTrue(app.staticTexts["Red's turn"].waitForExistence(timeout: 5))
        for column in [1, 2, 1, 2, 3, 3, 1, 2] { square("Column \(column)").tap() }
        shot("four")
        square("Column 1").tap()
        XCTAssertTrue(app.staticTexts["Red wins!"].waitForExistence(timeout: 5))
        app.buttons["Phone, hard"].tap()
        XCTAssertTrue(app.buttons["Column 1"].waitForExistence(timeout: 5))
        square("Column 4").tap()
        XCTAssertTrue(app.staticTexts["Your turn. You are red."].waitForExistence(timeout: 30))
        app.navigationBars.buttons.firstMatch.tap()

        openGame("Chess")
        XCTAssertTrue(app.staticTexts["White's turn"].waitForExistence(timeout: 5))
        for name in ["e2", "e4", "d7", "d5", "e4"] { square(name).tap() }
        XCTAssertTrue(app.buttons["d5, black pawn, possible move"].waitForExistence(timeout: 5))
        shot("chess")
        app.buttons["New game"].tap()
        for name in ["f2", "f3", "e7", "e5", "g2", "g4", "d8", "h4"] { square(name).tap() }
        XCTAssertTrue(app.staticTexts["Checkmate. Black wins!"].waitForExistence(timeout: 5))
        app.buttons["Phone, hard"].tap()
        XCTAssertTrue(app.staticTexts["Your turn. You are white."].waitForExistence(timeout: 5))
        square("e2").tap()
        square("e4").tap()
        XCTAssertTrue(app.staticTexts["Your turn. You are white."].waitForExistence(timeout: 90))
    }

    func testExamsSearchAndSongs() {
        XCTAssertTrue(app.staticTexts["Tuesday 9 February"].waitForExistence(timeout: 20))
        app.buttons["tab toledo"].tap()
        let exams = app.buttons.matching(NSPredicate(format: "label BEGINSWITH 'Exams'")).firstMatch
        for _ in 0..<4 where !exams.isHittable { app.swipeUp() }
        exams.tap()
        app.buttons["Add an exam"].tap()
        let what = app.textFields["What"]
        XCTAssertTrue(what.waitForExistence(timeout: 5))
        what.tap()
        what.typeText("Example physics")
        app.buttons["Save"].tap()
        XCTAssertTrue(app.buttons.matching(NSPredicate(format: "label CONTAINS 'Example physics'")).firstMatch.waitForExistence(timeout: 5))
        XCTAssertTrue(app.staticTexts["Auditoriacomplex, Parkstraat 49, 3000 Leuven"].exists)
        XCTAssertTrue(app.buttons["Room in the campus guide"].exists)
        shot("exams")

        app.buttons["tab home"].tap()
        app.buttons["Search the app"].tap()
        let search = app.textFields["Courses, activities, classes, rooms…"]
        XCTAssertTrue(search.waitForExistence(timeout: 5))
        search.tap()
        search.typeText("gaudeamus")
        let song = app.buttons.matching(NSPredicate(format: "label BEGINSWITH 'Gaudeamus igitur'")).firstMatch
        XCTAssertTrue(song.waitForExistence(timeout: 5))
        shot("search")
        song.tap()
        XCTAssertTrue(app.navigationBars["Gaudeamus igitur"].waitForExistence(timeout: 10))
        shot("song")
    }

    func testUpdate() {
        app.terminate()
        app.launchArguments = ["-demo", "-update"]
        app.launch()
        let card = app.staticTexts["Version 9.9 is out"]
        XCTAssertTrue(card.waitForExistence(timeout: 20))
        shot("update")
        app.buttons["Not now"].tap()
        XCTAssertTrue(card.waitForNonExistence(timeout: 5))
    }

    func testToledoDown() {
        app.terminate()
        app.launchArguments = ["-demo", "-toledo-down"]
        app.launch()
        app.buttons["tab toledo"].tap()
        XCTAssertTrue(app.staticTexts["Your courses can't be reached right now"].waitForExistence(timeout: 20))
        XCTAssertTrue(app.buttons["Try again"].exists)
        XCTAssertTrue(app.buttons["Open my files in the Toledo archive"].exists)
        XCTAssertTrue(app.buttons["Show my courses and updates"].exists)
        XCTAssertTrue(app.buttons["Open Toledo's start page"].exists)
        XCTAssertTrue(app.buttons["Log in with KU Leuven"].exists)
        shot("toledo-down")
    }

    func testToledoPortal() {
        app.terminate()
        app.launchArguments = ["-demo", "-toledo-down", "-toledo-portal"]
        app.launch()
        app.buttons["tab toledo"].tap()
        XCTAssertTrue(app.staticTexts["What's new on Toledo"].waitForExistence(timeout: 20))
        XCTAssertFalse(app.buttons["Show my courses and updates"].exists)
        XCTAssertTrue(app.staticTexts["New slides"].exists)
        XCTAssertFalse(app.staticTexts["Reading list"].exists)
        shot("toledo-portal")
        app.buttons["Show all 6"].tap()
        XCTAssertTrue(app.staticTexts["Reading list"].waitForExistence(timeout: 5))
        XCTAssertTrue(app.buttons["Example community"].exists)
    }

    func testToledoArchive() {
        app.terminate()
        app.launchArguments = ["-demo", "-toledo-down", "-toledo-archive"]
        app.launch()
        app.buttons["tab toledo"].tap()
        XCTAssertTrue(app.staticTexts["Toledo archive"].waitForExistence(timeout: 20))
        XCTAssertFalse(app.buttons["Open my files in the Toledo archive"].exists)
        for _ in 0..<4 where !app.buttons["Example course A"].isHittable { app.swipeUp() }
        shot("toledo-archive")
        app.buttons["Example course A"].tap()
        XCTAssertTrue(app.staticTexts.matching(NSPredicate(format: "label BEGINSWITH \"From Toledo's temporary archive\"")).firstMatch.waitForExistence(timeout: 10))
        XCTAssertFalse(app.buttons["Grades"].exists)
        XCTAssertTrue(app.buttons["Save all files of this course"].isEnabled)
        shot("toledo-archive-course")
    }

    func testToledoRecordings() {
        app.terminate()
        app.launchArguments = ["-demo", "-toledo"]
        app.launch()
        app.buttons["tab toledo"].tap()
        XCTAssertTrue(app.buttons["Example course A"].firstMatch.waitForExistence(timeout: 20))
        for _ in 0..<4 where !app.buttons["Example course A"].firstMatch.isHittable { app.swipeUp() }
        app.buttons["Example course A"].firstMatch.tap()
        XCTAssertTrue(app.buttons["Lesson recordings"].waitForExistence(timeout: 10))
        app.buttons["Lesson recordings"].tap()
        XCTAssertTrue(app.buttons["Lesson 1: forces, 1:25:30"].waitForExistence(timeout: 10))
        XCTAssertTrue(app.buttons["Open this list on Toledo"].exists)
        sleep(1) // The page slides in.
        shot("toledo-recordings")
        app.buttons["Exercises"].tap()
        XCTAssertTrue(app.buttons["Turn the screen"].waitForExistence(timeout: 10))
    }

    func testShareVideo() {
        app.terminate()
        app.launchArguments = ["-demo", "-toledo-down", "-toledo-archive"]
        app.launch()
        app.buttons["tab toledo"].tap()
        XCTAssertTrue(app.staticTexts["Toledo archive"].waitForExistence(timeout: 20))
        for _ in 0..<4 where !app.buttons["Example course A"].isHittable { app.swipeUp() }
        app.buttons["Example course A"].tap()
        XCTAssertTrue(app.buttons["Example lecture"].waitForExistence(timeout: 10))
        for _ in 0..<4 where !app.buttons["Example lecture"].isHittable { app.swipeUp() }
        app.buttons["Example lecture"].tap()
        XCTAssertTrue(app.buttons["Share as MP4"].waitForExistence(timeout: 60))
        app.buttons["Share as MP4"].tap()
        let small = app.buttons.matching(NSPredicate(format: "label BEGINSWITH 'Small MP4'")).firstMatch
        XCTAssertTrue(small.waitForExistence(timeout: 10))
        sleep(1) // The page slides in.
        shot("share-video")
        small.tap()
        XCTAssertTrue(app.buttons["Share"].waitForExistence(timeout: 10))
        app.buttons["Share"].tap()
        XCTAssertTrue(app.otherElements["ActivityListView"].waitForExistence(timeout: 20))
        sleep(1)
        shot("share-video-menu")
    }

    func testVideo() {
        app.terminate()
        app.launchArguments = ["-demo", "-toledo-down", "-toledo-archive"]
        app.launch()
        app.buttons["tab toledo"].tap()
        XCTAssertTrue(app.staticTexts["Toledo archive"].waitForExistence(timeout: 20))
        for _ in 0..<4 where !app.buttons["Example course A"].isHittable { app.swipeUp() }
        app.buttons["Example course A"].tap()
        XCTAssertTrue(app.buttons["Example lecture"].waitForExistence(timeout: 10))
        for _ in 0..<4 where !app.buttons["Example lecture"].isHittable { app.swipeUp() }
        app.buttons["Example lecture"].tap()
        XCTAssertTrue(app.buttons["Turn the screen"].waitForExistence(timeout: 10))
        XCTAssertTrue(app.buttons["Open it in the browser"].exists)
        // It takes a moment to load.
        sleep(15)
        XCTAssertFalse(app.buttons["Try again"].exists)
        shot("video")
        XCTAssertFalse(app.activityIndicators["loading"].exists)
        app.coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0.5)).tap()
        sleep(1)
        shot("video-controls")
        app.buttons["Turn the screen"].tap()
        sleep(3)
        XCTAssertGreaterThan(app.frame.width, app.frame.height)
        // The picture of the app itself is cut off while the iPhone isn't turned.
        let turned = XCTAttachment(screenshot: XCUIScreen.main.screenshot())
        turned.name = "video-turned"
        turned.lifetime = .keepAlways
        add(turned)
        app.buttons["Close"].firstMatch.tap()
        XCTAssertTrue(app.buttons["Example lecture"].waitForExistence(timeout: 10))
        sleep(2)
        XCTAssertLessThan(app.frame.width, app.frame.height)
    }

    /// What the student opened before is still there without internet.
    func testToledoKept() {
        app.terminate()
        app.launchArguments = ["-demo", "-toledo", "-toledo-kept"]
        app.launch()
        app.buttons["tab toledo"].tap()
        XCTAssertTrue(app.staticTexts["Toledo can't be reached"].waitForExistence(timeout: 20))
        shot("toledo-kept")
        let course = app.buttons.matching(NSPredicate(format: "label == 'Example course A'")).firstMatch
        for _ in 0..<4 where !course.isHittable { app.swipeUp() }
        course.tap()
        XCTAssertTrue(app.staticTexts.matching(NSPredicate(format: "label BEGINSWITH 'Kept on your phone'")).firstMatch.waitForExistence(timeout: 10))
    }

    func testOldCourses() {
        app.terminate()
        app.launchArguments = ["-demo", "-toledo"]
        app.launch()
        app.buttons["tab toledo"].tap()
        let old = app.buttons["Old"]
        XCTAssertTrue(old.waitForExistence(timeout: 20))
        for _ in 0..<4 where !old.isHittable { app.swipeUp() }
        old.tap()
        let course = app.buttons["Example course of last year"]
        XCTAssertTrue(course.waitForExistence(timeout: 5))
        shot("toledo-old")
        course.tap()
        XCTAssertTrue(app.buttons["Practical information"].waitForExistence(timeout: 10))
        shot("toledo-old-course")
        app.buttons["Delete this course"].tap()
        app.alerts.buttons["Delete"].tap()
        XCTAssertTrue(old.waitForExistence(timeout: 5))
        XCTAssertFalse(course.exists)
    }

    func testSkiing() {
        app.buttons["tab games"].tap()
        app.buttons.matching(NSPredicate(format: "label BEGINSWITH 'Les Sybelles'")).firstMatch.tap()
        let game = app.webViews.buttons.matching(NSPredicate(format: "label CONTAINS 'Game'")).firstMatch
        XCTAssertTrue(game.waitForExistence(timeout: 30))
        shot("ski-choice")
        // The navigator: a route to the first village in the list.
        app.webViews.buttons.matching(NSPredicate(format: "label CONTAINS 'Navigator'")).firstMatch.tap()
        let goal = app.webViews.buttons.matching(NSPredicate(format: "label CONTAINS 'Choose where to go'")).firstMatch
        XCTAssertTrue(goal.waitForExistence(timeout: 10))
        goal.tap()
        app.webViews.buttons.matching(NSPredicate(format: "label CONTAINS 'La Toussuire'")).firstMatch.tap()
        XCTAssertTrue(app.webViews.buttons["Guide me on the mountain"].waitForExistence(timeout: 10))
        shot("ski-route")
        let close = app.webViews.buttons["Close"]
        for _ in 0..<12 where !close.isHittable { app.webViews.firstMatch.swipeUp() }
        close.tap()
        XCTAssertTrue(game.waitForExistence(timeout: 10))
        game.tap()
        let map = app.webViews.buttons["Ski map"].firstMatch
        XCTAssertTrue(map.waitForExistence(timeout: 30))
        toggle("Snowboard").tap()
        shot("ski-hotel")
        map.tap()
        let begin = app.webViews.buttons["Start here"]
        XCTAssertTrue(begin.waitForExistence(timeout: 10))
        shot("ski-map")
        begin.tap()
        // The simulator draws 3D slowly, and then sometimes misses a tap.
        if !begin.waitForNonExistence(timeout: 20) { begin.tap() }
        XCTAssertTrue(begin.waitForNonExistence(timeout: 40))
        XCTAssertTrue(toggle("Brake").waitForExistence(timeout: 10))
        // Long enough to be on the way.
        toggle("Faster").press(forDuration: 8)
        shot("ski")
        app.webViews.buttons["Pause"].tap()
        XCTAssertTrue(app.webViews.buttons["Go on"].waitForExistence(timeout: 20))
    }

    func testFigureAndRun() {
        app.terminate()
        app.launchArguments = ["-demo", "-crew"]
        app.launch()
        app.buttons["tab industria"].tap()
        XCTAssertTrue(app.staticTexts["That's you!"].waitForExistence(timeout: 20))
        // The simulator needs a moment to draw the figure.
        _ = app.buttons["Never"].waitForExistence(timeout: 20)
        shot("figure")
        // Starts on the figure, which has to leave scrolling to the page.
        app.swipeUp()
        app.buttons["Play Praesidium Run"].tap()
        let ready = app.webViews.buttons["Play"].waitForExistence(timeout: 60)
        shot("run-start")
        XCTAssertTrue(ready)
        app.webViews.buttons["Play"].tap()
        XCTAssertTrue(app.webViews.buttons["Play"].waitForNonExistence(timeout: 10))
        shot("run")
        // Without moving, the first thing in the way ends the game.
        XCTAssertTrue(app.webViews.buttons["Play again"].waitForExistence(timeout: 90))
        shot("run-over")
    }

    func testCrewAndAdmin() {
        app.terminate()
        app.launchArguments = ["-demo", "-crew"]
        app.launch()
        app.buttons["tab industria"].tap()
        XCTAssertTrue(app.staticTexts["That's you!"].waitForExistence(timeout: 20))
        app.swipeUp()
        XCTAssertTrue(app.buttons["Rewards"].waitForExistence(timeout: 20))
        shot("crew")
        app.buttons["Rewards"].tap()
        XCTAssertTrue(app.staticTexts["9 points to go"].waitForExistence(timeout: 20))
        XCTAssertTrue(app.staticTexts["You have enough points"].exists)
        shot("rewards")
        app.buttons["Earn more points with a shift"].tap()
        XCTAssertTrue(app.staticTexts["2 of 3 places free"].waitForExistence(timeout: 20))
        XCTAssertFalse(app.staticTexts["Bar"].exists)
        shot("open-shifts")
        app.buttons["tab industria"].tap()
        app.buttons["Admin"].tap()
        XCTAssertTrue(app.staticTexts["Message of the day"].waitForExistence(timeout: 5))
        XCTAssertTrue(app.buttons.matching(NSPredicate(format: "label CONTAINS '5 of 8 places taken'")).firstMatch.waitForExistence(timeout: 5))
        shot("admin")
    }

    func testToledoCourse() {
        app.terminate()
        app.launchArguments = ["-demo", "-toledo"]
        app.launch()
        app.buttons["tab toledo"].tap()
        XCTAssertTrue(app.staticTexts["Example report"].waitForExistence(timeout: 10))
        shot("toledo")
        app.buttons["Example course A"].firstMatch.tap()
        XCTAssertTrue(app.buttons["Practical information"].waitForExistence(timeout: 5))
        app.buttons["Practical information"].tap()
        XCTAssertTrue(app.buttons["example.pdf"].waitForExistence(timeout: 5))
        shot("course")
        app.buttons["Grades"].tap()
        XCTAssertTrue(app.staticTexts.matching(NSPredicate(format: "label CONTAINS '14.5 / 20'")).firstMatch.waitForExistence(timeout: 5)
            || app.otherElements.matching(NSPredicate(format: "label CONTAINS '14.5 / 20'")).firstMatch.exists)
        shot("grades")
        app.buttons["Content"].tap()
        app.buttons["Slides"].tap()
        XCTAssertTrue(app.buttons["Week 1"].waitForExistence(timeout: 5))
    }
}
