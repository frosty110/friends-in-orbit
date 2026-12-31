import XCTest
@testable import OrbitCore

/// CALL-10: what a call started from Orbit turns into on iPhone.
final class CallLoggingTests: XCTestCase {
    let policy = ConfirmOnReturnPolicy()
    let pending = PendingCall(contactId: 7, startedAt: T0)

    func testEndedConnectedCallAsksWithReachedSuggested() {
        let action = policy.onReturn(pending: pending, observation: .ended(connected: true, connectedSeconds: 240), now: T0.addingTimeInterval(300))
        XCTAssertEqual(action, .ask(pending, suggested: .reached))
    }

    func testEndedUnconnectedCallAsksWithDidNotConnectSuggested() {
        let action = policy.onReturn(pending: pending, observation: .ended(connected: false, connectedSeconds: 0), now: T0.addingTimeInterval(40))
        XCTAssertEqual(action, .ask(pending, suggested: .didNotConnect))
    }

    func testNothingObservedStillAsksWithNoSuggestion() {
        XCTAssertEqual(policy.onReturn(pending: pending, observation: nil, now: T0.addingTimeInterval(600)), .ask(pending, suggested: nil))
    }

    func testCallStillGoingWaits() {
        XCTAssertEqual(policy.onReturn(pending: pending, observation: .inProgress, now: T0.addingTimeInterval(60)), .wait)
    }

    func testBackingOutRightAwayDiscards() {
        XCTAssertEqual(policy.onReturn(pending: pending, observation: nil, now: T0.addingTimeInterval(2)), .discard)
    }

    func testAnOldPendingCallIsDiscardedNotAsked() {
        let action = policy.onReturn(pending: pending, observation: .ended(connected: true, connectedSeconds: 60), now: T0.addingTimeInterval(13 * 3600))
        XCTAssertEqual(action, .discard)
    }

    func testReachedLogsAConnectedOutgoingCallWithTheObservedLength() {
        let draft = policy.resolve(pending: pending, answer: .reached, observation: .ended(connected: true, connectedSeconds: 240))
        XCTAssertEqual(draft, CallEventDraft(contactId: 7, occurredAt: T0, durationSec: 240, direction: .outgoing, source: .callLog))
    }

    func testReachedWithNoObservationLogsZeroSecondsAtTheBaseCadence() {
        let draft = policy.resolve(pending: pending, answer: .reached, observation: nil)
        XCTAssertEqual(draft.durationSec, 0)
        XCTAssertEqual(draft.source, .callLog)

        // Zero seconds, outgoing: the engine runs the base cadence, no reductions.
        let params = RuleParams.KeepInTouch.defaults
        let due = KeepInTouchEngine(params: params).nextDue(
            contact: ContactSnapshot(id: 7),
            context: RuleContext(lastCallAt: draft.occurredAt, lastCallDurationSec: draft.durationSec, lastCallDirection: draft.direction, lastCallSource: draft.source, params: .keepInTouch(params)),
            clock: TestClock(T0)
        )
        XCTAssertEqual(due, T0.addingTimeInterval(hours(Int64(params.cooldownMinHours))))
    }

    func testDidNotConnectLogsAnAttempt() {
        let draft = policy.resolve(pending: pending, answer: .didNotConnect, observation: .ended(connected: true, connectedSeconds: 30))
        XCTAssertEqual(draft, CallEventDraft(contactId: 7, occurredAt: T0, durationSec: 0, direction: .outgoing, source: .attempt))
    }
}
