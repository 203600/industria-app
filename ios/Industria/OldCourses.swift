import Foundation

/// The courses that Toledo no longer gives the student, such as those of last year. Their files can't be
/// downloaded again, so `kept` holds on to them. The list is in `kept` too, so it goes when the student logs out.
/// OldCourses.kt does the same.
struct OldCourses: Sendable {
    private static let list = "all courses"
    let kept: Kept

    /// Remembers every course that the student had, also the `current` ones, which can be gone the next time.
    func remember(_ current: [Course], before: [Course] = []) {
        var seen = Set<String>()
        write((current + before + read()).filter { seen.insert($0.id).inserted })
        // Toledo can have some of them again.
        current.forEach { kept.release($0.id) }
    }

    func without(_ current: [Course]) -> [Course] {
        let now = Set(current.map(\.id))
        return read().filter { !now.contains($0.id) }
    }

    func forget(_ id: String) {
        write(read().filter { $0.id != id })
        kept.release(id)
    }

    private func read() -> [Course] { kept.data(Self.list).flatMap { try? JSONDecoder().decode([Course].self, from: $0) } ?? [] }

    private func write(_ courses: [Course]) { if let data = try? JSONEncoder().encode(courses) { kept.keep(Self.list, data) } }
}
