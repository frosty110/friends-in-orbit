import XCTest
@testable import OrbitCore

final class DueWordingTests: XCTestCase {
    var calendar: Calendar = {
        var c = Calendar(identifier: .gregorian)
        c.timeZone = TimeZone(identifier: "UTC")!
        c.locale = Locale(identifier: "en_US_POSIX")
        return c
    }()

    // T0 is Thursday 2026-01-01, 12:00 UTC.
    func day(_ n: Double) -> Date { T0.addingTimeInterval(n * 24 * 3600) }

    func testWhen() {
        XCTAssertEqual(DueWording.when(T0.addingTimeInterval(-3600), now: T0, calendar: calendar), "later today")
        XCTAssertEqual(DueWording.when(T0.addingTimeInterval(3600), now: T0, calendar: calendar), "later today")
        XCTAssertEqual(DueWording.when(day(1), now: T0, calendar: calendar), "tomorrow")
        XCTAssertEqual(DueWording.when(day(2), now: T0, calendar: calendar), "on Saturday")
        XCTAssertEqual(DueWording.when(day(6), now: T0, calendar: calendar), "on Wednesday")
        XCTAssertEqual(DueWording.when(day(10), now: T0, calendar: calendar), "in 10 days")
        XCTAssertEqual(DueWording.when(day(21), now: T0, calendar: calendar), "in 3 weeks")
        XCTAssertEqual(DueWording.when(day(90), now: T0, calendar: calendar), "in 3 months")
    }

    func testSpoke() {
        XCTAssertEqual(DueWording.spoke(T0, now: T0, calendar: calendar), "Spoke today.")
        XCTAssertEqual(DueWording.spoke(day(-1), now: T0, calendar: calendar), "Spoke yesterday.")
        XCTAssertEqual(DueWording.spoke(day(-5), now: T0, calendar: calendar), "Spoke 5 days ago.")
        XCTAssertEqual(DueWording.spoke(day(-21), now: T0, calendar: calendar), "Spoke 3 weeks ago.")
    }
}
