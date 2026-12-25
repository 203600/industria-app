import Foundation

/// Turns an iCal feed (KU Leuven timetable or Toledo calendar) into entries inside a date window.
///
/// Repeats: daily and weekly rules with INTERVAL, COUNT, UNTIL and BYDAY, plus simple monthly and
/// yearly ones. For any other rule only the first date is shown.
enum CalendarParser {
    struct NotACalendar: Error {}

    private struct Property {
        let name: String
        let params: [String: String]
        let value: String
    }

    private struct Moment {
        let date: Date
        let allDay: Bool
        let zone: TimeZone
    }

    static func parse(_ ics: String, source: CalendarSource, from: Date, until: Date) throws -> [CalendarEntry] {
        guard ics.contains("BEGIN:VCALENDAR") else { throw NotACalendar() }
        let events = readEvents(ics)

        // A moved or cancelled lesson is a separate event that replaces one repeat of the series.
        var replaced = Set<String>()
        for event in events {
            if let uid = first(event, "UID")?.value, let id = first(event, "RECURRENCE-ID").flatMap(moments)?.first {
                replaced.insert(key(uid, id.date))
            }
        }

        var entries: [CalendarEntry] = []
        for event in events {
            if first(event, "STATUS")?.value.uppercased() == "CANCELLED" { continue }
            guard let start = first(event, "DTSTART").flatMap(moments)?.first else { continue }
            let uid = first(event, "UID")?.value ?? ""
            let excluded = Set(event.filter { $0.name == "EXDATE" }.flatMap { moments($0) ?? [] }.map(\.date))
            let extra = event.filter { $0.name == "RDATE" }.flatMap { moments($0) ?? [] }.map(\.date)
            let length: TimeInterval
            if let end = first(event, "DTEND").flatMap(moments)?.first {
                length = max(0, end.date.timeIntervalSince(start.date))
            } else {
                length = first(event, "DURATION").flatMap { duration($0.value) } ?? (start.allDay ? 86_400 : 0)
            }

            var starts = [start.date]
            let rule = first(event, "RRULE")?.value
            if let rule { starts = repeats(rule, start, until: until) }
            starts += extra
            if rule != nil || !extra.isEmpty {
                starts = starts.filter { !excluded.contains($0) && !replaced.contains(key(uid, $0)) }
            }

            let title = first(event, "SUMMARY").map { unescape($0.value) } ?? ""
            let location = first(event, "LOCATION").map { unescape($0.value) } ?? ""
            for begin in Set(starts) {
                let end = begin.addingTimeInterval(length)
                guard begin < until, end > from || begin >= from else { continue }
                entries.append(CalendarEntry(
                    title: title.isEmpty ? t("Untitled", "Zonder titel", "Sans titre") : title, start: begin, end: end,
                    location: location.isEmpty ? nil : location, source: source, allDay: start.allDay))
            }
        }
        return entries.sorted { $0.start < $1.start }
    }

    // MARK: Reading the file

    private static func readEvents(_ ics: String) -> [[Property]] {
        let text = ics.replacingOccurrences(of: "\r\n", with: "\n")
            .replacingOccurrences(of: "\n ", with: "").replacingOccurrences(of: "\n\t", with: "")
        var events: [[Property]] = []
        var current: [Property]?
        var nested = 0
        for line in text.components(separatedBy: "\n") {
            switch line.trimmingCharacters(in: .whitespaces).uppercased() {
            case "BEGIN:VEVENT":
                current = []
                nested = 0
            case "END:VEVENT":
                if let current { events.append(current) }
                current = nil
            case let other where other.hasPrefix("BEGIN:"):
                nested += 1 // an alarm inside an event has its own properties
            case let other where other.hasPrefix("END:"):
                nested -= 1
            default:
                if current != nil, nested == 0, let property = property(line) { current?.append(property) }
            }
        }
        return events
    }

    private static func property(_ line: String) -> Property? {
        var quoted = false
        guard let colon = line.firstIndex(where: {
            if $0 == "\"" { quoted.toggle() }
            return $0 == ":" && !quoted
        }) else { return nil }
        let head = line[..<colon].split(separator: ";").map(String.init)
        guard let name = head.first else { return nil }
        var params: [String: String] = [:]
        for part in head.dropFirst() {
            let pair = part.split(separator: "=", maxSplits: 1).map(String.init)
            if pair.count == 2 { params[pair[0].uppercased()] = pair[1].trimmingCharacters(in: ["\""]) }
        }
        return Property(name: name.uppercased(), params: params, value: String(line[line.index(after: colon)...]))
    }

    private static func first(_ event: [Property], _ name: String) -> Property? { event.first { $0.name == name } }

    private static func key(_ uid: String, _ date: Date) -> String { "\(uid)|\(date.timeIntervalSince1970)" }

    private static func unescape(_ value: String) -> String {
        value.replacingOccurrences(of: "\\n", with: "\n", options: .caseInsensitive)
            .replacingOccurrences(of: "\\,", with: ",").replacingOccurrences(of: "\\;", with: ";")
            .replacingOccurrences(of: "\\\\", with: "\\").trimmingCharacters(in: .whitespacesAndNewlines)
    }

