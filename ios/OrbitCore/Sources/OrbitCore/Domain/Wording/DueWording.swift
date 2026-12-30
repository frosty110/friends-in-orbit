import Foundation

/// The "when" the card says, in the Android app's words (`strings_card.xml`):
/// "later today", "tomorrow", "on Friday" within the week (CARD-10 names the
/// calendar day), then "in 2 weeks". Pure, so it is tested here and the
/// screens never decide it for themselves.
public enum DueWording {
    public static func when(_ due: Date, now: Date, calendar: Calendar = .current) -> String {
        let startNow = calendar.startOfDay(for: now)
        let startDue = calendar.startOfDay(for: due)
        let days = calendar.dateComponents([.day], from: startNow, to: startDue).day ?? 0
        switch days {
        case ...0:
            return "later today"
        case 1:
            return "tomorrow"
        case 2...6:
            let formatter = DateFormatter()
            formatter.calendar = calendar
            formatter.locale = calendar.locale ?? .current
            formatter.timeZone = calendar.timeZone
            formatter.setLocalizedDateFormatFromTemplate("EEEE")
            return "on \(formatter.string(from: due))"
        default:
            if days < 14 { return "in \(days) days" }
            let weeks = days / 7
            if weeks < 9 { return "in \(weeks) weeks" }
            let months = max(days / 30, 2)
            return "in \(months) months"
        }
    }

    /// "Spoke today." and its siblings, for the card's line about the last call.
    public static func spoke(_ last: Date, now: Date, calendar: Calendar = .current) -> String {
        let days = calendar.dateComponents([.day], from: calendar.startOfDay(for: last), to: calendar.startOfDay(for: now)).day ?? 0
        switch days {
        case ...0: return "Spoke today."
        case 1: return "Spoke yesterday."
        case 2..<14: return "Spoke \(days) days ago."
        case 14..<60: return "Spoke \(days / 7) weeks ago."
        default: return "Spoke \(days / 30) months ago."
        }
    }
}
