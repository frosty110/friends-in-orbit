import Foundation

/// A list's nudge days and times (NOTIF-10), in Android's stored JSON:
/// `{"days":["MONDAY",...],"times":["10:00"]}`, so a list means the same on
/// both phones. Days are a set; times keep their order.
public struct NudgeSchedule: Codable, Equatable, Sendable {
    public enum Day: String, Codable, CaseIterable, Sendable, Comparable {
        case MONDAY, TUESDAY, WEDNESDAY, THURSDAY, FRIDAY, SATURDAY, SUNDAY

        /// Foundation's weekday number: 1 is Sunday, 7 is Saturday.
        public var weekday: Int {
            switch self {
            case .SUNDAY: return 1
            case .MONDAY: return 2
            case .TUESDAY: return 3
            case .WEDNESDAY: return 4
            case .THURSDAY: return 5
            case .FRIDAY: return 6
            case .SATURDAY: return 7
            }
        }

        public static func < (a: Day, b: Day) -> Bool {
            allCases.firstIndex(of: a)! < allCases.firstIndex(of: b)!
        }
    }

    /// A time of day to the minute, stored as "HH:mm".
    public struct Time: Codable, Equatable, Hashable, Sendable, Comparable {
        public let hour: Int
        public let minute: Int

        public init?(hour: Int, minute: Int) {
            guard (0 ..< 24).contains(hour), (0 ..< 60).contains(minute) else { return nil }
            self.hour = hour
            self.minute = minute
        }

        public init(from decoder: Decoder) throws {
            let text = try decoder.singleValueContainer().decode(String.self)
            let parts = text.split(separator: ":").compactMap { Int($0) }
            guard parts.count == 2, let time = Time(hour: parts[0], minute: parts[1]) else {
                throw DecodingError.dataCorrupted(.init(codingPath: decoder.codingPath, debugDescription: "Not an HH:mm time"))
            }
            self = time
        }

        public func encode(to encoder: Encoder) throws {
            var container = encoder.singleValueContainer()
            try container.encode(text)
        }

        public var text: String { String(format: "%02d:%02d", hour, minute) }

        public static func < (a: Time, b: Time) -> Bool { (a.hour, a.minute) < (b.hour, b.minute) }
    }

    public var days: Set<Day>
    public var times: [Time]

    public init(days: Set<Day>, times: [Time]) {
        self.days = days
        self.times = times
    }

    /// Every day at 10:00, Android's default: a new list nudges unless the
    /// person turns it off.
    public static let `default` = NudgeSchedule(days: Set(Day.allCases), times: [Time(hour: 10, minute: 0)!])

    /// The stored JSON, or the default when it is missing or unreadable, as
    /// Android's `fromStoredJson` reads it.
    public static func fromStoredJSON(_ json: String?) -> NudgeSchedule {
        guard let json, !json.trimmingCharacters(in: .whitespaces).isEmpty,
              let data = json.data(using: .utf8),
              let schedule = try? JSONDecoder().decode(NudgeSchedule.self, from: data) else { return .default }
        return schedule
    }

    /// Android's key order and day order, so the JSON matches byte for byte.
    public func encodedJSON() -> String {
        let days = Day.allCases.filter(days.contains).map { "\"\($0.rawValue)\"" }.joined(separator: ",")
        let times = times.map { "\"\($0.text)\"" }.joined(separator: ",")
        return "{\"days\":[\(days)],\"times\":[\(times)]}"
    }
}

/// One repeating nudge for the system to deliver: a list, a weekday, a time.
public struct NudgeRequest: Equatable, Sendable {
    public let listId: Int64
    public let weekday: Int
    public let time: NudgeSchedule.Time

    public var identifier: String { "nudge.\(listId).\(weekday).\(time.text)" }
}

/// Which nudges should be waiting with the system right now. iOS has no
/// worker that runs at the slot (Android's chain, NOTIF-12), so Orbit
/// registers repeating calendar nudges and replans after every change.
public enum NudgePlan {
    /// iOS keeps at most 64 pending notifications per app.
    public static let systemLimit = 64

    /// Lists in their order, leaving out archived lists (NOTIF-11), lists
    /// with nudges paused, and lists with no one on them. Past the system's
    /// limit the later lists' slots are left out.
    public static func requests(lists: [OrbitList], memberCount: (Int64) -> Int) -> [NudgeRequest] {
        var out: [NudgeRequest] = []
        for list in lists.sorted(by: { ($0.sortOrder, $0.id) < ($1.sortOrder, $1.id) }) {
            guard !list.isArchived, list.sendsNudges, memberCount(list.id) > 0 else { continue }
            let schedule = NudgeSchedule.fromStoredJSON(list.nudgeScheduleJSON)
            for day in schedule.days.sorted() {
                for time in Set(schedule.times).sorted() {
                    out.append(NudgeRequest(listId: list.id, weekday: day.weekday, time: time))
                }
            }
        }
        return Array(out.prefix(systemLimit))
    }
}
