import Foundation

/// A building in KU Leuven's campus guide. `code` is how KU Loket writes it, such as "MSI1".
struct Building {
    let number, code, name, address: String
}

/// A room as KU Loket writes it, such as "MSI1 - 00.20 (aula)". Places.kt does the same.
struct Place: Hashable {
    let text: String
    let code, number: String?

    init(_ text: String) {
        self.text = text
        // Most numbers are like 00.20, and 00.2.02 or 03.13.05 at Groep T. A few have letters, such as 03.B040.
        let match = text.firstMatch(of: /^(\S+) - (\d\d\.[\w.]+)/)
        code = match.map { String($0.1) }
        number = match.map { String($0.2) }
    }

    var building: Building? { code.flatMap { code in Self.buildings.first { $0.code == code } } }

    /// The room's own page in the campus guide, with its plan and photos.
    var page: String? {
        guard let building, let number, Self.roomNumber(number) == number else { return nil }
        // The guide leaves the dots out, and writes 00.20 as 000020.
        let parts = number.components(separatedBy: ".")
        let digits = parts.count == 2 ? parts[0] + "00" + parts[1] : parts.joined()
        return "https://www.kuleuven.be/kulag/\(Lang.shared.code == "nl" ? "nl" : "en")/lokaal/\(building.number)-\(digits)/onderwijs"
    }

    private static let between = "; "

    /// Lines of number, code, name and address, taken from https://www.kuleuven.be/kulag.
    private static let buildings: [Building] = {
        guard let file = Bundle.main.url(forResource: "buildings", withExtension: "txt"), let lines = try? String(contentsOf: file, encoding: .utf8) else { return [] }
        return lines.components(separatedBy: "\n").map { $0.components(separatedBy: "|") }.filter { $0.count == 4 }
            .map { Building(number: $0[0], code: $0[1], name: $0[2], address: $0[3]) }
    }()

    static func all(_ location: String?) -> [Place] { location?.components(separatedBy: between).map { Place($0) } ?? [] }

    static func join(_ places: [String]) -> String? {
        var once: [String] = []
        for place in places where !once.contains(place) { once.append(place) }
        return once.isEmpty ? nil : once.joined(separator: between)
    }

    /// 0.61.2 and 0.61.3 took the ICTS in the name of a PC room for its building.
    static func corrected(_ location: String?) -> String? {
        location?.replacingOccurrences(of: #"(^|; )ICTS - (?=\S+ \(ICTS)"#, with: "$1", options: .regularExpression)
    }

    /// A room in KU Loket's answer. It gives the building's code as mnemonic, the number and the name. In case
    /// that changes, this also looks in the other fields, but never takes a building from the room's name.
    static func read(_ room: [String: Any]) -> String? {
        func field(_ key: String) -> String? {
            guard let text = (room[key] as? String)?.trimmingCharacters(in: .whitespaces), !text.isEmpty else { return nil }
            return text
        }
        let texts = readable(room), name = field("roomName"), mnemonic = field("mnemonic")
        let id = strings(room).lazy.compactMap { $0.firstMatch(of: /(\d{3}-\d\d)-(\d{6})(?:\D|$)/) }.first
        var number = field("roomNumber").flatMap { $0.contains(".") ? $0 : nil } ?? texts.lazy.compactMap(roomNumber).first
        if number == nil, let digits = id.map({ Array($0.2) }) {
            let a = String(digits[0...1]), b = String(digits[2...3]), c = String(digits[4...5])
            number = b == "00" ? "\(a).\(c)" : "\(a).\(b).\(c)"
        }
        var building: Building?
        if let mnemonic {
            let code = mnemonic.components(separatedBy: " ")[0]
            building = buildings.first { $0.code == code }
        } else {
            building = id.flatMap { id in buildings.first { $0.number == String(id.1) } }
            if building == nil { building = texts.filter { $0 != name }.lazy.compactMap { text in buildings.first { $0.number == text || $0.code == text } }.first }
        }
        if number == nil && building == nil {
            let all = [name].compactMap { $0 } + texts.filter { $0 != name }
            return all.isEmpty ? nil : all.joined(separator: ", ")
        }
        let code = building?.code ?? mnemonic
        let kind = name == number || name == code ? nil : name
        let head: String
        if let kind, let number, kind.contains(number) {
            head = code.map { kind.contains($0) ? kind : "\($0) - \(kind)" } ?? kind
        } else {
            head = [code, number].compactMap { $0 }.joined(separator: " - ") + (kind.map { " (\($0))" } ?? "")
        }
        let address = building == nil ? ["buildingName", "street", "city"].compactMap(field).filter { !head.contains($0) } : []
        return ([head] + address).joined(separator: ", ")
    }

    private static func roomNumber(_ text: String) -> String? {
        text.range(of: #"(?<![\d.:])\d\d\.(?:\d{1,2}\.)?\d\d(?![\d.:])"#, options: .regularExpression).map { String(text[$0]) }
    }

    private static func strings(_ value: Any) -> [String] {
        if let fields = value as? [String: Any] { return fields.keys.sorted().flatMap { strings(fields[$0]!) } }
        if let list = value as? [Any] { return list.flatMap(strings) }
        return (value as? String).map { [$0] } ?? []
    }

    /// Everything readable in `room`, without links, internal keys and dates.
    private static func readable(_ room: [String: Any]) -> [String] {
        var once: [String] = []
        for text in strings(room.filter { $0.key != "__metadata" && $0.key != "__deferred" }).map({ $0.trimmingCharacters(in: .whitespaces) })
        where (2...80).contains(text.count) && !text.contains("://") && !text.hasPrefix("/Date") && !once.contains(text)
            && text.range(of: #"^(PT\d.*|[a-zA-Z]?\d{7,}|[0-9A-Fa-f-]{32,})$"#, options: .regularExpression) == nil { once.append(text) }
        return once
    }
}