    // MARK: Dates

    private static func moments(_ property: Property) -> [Moment]? {
        let zone = property.params["TZID"].map(timeZone) ?? leuven
        return property.value.split(separator: ",").compactMap { moment(String($0), zone) }
    }

    private static func moment(_ raw: String, _ zone: TimeZone) -> Moment? {
        let text = raw.trimmingCharacters(in: .whitespaces)
        let utc = text.hasSuffix("Z")
        let digits = text.filter(\.isNumber).compactMap { $0.wholeNumberValue }
        guard digits.count == 8 || digits.count == 14 else { return nil }
        func number(_ range: Range<Int>) -> Int { digits[range].reduce(0) { $0 * 10 + $1 } }
        let zone = utc ? TimeZone(identifier: "UTC")! : zone
        var parts = DateComponents(year: number(0..<4), month: number(4..<6), day: number(6..<8))
        if digits.count == 14 {
            parts.hour = number(8..<10)
            parts.minute = number(10..<12)
            parts.second = number(12..<14)
        }
        guard let date = calendar(zone).date(from: parts) else { return nil }
        return Moment(date: date, allDay: digits.count == 8, zone: zone)
    }

    /// Outlook uses Windows zone names. Unknown names fall back to Leuven time.
    private static func timeZone(_ name: String) -> TimeZone {
        let windows = [
            "Romance Standard Time": "Europe/Brussels", "W. Europe Standard Time": "Europe/Berlin",
            "Central Europe Standard Time": "Europe/Budapest", "Central European Standard Time": "Europe/Warsaw",
            "GMT Standard Time": "Europe/London", "Greenwich Standard Time": "Atlantic/Reykjavik",
            "UTC": "UTC", "tzone://Microsoft/Utc": "UTC",
        ]
        return TimeZone(identifier: windows[name] ?? name) ?? leuven
    }

    private static func calendar(_ zone: TimeZone) -> Calendar {
        var calendar = Calendar(identifier: .gregorian)
        calendar.timeZone = zone
        calendar.firstWeekday = 2
        return calendar
    }

    /// "PT1H30M", "P1D" and similar.
    private static func duration(_ value: String) -> TimeInterval? {
        var total = 0.0
        var number = ""
        for character in value.uppercased() {
            if character.isNumber { number.append(character); continue }
            let seconds: Double
            switch character {
            case "W": seconds = 604_800
            case "D": seconds = 86_400
            case "H": seconds = 3_600
            case "M": seconds = 60
            case "S": seconds = 1
            case "P", "T", "+": continue
            default: return nil
            }
            total += (Double(number) ?? 0) * seconds
            number = ""
        }
        return total
    }

    // MARK: Repeats

    /// Start dates of a repeating event before `until`. Steps through calendar days, so a class
    /// keeps its clock time when summer time begins or ends.
    private static func repeats(_ rule: String, _ start: Moment, until: Date) -> [Date] {
        var parts: [String: String] = [:]
        for part in rule.uppercased().split(separator: ";") {
            let pair = part.split(separator: "=", maxSplits: 1).map(String.init)
            if pair.count == 2 { parts[pair[0]] = pair[1] }
        }
        let calendar = calendar(start.zone)
        let interval = max(1, parts["INTERVAL"].flatMap { Int($0) } ?? 1)
        let count = parts["COUNT"].flatMap { Int($0) } ?? Int.max
        var limit = until
        if let raw = parts["UNTIL"], let last = moment(raw, start.zone) {
            // A date without a time includes that whole day.
            let end = last.allDay ? last.date.addingTimeInterval(86_399) : last.date
            limit = min(limit, end.addingTimeInterval(1))
        }
        let days = ["MO": 0, "TU": 1, "WE": 2, "TH": 3, "FR": 4, "SA": 5, "SU": 6]
        let byDay = parts["BYDAY"]?.split(separator: ",").map { days[String($0)] }
        let supported = Set(["FREQ", "INTERVAL", "COUNT", "UNTIL", "BYDAY", "WKST"])
        guard Set(parts.keys).isSubset(of: supported), byDay?.contains(nil) != true else { return [start.date] }

        var result: [Date] = []
        func add(_ date: Date) -> Bool {
            guard date < limit, result.count < count else { return false }
            if date >= start.date { result.append(date) }
            return true
        }

        switch parts["FREQ"] {
        case "WEEKLY":
            let weekday = (calendar.component(.weekday, from: start.date) + 5) % 7
            let offsets = (byDay?.compactMap { $0 } ?? [weekday]).sorted()
            var week = 0
            while true {
                for offset in offsets {
                    guard let date = calendar.date(byAdding: .day, value: week * 7 * interval + offset - weekday, to: start.date),
                          add(date) else { return result }
                }
                week += 1
            }
        case "DAILY", "MONTHLY", "YEARLY":
            if byDay != nil { return [start.date] }
            let unit: Calendar.Component = parts["FREQ"] == "DAILY" ? .day : parts["FREQ"] == "MONTHLY" ? .month : .year
            var step = 0
            while let date = calendar.date(byAdding: unit, value: step * interval, to: start.date), add(date) { step += 1 }
            return result
        default:
            return [start.date]
        }
    }
}
