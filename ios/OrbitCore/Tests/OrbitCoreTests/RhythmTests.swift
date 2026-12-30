import XCTest
@testable import OrbitCore

/// HOME-15: the week row's days and segments, matching Android's
/// `HomeFeedRhythmTest` and `RhythmSegmentsTest`.
final class RhythmTests: XCTestCase {
    let calendar: Calendar = {
        var c = Calendar(identifier: .gregorian)
        c.timeZone = TimeZone(identifier: "UTC")!
        return c
    }()

    private var nextId: Int64 = 0
    private func call(_ at: Date, _ seconds: Int, _ direction: CallDirection = .OUTGOING) -> CallEvent {
        nextId += 1
        return CallEvent(id: nextId, contactId: 1, occurredAt: at, direction: direction, durationSec: seconds, source: .CALL_LOG)
    }

    func testSevenDaysEndingToday() {
        let week = Rhythm.week(calls: [], today: T0, calendar: calendar)
        XCTAssertEqual(week.count, 7)
        XCTAssertEqual(week.last?.start, calendar.startOfDay(for: T0))
        XCTAssertEqual(week.first?.start, calendar.date(byAdding: .day, value: -6, to: calendar.startOfDay(for: T0)))
    }

    func testCallsLandOnTheirDayInOrderAndShortOnesAreLeftOut() {
        let later = call(T0.addingTimeInterval(hours(2)), 600)
        let earlier = call(T0.addingTimeInterval(-hours(2)), 300, .INCOMING)
        let short = call(T0, 179)
        let tooOld = call(T0.addingTimeInterval(-hours(24 * 7)), 600)
        let yesterday = call(T0.addingTimeInterval(-hours(24)), 200)
        let week = Rhythm.week(calls: [later, short, earlier, tooOld, yesterday], today: T0, calendar: calendar)
        XCTAssertEqual(week[6].calls, [earlier, later])
        XCTAssertEqual(week[5].calls, [yesterday])
        XCTAssertEqual(week.prefix(5).flatMap(\.calls), [])
        XCTAssertEqual(week[6].totalSeconds, 900)
    }

    func testTheBusiestDayFillsItsTrack() {
        let segs = Rhythm.segments(seconds: [600, 400], busiest: 1000, width: 200, gap: 0, least: 8)
        XCTAssertEqual(segs.map(\.width), [120, 80])
        XCTAssertEqual(segs.map(\.start), [0, 120])
    }

    func testAShortCallStillGetsTheLeastWidth() {
        let segs = Rhythm.segments(seconds: [180], busiest: 36000, width: 200, gap: 3, least: 8)
        XCTAssertEqual(segs, [RhythmSegment(start: 0, width: 8)])
    }

    func testACrowdedDayIsFittedWithoutOverrunOrInversion() {
        let seconds = [3000] + Array(repeating: 180, count: 30)
        let width = 200.0
        let segs = Rhythm.segments(seconds: seconds, busiest: seconds.reduce(0, +), width: width, gap: 3, least: 8)
        XCTAssertEqual(segs.count, seconds.count)
        XCTAssertTrue(segs.allSatisfy { $0.width > 0 })
        let end = segs.last.map { $0.start + $0.width } ?? 0
        XCTAssertLessThanOrEqual(end, width + 1e-9)
        XCTAssertGreaterThanOrEqual(segs[0].width, segs[1].width)
    }

    func testSpokenDay() {
        let day = RhythmDay(start: T0, calls: [call(T0, 300), call(T0, 300, .INCOMING), call(T0, 300)])
        let gb = Locale(identifier: "en_GB")
        XCTAssertEqual(Rhythm.spokenDay(day, calendar: calendar, locale: gb), "Thursday 1 January, 3 calls. You called 2 · They called 1.")
        XCTAssertEqual(Rhythm.spokenDay(RhythmDay(start: T0, calls: []), calendar: calendar, locale: gb), "Thursday 1 January, No calls")
    }
}
