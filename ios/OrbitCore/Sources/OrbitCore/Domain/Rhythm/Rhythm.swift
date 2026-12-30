import Foundation

/// One day of a list's week row (HOME-15): the calls that day, in order.
public struct RhythmDay: Equatable, Sendable, Identifiable {
    public let start: Date
    public let calls: [CallEvent]
    public var id: Date { start }

    public var totalSeconds: Int { calls.reduce(0) { $0 + $1.durationSec } }
}

/// Where one call's segment sits on its day's track, in points.
public struct RhythmSegment: Equatable, Sendable {
    public let start: Double
    public let width: Double
}

/// The week row's arithmetic, ported from Android's `bucketRhythm` (HomeFeed.kt)
/// and `rhythmSegments` (HomeScreen.kt) so both apps draw the same strip.
public enum Rhythm {
    /// A call shorter than this is not drawn, as on Android (`MIN_RHYTHM_SECONDS`).
    public static let minSeconds = 180

    /// The seven days ending today, oldest first, each with its calls.
    public static func week(
        calls: [CallEvent],
        today: Date,
        calendar: Calendar = .current,
        days: Int = 7
    ) -> [RhythmDay] {
        let lastStart = calendar.startOfDay(for: today)
        let starts = (0 ..< days).compactMap { offset in
            calendar.date(byAdding: .day, value: offset - (days - 1), to: lastStart)
        }
        let kept = calls
            .filter { $0.durationSec >= minSeconds }
            .sorted { $0.occurredAt < $1.occurredAt }
        let byDay = Dictionary(grouping: kept) { calendar.startOfDay(for: $0.occurredAt) }
        return starts.map { RhythmDay(start: $0, calls: byDay[$0] ?? []) }
    }

    /// Lays a day's calls on a track `width` wide. The busiest day of the week
    /// fills its track; a segment is at least `least` wide; a day too full for
    /// its floors is fitted so every call keeps a segment, the track is never
    /// overrun, and a longer call is never shorter than a shorter one.
    public static func segments(
        seconds: [Int],
        busiest: Int,
        width: Double,
        gap: Double,
        least: Double
    ) -> [RhythmSegment] {
        let n = seconds.count
        guard n > 0, width > 0 else { return Array(repeating: RhythmSegment(start: 0, width: 0), count: n) }
        let g = n == 1 ? 0 : min(gap, width / 2 / Double(n - 1))
        let budget = width - g * Double(n - 1)
        let floor = min(least, budget / Double(n))
        let scale = Double(max(busiest, 1))
        let wanted = seconds.map { max(floor, min(max(Double($0) / scale, 0), 1) * budget) }
        let total = wanted.reduce(0, +)
        let widths: [Double]
        if total <= budget {
            widths = wanted
        } else {
            let keep = min(floor, budget / Double(n + 1))
            let room = budget - keep * Double(n)
            let excess = total - keep * Double(n)
            widths = wanted.map { keep + ($0 - keep) * room / excess }
        }
        var x = 0.0
        return widths.map { w in
            defer { x += w + g }
            return RhythmSegment(start: x, width: w)
        }
    }

    /// What VoiceOver hears for a day: "Thursday 1 October, 2 calls. You called 1 · They called 1." (Android's home_rhythm_day_a11y)
    public static func spokenDay(_ day: RhythmDay, calendar: Calendar = .current, locale: Locale = .current) -> String {
        let format = DateFormatter()
        format.calendar = calendar
        format.locale = locale
        format.timeZone = calendar.timeZone
        format.setLocalizedDateFormatFromTemplate("EEEEdMMMM")
        let name = format.string(from: day.start)
        guard !day.calls.isEmpty else { return "\(name), No calls" }
        let you = day.calls.filter { $0.direction == .outgoing }.count
        let them = day.calls.count - you
        var sides: [String] = []
        if you > 0 { sides.append("You called \(you)") }
        if them > 0 { sides.append("They called \(them)") }
        let count = day.calls.count == 1 ? "1 call" : "\(day.calls.count) calls"
        return "\(name), \(count). \(sides.joined(separator: " · "))."
    }
}
