import Foundation

/// One call's block on the Week screen (HOME-13): which day, where it sits on
/// that day's clock, and its lane when blocks sit side by side.
public struct WeekBlock: Equatable, Sendable, Identifiable {
    public let call: CallEvent
    /// 0 is the week's first day, 6 its last.
    public let day: Int
    /// Minutes after midnight on the clock, top and bottom of the block.
    public let startMinute: Double
    public let endMinute: Double
    /// Side by side: this block's lane, of `lanes` in its group.
    public let lane: Int
    public let lanes: Int
    public var id: Int64 { call.id }
}

/// The Week screen's arithmetic, ported from Android's week layout, so the
/// chart and Home's strip agree call for call (HOME-13, HOME-15).
public enum WeekLayout {
    /// A block is never shorter than this, so a three-minute call is still a
    /// small block; the day sheet gives each call's real length.
    public static let floorMinutes: Double = 21
    /// A block's tap target is 48 points at 40 points an hour: 72 minutes.
    /// Blocks whose targets would overlap sit side by side.
    public static let targetMinutes: Double = 72
    public static let minutesInDay: Double = 24 * 60

    /// The seven days `weeksBack` weeks before the seven ending today. Week 0
    /// is Home's strip, day for day (Rhythm.week).
    public static func week(calls: [CallEvent], today: Date, weeksBack: Int, calendar: Calendar = .current) -> [RhythmDay] {
        let end = calendar.date(byAdding: .day, value: -7 * weeksBack, to: today) ?? today
        return Rhythm.week(calls: calls, today: end, calendar: calendar)
    }

    /// How far back the weeks go: to the week holding the earliest call
    /// Orbit keeps a block for. 0 when there is none.
    public static func furthestWeekBack(calls: [CallEvent], today: Date, calendar: Calendar = .current) -> Int {
        guard let first = calls.filter({ $0.durationSec >= Rhythm.minSeconds }).map(\.occurredAt).min() else { return 0 }
        let days = calendar.dateComponents([.day], from: calendar.startOfDay(for: first), to: calendar.startOfDay(for: today)).day ?? 0
        return max(0, days / 7)
    }

    /// Every block of a week. A block starts at the call's time on the wall
    /// clock (so a daylight-saving day still puts 6:40pm at 6:40pm), is as
    /// tall as the call or the floor, and stops at the bottom of its day.
    public static func blocks(_ days: [RhythmDay], calendar: Calendar = .current) -> [WeekBlock] {
        days.enumerated().flatMap { index, day in
            let placed = day.calls.map { call -> (CallEvent, Double, Double) in
                let parts = calendar.dateComponents([.hour, .minute, .second], from: call.occurredAt)
                let start = Double((parts.hour ?? 0) * 60 + (parts.minute ?? 0)) + Double(parts.second ?? 0) / 60
                let end = min(minutesInDay, start + max(Double(call.durationSec) / 60, floorMinutes))
                return (call, start, end)
            }
            return lanes(placed).map { item in
                WeekBlock(call: item.call, day: index, startMinute: item.start, endMinute: item.end, lane: item.lane, lanes: item.lanes)
            }
        }
    }

    /// Greedy lanes: a group is a run of blocks whose targets overlap; each
    /// takes the first lane free at its start.
    private static func lanes(_ placed: [(CallEvent, Double, Double)]) -> [(call: CallEvent, start: Double, end: Double, lane: Int, lanes: Int)] {
        let sorted = placed.sorted { ($0.1, $0.0.id) < ($1.1, $1.0.id) }
        var result: [(call: CallEvent, start: Double, end: Double, lane: Int, lanes: Int)] = []
        var group: [(call: CallEvent, start: Double, end: Double, lane: Int)] = []
        var laneEnds: [Double] = []
        var groupEnd = -Double.infinity
        func flush() {
            let count = max(1, laneEnds.count)
            result += group.map { ($0.call, $0.start, $0.end, $0.lane, count) }
            group = []
            laneEnds = []
        }
        for (call, start, end) in sorted {
            let targetEnd = start + max(end - start, targetMinutes)
            if start >= groupEnd {
                flush()
                groupEnd = targetEnd
            } else {
                groupEnd = max(groupEnd, targetEnd)
            }
            let lane = laneEnds.firstIndex { $0 <= start } ?? laneEnds.count
            if lane == laneEnds.count { laneEnds.append(targetEnd) } else { laneEnds[lane] = targetEnd }
            group.append((call, start, end, lane))
        }
        flush()
        return result
    }

    /// The heading: "This week", or the dates, "28 Sep to 4 Oct", with
    /// years when the week reaches into another year.
    public static func heading(_ days: [RhythmDay], weeksBack: Int, calendar: Calendar = .current, locale: Locale = .current) -> String {
        guard weeksBack > 0, let first = days.first?.start, let last = days.last?.start else { return "This week" }
        let crosses = calendar.component(.year, from: first) != calendar.component(.year, from: last)
        let format = DateFormatter()
        format.calendar = calendar
        format.locale = locale
        format.timeZone = calendar.timeZone
        format.setLocalizedDateFormatFromTemplate(crosses ? "dMMMyyyy" : "dMMM")
        return "\(format.string(from: first)) to \(format.string(from: last))"
    }

    /// A day as VoiceOver hears it: "Wednesday 30 September, 2 calls: Alex
    /// Kim called you at 1:15 PM for 9 min. You called Sarah Chen at 6:40 PM
    /// for 14 min.", or "Friday 2 October, No calls".
    public static func spokenDay(_ day: RhythmDay, name: (Int64) -> String, calendar: Calendar = .current, locale: Locale = .current) -> String {
        let dayFormat = DateFormatter()
        dayFormat.calendar = calendar
        dayFormat.locale = locale
        dayFormat.timeZone = calendar.timeZone
        dayFormat.setLocalizedDateFormatFromTemplate("EEEEdMMMM")
        let title = dayFormat.string(from: day.start)
        guard !day.calls.isEmpty else { return "\(title), No calls" }
        let time = DateFormatter()
        time.calendar = calendar
        time.locale = locale
        time.timeZone = calendar.timeZone
        time.timeStyle = .short
        time.dateStyle = .none
        let lines = day.calls.map { call -> String in
            let who = name(call.contactId)
            let minutes = max(1, Int((Double(call.durationSec) / 60).rounded()))
            let at = time.string(from: call.occurredAt)
            return call.direction == .outgoing
                ? "You called \(who) at \(at) for \(minutes) min."
                : "\(who) called you at \(at) for \(minutes) min."
        }
        let count = day.calls.count == 1 ? "1 call" : "\(day.calls.count) calls"
        return "\(title), \(count): \(lines.joined(separator: " "))"
    }
}
