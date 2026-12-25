import SwiftUI

/// One colour for each course, the same in the course list, announcements, deadlines and the agenda.
struct CourseColors {
    /// Dark enough for white text on top. CourseColors.kt has the same colours.
    private static let palette = [
        0x2747A8, 0xB4233C, 0x0F766E, 0x7C3AED, 0xBE185D, 0x15803D, 0x475569, 0x0369A1, 0x9F1239, 0x4D7C0F,
    ].map(Color.init(hex:))

    private var byName: [String: Color] = [:]

    init(courses: [String], classes: [String]) {
        for name in courses where byName[name] == nil { byName[name] = next }
        for name in Set(classes).sorted() where byName[name] == nil {
            // The timetable and Toledo often write the same course a little differently.
            let same = courses.first { $0.localizedCaseInsensitiveContains(name) || name.localizedCaseInsensitiveContains($0) }
            byName[name] = same.flatMap { byName[$0] } ?? next
        }
    }

    private var next: Color { Self.palette[byName.count % Self.palette.count] }

    subscript(name: String?) -> Color? { name.flatMap { byName[$0] } }
}

extension Color {
    init(hex: Int) {
        self.init(red: Double(hex >> 16 & 255) / 255, green: Double(hex >> 8 & 255) / 255, blue: Double(hex & 255) / 255)
    }
}
