import XCTest
@testable import OrbitCore

final class WeekTests: XCTestCase {
    private var calendar: Calendar = {
        var c = Calendar(identifier: .gregorian)
        c.timeZone = TimeZone(identifier: "America/New_York")!
        return c
    }()
    private let locale = Locale(identifier: "en_US")

    private func at(_ y: Int, _ m: Int, _ d: Int, _ h: Int, _ min: Int) -> Date {
        calendar.date(from: DateComponents(year: y, month: m, day: d, hour: h, minute: min))!
    }

    private func call(_ id: Int64, _ when: Date, minutes: Int, _ direction: CallDirection = .outgoing, contact: Int64 = 1) -> CallEvent {
        CallEvent(id: id, contactId: contact, occurredAt: when, direction: direction, durationSec: minutes * 60, source: .callLog)
    }

    func testThisWeekIsHomesStrip() {
        let today = at(2026, 10, 7, 15, 0)
        let calls = [call(1, at(2026, 10, 6, 18, 40), minutes: 14), call(2, at(2026, 9, 20, 9, 0), minutes: 10)]
        XCTAssertEqual(WeekLayout.week(calls: calls, today: today, weeksBack: 0, calendar: calendar),
                       Rhythm.week(calls: calls, today: today, calendar: calendar))
        XCTAssertEqual(WeekLayout.furthestWeekBack(calls: calls, today: today, calendar: calendar), 2)
    }

    func testABlockSitsAtItsClockTimeEvenOnADaylightSavingDay() {
        // 1 November 2026 is the fall-back day in New York: 25 hours long.
        let today = at(2026, 11, 1, 22, 0)
        let days = WeekLayout.week(calls: [call(1, at(2026, 11, 1, 18, 40), minutes: 14)], today: today, weeksBack: 0, calendar: calendar)
        let block = WeekLayout.blocks(days, calendar: calendar).first
        XCTAssertEqual(block?.day, 6)
        XCTAssertEqual(block?.startMinute, 18 * 60 + 40)
        XCTAssertEqual(block?.endMinute, 18 * 60 + 40 + 21) // the floor
    }

    func testACallPastMidnightStopsAtTheBottomOfItsDay() {
        let today = at(2026, 10, 8, 12, 0)
        let days = WeekLayout.week(calls: [call(1, at(2026, 10, 7, 23, 30), minutes: 90)], today: today, weeksBack: 0, calendar: calendar)
        let block = WeekLayout.blocks(days, calendar: calendar).first
        XCTAssertEqual(block?.day, 5)
        XCTAssertEqual(block?.endMinute, WeekLayout.minutesInDay)
    }

    func testShortCallsAreLeftOutAndCloseCallsSitSideBySide() {
        let today = at(2026, 10, 7, 23, 0)
        let calls = [
            call(1, at(2026, 10, 7, 9, 0), minutes: 2),   // under three minutes: not drawn
            call(2, at(2026, 10, 7, 10, 0), minutes: 5),
            call(3, at(2026, 10, 7, 10, 30), minutes: 5), // within the first's 72-minute target
            call(4, at(2026, 10, 7, 14, 0), minutes: 5),  // clear of both
        ]
        let blocks = WeekLayout.blocks(WeekLayout.week(calls: calls, today: today, weeksBack: 0, calendar: calendar), calendar: calendar)
        XCTAssertEqual(blocks.map(\.call.id), [2, 3, 4])
        XCTAssertEqual(blocks.map(\.lane), [0, 1, 0])
        XCTAssertEqual(blocks.map(\.lanes), [2, 2, 1])
    }

    func testTheHeadingAndTheSpokenDay() {
        let today = at(2026, 10, 4, 12, 0)
        let earlier = WeekLayout.week(calls: [], today: today, weeksBack: 1, calendar: calendar)
        XCTAssertEqual(WeekLayout.heading(earlier, weeksBack: 0, calendar: calendar, locale: locale), "This week")
        XCTAssertEqual(WeekLayout.heading(earlier, weeksBack: 1, calendar: calendar, locale: locale), "Sep 21 to Sep 27")
        let newYear = WeekLayout.week(calls: [], today: at(2026, 1, 9, 12, 0), weeksBack: 1, calendar: calendar)
        XCTAssertEqual(WeekLayout.heading(newYear, weeksBack: 1, calendar: calendar, locale: locale), "Dec 27, 2025 to Jan 2, 2026")

        let day = RhythmDay(start: at(2026, 9, 30, 0, 0), calls: [
            call(1, at(2026, 9, 30, 13, 15), minutes: 9, .incoming, contact: 7),
            call(2, at(2026, 9, 30, 18, 40), minutes: 14, .outgoing, contact: 8),
        ])
        let names: [Int64: String] = [7: "Alex Kim", 8: "Sarah Chen"]
        // The times are the phone's own clock style, so check around them.
        let spoken = WeekLayout.spokenDay(day, name: { names[$0] ?? "Someone" }, calendar: calendar, locale: locale)
        XCTAssertTrue(spoken.hasPrefix("Wednesday, September 30, 2 calls: Alex Kim called you at 1:15"), spoken)
        XCTAssertTrue(spoken.contains("for 9 min. You called Sarah Chen at 6:40"), spoken)
        XCTAssertTrue(spoken.hasSuffix("for 14 min."), spoken)
        XCTAssertEqual(WeekLayout.spokenDay(RhythmDay(start: at(2026, 10, 2, 0, 0), calls: []), name: { _ in "" }, calendar: calendar, locale: locale),
                       "Friday, October 2, No calls")
    }
}
