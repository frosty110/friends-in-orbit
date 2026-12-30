import XCTest
@testable import OrbitCore

/// The truth table Android's `LateNightEngineTest` and `EnergizeEngineTest`
/// each spell out, run against any engine with that engine's own params.
func assertCooldownTruthTable<P: CooldownParams>(
    engine: RuleEngine,
    params: P,
    wrap: (P) -> RuleParams,
    file: StaticString = #filePath,
    line: UInt = #line
) {
    let contact = ContactSnapshot(id: 1)
    let wrapped = wrap(params)
    func ctx(_ last: Date?, _ duration: Int = 0, _ dir: CallDirection? = nil, _ src: CallSource? = nil, skips: Int = 0) -> RuleContext {
        RuleContext(lastCallAt: last, lastCallDurationSec: duration, lastCallDirection: dir, lastCallSource: src, skipCount: skips, params: wrapped)
    }

    // Cold start.
    XCTAssertEqual(engine.nextDue(contact: contact, context: ctx(nil), clock: TestClock(T0)), T0, "cold start", file: file, line: line)

    // Half the cooldown: not due yet.
    let half = TestClock(T0)
    half.advance(hours: Double(params.cooldownMinHours) / 2)
    XCTAssertGreaterThan(engine.nextDue(contact: contact, context: ctx(T0, 300, .outgoing, .callLog), clock: half)!, half.now(), "half cooldown", file: file, line: line)

    // Past the cap: due.
    let over = TestClock(T0)
    over.advance(hours: Double(params.cooldownMaxHours + 1))
    XCTAssertLessThanOrEqual(engine.nextDue(contact: contact, context: ctx(T0, 300, .outgoing, .callLog), clock: over)!, over.now(), "over max", file: file, line: line)

    // Ignored and paused.
    XCTAssertNil(engine.nextDue(contact: ContactSnapshot(id: 1, isIgnored: true), context: ctx(T0), clock: TestClock(T0)), "ignored", file: file, line: line)
    let paused = T0.addingTimeInterval(hours(7 * 24))
    XCTAssertEqual(engine.nextDue(contact: ContactSnapshot(id: 1, pausedUntil: paused), context: ctx(T0), clock: TestClock(T0)), paused, "paused", file: file, line: line)

    let base = Int64(params.cooldownMinHours) * 60

    // Short call.
    XCTAssertEqual(
        engine.nextDue(contact: contact, context: ctx(T0, 30, .outgoing, .callLog), clock: TestClock(T0)),
        T0.addingTimeInterval(minutes(base - base * Int64(params.shortCallResetPct) / 100)),
        "short call", file: file, line: line
    )

    // Incoming call.
    XCTAssertEqual(
        engine.nextDue(contact: contact, context: ctx(T0, 300, .incoming, .callLog), clock: TestClock(T0)),
        T0.addingTimeInterval(minutes(base - base * Int64(params.incomingCallResetPct) / 100)),
        "incoming", file: file, line: line
    )

    // Manual: no adjustments.
    XCTAssertEqual(
        engine.nextDue(contact: contact, context: ctx(T0, 30, .incoming, .manual), clock: TestClock(T0)),
        T0.addingTimeInterval(hours(Int64(params.cooldownMinHours))),
        "manual", file: file, line: line
    )

    // Skips.
    XCTAssertEqual(
        engine.nextDue(contact: contact, context: ctx(T0, 300, .outgoing, .callLog, skips: 2), clock: TestClock(T0)),
        T0.addingTimeInterval(hours(Int64(params.cooldownMinHours) + 2 * Int64(params.skipPenaltyHours))),
        "skips", file: file, line: line
    )

    // Attempt and missed incoming, shared by every engine.
    XCTAssertEqual(
        engine.nextDue(contact: contact, context: ctx(T0, 0, .outgoing, .attempt, skips: 5), clock: TestClock(T0)),
        T0.addingTimeInterval(AttemptCooldown.duration),
        "attempt", file: file, line: line
    )
    XCTAssertEqual(
        engine.nextDue(contact: contact, context: ctx(T0, 0, .incoming, .callLog, skips: 5), clock: TestClock(T0)),
        T0, "missed incoming", file: file, line: line
    )
}
