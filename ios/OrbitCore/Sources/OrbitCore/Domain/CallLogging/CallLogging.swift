import Foundation

// How the iPhone app learns that a call happened (CALL-08 to CALL-12 in
// features/call-detection/README.md).
//
// iOS gives apps no call history. CallKit's CXCallObserver reports that a call
// started, connected or ended, but never who it was with. So Orbit logs the
// calls it starts itself: tapping Call records a `PendingCall` for the person
// on screen, and when the user comes back, the `CallLoggingPolicy` decides what
// happens. The policy is a protocol so the approach can be swapped without
// touching the screens: `ConfirmOnReturnPolicy` is today's choice.

/// A call the user started from Orbit and Orbit has not logged yet.
public struct PendingCall: Codable, Equatable, Sendable {
    public let contactId: Int64
    public let startedAt: Date

    public init(contactId: Int64, startedAt: Date) {
        self.contactId = contactId
        self.startedAt = startedAt
    }
}

/// What CXCallObserver saw of the call, when it saw anything. iOS suspends
/// Orbit soon after the Phone app takes over, so this is often missing; it is a
/// hint, never the whole story.
public enum CallObservation: Equatable, Sendable {
    /// The call is still going.
    case inProgress
    /// The call ended. `connectedSeconds` is 0 when it never connected.
    case ended(connected: Bool, connectedSeconds: Int)
}

/// The user's answer to "Did you reach them?".
public enum CallAnswer: Equatable, Sendable {
    case reached
    case didNotConnect
}

/// A call event ready to be stored. Same fields as Android's call event rows.
public struct CallEventDraft: Equatable, Sendable {
    public let contactId: Int64
    public let occurredAt: Date
    public let durationSec: Int
    public let direction: CallDirection
    public let source: CallSource

    public init(contactId: Int64, occurredAt: Date, durationSec: Int, direction: CallDirection, source: CallSource) {
        self.contactId = contactId
        self.occurredAt = occurredAt
        self.durationSec = durationSec
        self.direction = direction
        self.source = source
    }
}

/// What to do with a pending call when Orbit comes back to the front.
public enum ReturnAction: Equatable, Sendable {
    /// Ask "Did you reach them?". `suggested` is the answer the observation
    /// points to, if it points anywhere; the user still chooses.
    case ask(PendingCall, suggested: CallAnswer?)
    /// Log this event without asking.
    case log(CallEventDraft)
    /// The call is still going: keep the pending call and decide on the next return.
    case wait
    /// Drop the pending call without logging anything.
    case discard
}

/// Decides what a call started from Orbit turns into.
public protocol CallLoggingPolicy {
    func onReturn(pending: PendingCall, observation: CallObservation?, now: Date) -> ReturnAction
    func resolve(pending: PendingCall, answer: CallAnswer, observation: CallObservation?) -> CallEventDraft
}

/// Today's policy (CALL-10): ask on return, with a suggestion when the
/// observer saw something.
public struct ConfirmOnReturnPolicy: CallLoggingPolicy {
    /// A pending call older than this is dropped instead of asked about: a
    /// question about yesterday's call is more likely wrong than helpful.
    public let maxAge: TimeInterval
    /// Back this quickly with nothing observed, the user most likely backed out
    /// of the call before it started.
    public let backedOutWithin: TimeInterval

    public init(maxAge: TimeInterval = 12 * 60 * 60, backedOutWithin: TimeInterval = 5) {
        self.maxAge = maxAge
        self.backedOutWithin = backedOutWithin
    }

    public func onReturn(pending: PendingCall, observation: CallObservation?, now: Date) -> ReturnAction {
        let elapsed = now.timeIntervalSince(pending.startedAt)
        if elapsed > maxAge { return .discard }
        switch observation {
        case .inProgress:
            return .wait
        case .ended(let connected, _):
            return .ask(pending, suggested: connected ? .reached : .didNotConnect)
        case nil:
            if elapsed < backedOutWithin { return .discard }
            return .ask(pending, suggested: nil)
        }
    }

    /// Reached becomes a connected outgoing call, `CallSource.callLog`, with
    /// the observed length when there is one. With no length it is stored as 0
    /// seconds, which the engines treat as an ordinary call at the base cadence
    /// (no short-call or incoming reduction). Didn't connect becomes an attempt.
    public func resolve(pending: PendingCall, answer: CallAnswer, observation: CallObservation?) -> CallEventDraft {
        switch answer {
        case .reached:
            var seconds = 0
            if case .ended(connected: true, connectedSeconds: let connectedSeconds) = observation { seconds = max(connectedSeconds, 0) }
            return CallEventDraft(
                contactId: pending.contactId,
                occurredAt: pending.startedAt,
                durationSec: seconds,
                direction: .outgoing,
                source: .callLog
            )
        case .didNotConnect:
            return CallEventDraft(
                contactId: pending.contactId,
                occurredAt: pending.startedAt,
                durationSec: 0,
                direction: .outgoing,
                source: .attempt
            )
        }
    }
}
