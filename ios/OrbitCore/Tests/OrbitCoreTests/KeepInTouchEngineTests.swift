import XCTest
@testable import OrbitCore

/// Ports Android's `KeepInTouchEngineTest`, case for case.
final class KeepInTouchEngineTests: XCTestCase {
    let params = RuleParams.KeepInTouch.defaults
    var engine: KeepInTouchEngine { KeepInTouchEngine(params: params) }

    func ctx(
        lastCall: Date? = nil,
        duration: Int = 0,
        direction: CallDirection? = nil,
        source: CallSource? = nil,
        skips: Int = 0,
        params p: RuleParams.KeepInTouch? = nil
    ) -> RuleContext {
        RuleContext(
            lastCallAt: lastCall,
            lastCallDurationSec: duration,
            lastCallDirection: direction,
            lastCallSource: source,
            skipCount: skips,
            params: .keepInTouch(p ?? params)
        )
    }

    let contact = ContactSnapshot(id: 1)

    func testColdStartIsDueNow() {
        XCTAssertEqual(engine.nextDue(contact: contact, context: ctx(), clock: TestClock(T0)), T0)
    }

    func testHalfCooldownIsNotDueYet() {
        let clock = TestClock(T0)
        clock.advance(hours: Double(params.cooldownMinHours) / 2)
        let due = engine.nextDue(
            contact: contact,
            context: ctx(lastCall: T0, duration: 300, direction: .outgoing, source: .callLog),
            clock: clock
        )
        XCTAssertGreaterThan(due!, clock.now())
    }

    func testOverMaxCooldownIsDue() {
        let clock = TestClock(T0)
        clock.advance(hours: Double(params.cooldownMaxHours + 1))
        let due = engine.nextDue(
            contact: contact,
            context: ctx(lastCall: T0, duration: 300, direction: .outgoing, source: .callLog),
            clock: clock
        )
        XCTAssertLessThanOrEqual(due!, clock.now())
    }

    func testIgnoredIsNeverDue() {
        let due = engine.nextDue(contact: ContactSnapshot(id: 1, isIgnored: true), context: ctx(lastCall: T0), clock: TestClock(T0))
        XCTAssertNil(due)
    }

    func testPausedReturnsPausedUntil() {
        let paused = T0.addingTimeInterval(hours(7 * 24))
        let due = engine.nextDue(contact: ContactSnapshot(id: 1, pausedUntil: paused), context: ctx(lastCall: T0), clock: TestClock(T0))
        XCTAssertEqual(due, paused)
    }

    func testShortCallReducesByShortCallResetPct() {
        let due = engine.nextDue(
            contact: contact,
            context: ctx(lastCall: T0, duration: 30, direction: .outgoing, source: .callLog),
            clock: TestClock(T0)
        )
        let base = Int64(params.cooldownMinHours) * 60
        let reduction = base * Int64(params.shortCallResetPct) / 100
        XCTAssertEqual(due, T0.addingTimeInterval(minutes(base - reduction)))
    }

    func testIncomingReducesByIncomingCallResetPct() {
        let due = engine.nextDue(
            contact: contact,
            context: ctx(lastCall: T0, duration: 300, direction: .incoming, source: .callLog),
            clock: TestClock(T0)
        )
        let base = Int64(params.cooldownMinHours) * 60
        let reduction = base * Int64(params.incomingCallResetPct) / 100
        XCTAssertEqual(due, T0.addingTimeInterval(minutes(base - reduction)))
    }

    func testManualSourceGetsNoAdjustments() {
        let due = engine.nextDue(
            contact: contact,
            context: ctx(lastCall: T0, duration: 30, direction: .incoming, source: .manual),
            clock: TestClock(T0)
        )
        XCTAssertEqual(due, T0.addingTimeInterval(hours(Int64(params.cooldownMinHours))))
    }

    func testAttemptIsAFlatShortCooldown() {
        let due = engine.nextDue(
            contact: contact,
            context: ctx(lastCall: T0, duration: 0, direction: .outgoing, source: .attempt, skips: 5),
            clock: TestClock(T0)
        )
        XCTAssertEqual(due, T0.addingTimeInterval(AttemptCooldown.duration))
    }

    func testMissedIncomingIsDueSinceTheyRang() {
        let due = engine.nextDue(
            contact: contact,
            context: ctx(lastCall: T0, duration: 0, direction: .incoming, source: .callLog, skips: 5),
            clock: TestClock(T0)
        )
        XCTAssertEqual(due, T0)
    }

