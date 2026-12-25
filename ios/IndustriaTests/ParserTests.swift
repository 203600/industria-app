import XCTest
@testable import Industria

final class ParserTests: XCTestCase {
    func testReadsAPageOfIndustriaInOrder() throws {
        let html = """
        <p class='fp-eyebrow'>Studies</p><h1>PAL &#8211; Example</h1><p>Some <strong>text</strong>.</p>\
        <div class='wp-block-button'><a href='#contact'>Jump</a></div><p><a href='/en/pal-tutor/'>Become a tutor</a></p>\
        <div class='fp-member'><figure><img src='/a.jpg' alt='Example' width='300' height='200'></figure><p>Example Person</p></div>\
        <details><summary>Is it free?</summary><p>Yes, always.</p></details>
        """
        let json = try JSONEncoder().encode([["content": ["rendered": html], "title": ["rendered": "PAL"]]])
        let text = String(decoding: json, as: UTF8.self).replacingOccurrences(of: "[{", with: #"[{"link":"https://industria.be/en/pal/","#)
        let page = try XCTUnwrap(IndustriaPages.parse(text))
        XCTAssertEqual(page.title, "PAL – Example")
        XCTAssertEqual(page.blocks, [
            .paragraph("Some <strong>text</strong>."),
            .action("Become a tutor", "https://industria.be/en/pal-tutor/"),
            .group([.picture(URL(string: "https://industria.be/a.jpg")!, "Example", ratio: 1.5), .paragraph("Example Person")], person: true),
            .foldout("Is it free?", [.paragraph("Yes, always.")]),
        ])
    }

    func testKnowsWhichLinksArePages() {
        XCTAssertEqual(IndustriaPages.slug(URL(string: "https://industria.be/en/pal-tutor/")!), "pal-tutor")
        for other in ["https://industria.be/", "https://industria.be/en/", "https://industria.be/en/activities/", "https://kd.industria.be/modules/",
                      "https://industria.be/wp-content/uploads/a.pdf", "https://example.com/en/pal-tutor/"] {
            XCTAssertNil(IndustriaPages.slug(URL(string: other)!), other)
        }
    }

    func testPersonalItemsRepeatAndRunPastMidnight() throws {
        var item = PersonalItem(title: "Example", start: leuvenDate(2027, 3, 23, 22)!, end: leuvenDate(2027, 3, 24, 1)!)
        XCTAssertNotNil(item.on(leuvenDate(2027, 3, 24)!))
        XCTAssertNil(item.on(leuvenDate(2027, 3, 25)!))
        XCTAssertNil(item.on(leuvenDate(2027, 3, 30)!))
        item.weekly = true
        // The clocks change in between.
        XCTAssertEqual(item.on(leuvenDate(2027, 3, 30)!)?.start, leuvenDate(2027, 3, 30, 22))
        XCTAssertNil(item.on(leuvenDate(2027, 3, 16)!))
        XCTAssertEqual(try JSONDecoder().decode(PersonalItem.self, from: JSONEncoder().encode(item)), item)
    }

    func testReadsTheDaysThatAlmaOpens() throws {
        XCTAssertEqual(try Alma.dates("<div data-dates='[&quot;2026-12-25&quot;,&quot;2027-01-04&quot;]'></div>"), ["2026-12-25", "2027-01-04"])
    }

    func testReadsTheTimetableLink() {
        XCTAssertEqual(KuLoket.link(#"{"d":{"results":[{"Schedulelink":"https://example.com/a.ics"}]}}"#), "https://example.com/a.ics")
        XCTAssertEqual(KuLoket.link(#"{"d":{"results":[]}}"#), "")
        XCTAssertNil(KuLoket.link("Log in to KU Loket"))
    }

    func testGivesClassesTheColourOfTheirCourse() {
        let colors = CourseColors(courses: ["Dynamics and Energy", "Chemistry"], classes: ["Chemistry: lecture", "Lab"])
        XCTAssertEqual(colors["Chemistry: lecture"], colors["Chemistry"])
        XCTAssertNotEqual(colors["Lab"], colors["Chemistry"])
        XCTAssertNil(colors[nil])
    }

    // MARK: Website

    private func check(_ text: String, _ start: Date?, _ end: Date?, line: UInt = #line) {
        let dates = EventParser.parseDates(text)
        XCTAssertEqual(dates?.start, start, line: line)
        XCTAssertEqual(dates?.end, end, line: line)
    }

    func testReadsTheDateFormatsUsedOnTheWebsite() {
        check("29 januari 2027, 20:00 – 06 februari 2027, 12:00", leuvenDate(2027, 1, 29, 20), leuvenDate(2027, 2, 6, 12))
        check("09 februari 2027, 11:00 – 15:00", leuvenDate(2027, 2, 9, 11), leuvenDate(2027, 2, 9, 15))
        check("11 februari 2027, 09:00", leuvenDate(2027, 2, 11, 9), nil)
        check("4 November 2026, 21:30 - 02:00", leuvenDate(2026, 11, 4, 21, 30), leuvenDate(2026, 11, 5, 2))
        check("02 dec 2026", leuvenDate(2026, 12, 2), leuvenDate(2026, 12, 2, 23, 59))
        check("Tot binnenkort", nil, nil)
        check("31 februari 2027, 10:00", nil, nil)
    }

    func testListsEachActivityOnce() throws {
        let html = """
        <a href="/activities/53/">a</a><a href="/activities/53/"><img></a><a href="/activities/me/">me</a>
        <a href="/activities/?month=2027-01">next</a><a href="https://app.industria.be/activities/76/?x=1">b</a>
        """
        XCTAssertEqual(try EventParser.listIds(html), [53, 76])
    }

    func testReadsADetailPage() throws {
        let html = """
        <html><body><nav>Home Inloggen</nav><main><div><img src="/files/activities/b.png"></div><h1>Croque bevraging</h1>
        <div><span class="material-symbols-outlined">calendar_month</span><div><p class="activity-schedule">
          <span>09 februari 2027, 11:00</span><span aria-hidden="true"> – </span><span>15:00</span></p></div></div>
        <div><p>Atrium - Groep T</p><span class="material-symbols-outlined">location_on</span></div>
        <div><p>Laat je stem
         horen!<br>Kom langs.</p></div>
        <a href="/shifts/?a=76" class="btn"><span class="material-symbols-outlined">schedule</span>Shiften bekijken</a>
        </main></body></html>
        """
        let event = try XCTUnwrap(EventParser.detail(id: 76, html: html))
        XCTAssertEqual(event.title, "Croque bevraging")
        XCTAssertEqual(event.end, leuvenDate(2027, 2, 9, 15))
        XCTAssertEqual(event.location, "Atrium - Groep T")
        XCTAssertEqual(event.details, "Laat je stem horen!\nKom langs.")
        XCTAssertEqual(event.imageURL?.absoluteString, "https://app.industria.be/files/activities/b.png")
    }

    func testReadsTheRealWebsite() async throws {
        let events = try await Web.events()
        events.forEach { print("LIVE \($0.id) | \($0.title) | \($0.dateText) | \($0.location ?? "-")") }
        XCTAssertFalse(events.isEmpty)
        XCTAssertFalse(events.contains { $0.details.contains("location_on") || $0.title.isEmpty })
    }

    func testNoticesWhenAVisitorIsNotLoggedIn() async throws {
        let signUps = try await Web.signUps(cookie: "sessionid=not-a-real-session")
        XCTAssertNil(signUps)
    }

    // MARK: Calendars

    private func parse(_ events: String...) throws -> [CalendarEntry] {
        let ics = (["BEGIN:VCALENDAR"] + events.map { "BEGIN:VEVENT\n\($0)\nEND:VEVENT" } + ["END:VCALENDAR"])
            .joined(separator: "\n").replacingOccurrences(of: "\n", with: "\r\n")
        return try CalendarParser.parse(ics, source: .timetable, from: leuvenDate(2027, 2, 1)!, until: leuvenDate(2027, 5, 1)!)
    }

    func testWeeklyClassKeepsItsClockTimeMinusMovedAndSkippedWeeks() throws {
        let entries = try parse(
            """
            UID:a
            SUMMARY:Dynamics\\, part
              one
            LOCATION:GT 03.14.01
            DTSTART;TZID=Romance Standard Time:20270315T083000
            DTEND;TZID=Romance Standard Time:20270315T103000
            RRULE:FREQ=WEEKLY;COUNT=5
            EXDATE;TZID=Romance Standard Time:20270322T083000
            BEGIN:VALARM
            DURATION:PT5M
            END:VALARM
            """,
            """
            UID:a
            SUMMARY:Moved
            RECURRENCE-ID;TZID=Romance Standard Time:20270405T083000
            DTSTART;TZID=Romance Standard Time:20270406T140000
            DTEND;TZID=Romance Standard Time:20270406T160000
            """)
        XCTAssertEqual(entries.map(\.start), [
            leuvenDate(2027, 3, 15, 8, 30), leuvenDate(2027, 3, 29, 8, 30), leuvenDate(2027, 4, 6, 14), leuvenDate(2027, 4, 12, 8, 30),
        ])
        XCTAssertEqual(entries.first?.title, "Dynamics, part one")
        XCTAssertEqual(entries.first?.location, "GT 03.14.01")
    }

    func testTwoDaysAWeekUntilADate() throws {
        let entries = try parse("UID:b\nSUMMARY:Lab\nDTSTART:20270302T100000\nDTEND:20270302T120000\nRRULE:FREQ=WEEKLY;INTERVAL=2;BYDAY=TU,TH;UNTIL=20270318")
        XCTAssertEqual(entries.map(\.start), [
            leuvenDate(2027, 3, 2, 10), leuvenDate(2027, 3, 4, 10), leuvenDate(2027, 3, 16, 10), leuvenDate(2027, 3, 18, 10),
        ])
    }

    func testUTCAndCancelled() throws {
        let entries = try parse(
            "UID:c\nSUMMARY:Chemistry\nDTSTART:20270216T120000Z\nDURATION:PT2H",
            "UID:d\nSUMMARY:Gone\nSTATUS:CANCELLED\nDTSTART:20270217T120000Z\nDTEND:20270217T130000Z")
        XCTAssertEqual(entries.count, 1)
        XCTAssertEqual(entries.first?.start, leuvenDate(2027, 2, 16, 13))
        XCTAssertEqual(entries.first?.end, leuvenDate(2027, 2, 16, 15))
    }

    func testClashNeedsARealOverlap() throws {
        let classes = try parse(
            "UID:1\nSUMMARY:Before\nDTSTART:20270216T080000Z\nDTEND:20270216T100000Z",
            "UID:2\nSUMMARY:During\nDTSTART:20270216T110000Z\nDTEND:20270216T130000Z",
            "UID:3\nSUMMARY:Holiday\nDTSTART;VALUE=DATE:20270216\nDTEND;VALUE=DATE:20270217")
        let event = IndustriaEvent(id: 1, title: "Jobfair", start: leuvenDate(2027, 2, 16, 11)!, end: leuvenDate(2027, 2, 16, 18), location: nil)
        XCTAssertEqual(classes.count, 3)
        XCTAssertEqual(clashes(event, classes).map(\.title), ["During"])
    }

    func testOnlySecureCalendarLinks() {
        XCTAssertEqual(Web.normaliseLink(" webcal://outlook.office365.com/x/calendar.ics ")?.absoluteString, "https://outlook.office365.com/x/calendar.ics")
        XCTAssertNil(Web.normaliseLink("http://example.com/a.ics"))
        XCTAssertNil(Web.normaliseLink("my timetable"))
    }
}