    func testPauseBeatsAnAttempt() {
        let paused = T0.addingTimeInterval(hours(7 * 24))
        let due = engine.nextDue(
            contact: ContactSnapshot(id: 1, pausedUntil: paused),
            context: ctx(lastCall: T0, source: .attempt),
            clock: TestClock(T0)
        )
        XCTAssertEqual(due, paused)
    }

    func testIntervalBeyondTheDefaultCapSurfacesAtTheChosenInterval() {
        let tuned = params.withIntervalHours(30 * 24)
        let due = KeepInTouchEngine(params: tuned).nextDue(
            contact: contact,
            context: ctx(lastCall: T0, duration: 300, direction: .outgoing, source: .callLog, params: tuned),
            clock: TestClock(T0)
        )
        XCTAssertEqual(due, T0.addingTimeInterval(hours(30 * 24)))
    }

    func testCapNeverForcesSurfacingMoreOftenThanTheChosenInterval() {
        for days in [1, 14, 30, 60] {
            let tuned = params.withIntervalHours(days * 24)
            let due = KeepInTouchEngine(params: tuned).nextDue(
                contact: contact,
                context: ctx(lastCall: T0, duration: 300, direction: .outgoing, source: .callLog, params: tuned),
                clock: TestClock(T0)
            )
            XCTAssertEqual(due, T0.addingTimeInterval(hours(Int64(days) * 24)), "every \(days) days")
        }
    }

    func testSkipEscalationStaysBoundedToTheHeadroom() {
        let tuned = params.withIntervalHours(30 * 24)
        let due = KeepInTouchEngine(params: tuned).nextDue(
            contact: contact,
            context: ctx(lastCall: T0, duration: 300, direction: .outgoing, source: .callLog, skips: 1_000, params: tuned),
            clock: TestClock(T0)
        )
        let cap = Int64(30 * 24 + RuleParams.KeepInTouch.skipHeadroomHours)
        XCTAssertEqual(due, T0.addingTimeInterval(hours(cap)))
    }

    func testStaleOverrideWithCapBelowBaseStillHonorsTheBase() {
        var stale = params
        stale.cooldownMinHours = 720
        stale.cooldownMaxHours = 336
        let due = KeepInTouchEngine(params: stale).nextDue(
            contact: contact,
            context: ctx(lastCall: T0, duration: 300, direction: .outgoing, source: .callLog, params: stale),
            clock: TestClock(T0)
        )
        XCTAssertEqual(due, T0.addingTimeInterval(hours(720)))
    }

    func testWithIntervalHoursMovesBothBounds() {
        for h in [24, 336, 720, 1440] {
            let tuned = params.withIntervalHours(h)
            XCTAssertEqual(tuned.cooldownMinHours, h)
            XCTAssertEqual(tuned.cooldownMaxHours, h + RuleParams.KeepInTouch.skipHeadroomHours)
        }
        XCTAssertEqual(params.withIntervalHours(0).cooldownMinHours, 1)
        var base = params
        base.skipPenaltyHours = 12
        base.incomingCallResetPct = 10
        let tuned = base.withIntervalHours(240)
        XCTAssertEqual(tuned.skipPenaltyHours, 12)
        XCTAssertEqual(tuned.incomingCallResetPct, 10)
    }

    func testCallQualityReductionsStillPullEarlier() {
        let tuned = params.withIntervalHours(30 * 24)
        let due = KeepInTouchEngine(params: tuned).nextDue(
            contact: contact,
            context: ctx(lastCall: T0, duration: 300, direction: .incoming, source: .callLog, params: tuned),
            clock: TestClock(T0)
        )
        let base = Int64(30 * 24 * 60)
        XCTAssertEqual(due, T0.addingTimeInterval(minutes(base - base * Int64(tuned.incomingCallResetPct) / 100)))
    }

    func testSkipsExtendBySkipPenaltyHours() {
        let due = engine.nextDue(
            contact: contact,
            context: ctx(lastCall: T0, duration: 300, direction: .outgoing, source: .callLog, skips: 2),
            clock: TestClock(T0)
        )
        let expected = Int64(params.cooldownMinHours) + 2 * Int64(params.skipPenaltyHours)
        XCTAssertEqual(due, T0.addingTimeInterval(hours(expected)))
    }
}
