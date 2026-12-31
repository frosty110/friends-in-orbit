import Foundation

/// Decides when a contact should next come up, mirroring Android's
/// `domain/rule/RuleEngine.kt` (DOM-02). Engines read time only through the
/// injected `Clock`.
public protocol RuleEngine {
    /// When the contact should next surface, or nil when they never should in
    /// this context (an ignored contact).
    func nextDue(contact: ContactSnapshot, context: RuleContext, clock: Clock) -> Date?
}

/// The general "stay in touch" engine.
public struct KeepInTouchEngine: RuleEngine {
    public let params: RuleParams.KeepInTouch
    public init(params: RuleParams.KeepInTouch) { self.params = params }
    public func nextDue(contact: ContactSnapshot, context: RuleContext, clock: Clock) -> Date? {
        cooldownNextDue(params, contact: contact, context: context, clock: clock)
    }
}

/// Longer cooldowns, for people reached late at night. Active hours are the
/// caller's job, as on Android; this engine owns only the cooldown math.
public struct LateNightEngine: RuleEngine {
    public let params: RuleParams.LateNight
    public init(params: RuleParams.LateNight) { self.params = params }
    public func nextDue(contact: ContactSnapshot, context: RuleContext, clock: Clock) -> Date? {
        cooldownNextDue(params, contact: contact, context: context, clock: clock)
    }
}

/// Shorter cooldowns, for people you want to hear from often.
public struct EnergizeEngine: RuleEngine {
    public let params: RuleParams.Energize
    public init(params: RuleParams.Energize) { self.params = params }
    public func nextDue(contact: ContactSnapshot, context: RuleContext, clock: Clock) -> Date? {
        cooldownNextDue(params, contact: contact, context: context, clock: clock)
    }
}

/// The engine for decoded params. Exhaustive over `RuleParams`, so a fourth
/// template is a compile error here until it has an engine.
public func engine(for params: RuleParams) -> RuleEngine {
    switch params {
    case .keepInTouch(let p): return KeepInTouchEngine(params: p)
    case .lateNight(let p): return LateNightEngine(params: p)
    case .energize(let p): return EnergizeEngine(params: p)
    }
}

/// The one cooldown algorithm all three engines run.
///
/// Android keeps three copies of this body in lockstep, on purpose, so each
/// engine's truth table can be read alone. Here the three engines share one
/// body instead, so they cannot drift apart, and each engine keeps its own test
/// file with its own truth table. The steps and their order match
/// `KeepInTouchEngine.kt` exactly:
///
/// 1. Ignored: never due.
/// 2. Paused into the future: due when the pause ends.
/// 3. No call history: due now (cold start).
/// 3b. Latest event is an attempt: last call + `AttemptCooldown.duration`.
/// 3c. Latest event is a missed incoming call from the call log (zero
///     seconds): due since they rang, so a call-back rises the longer it waits.
/// 4. Otherwise: last call + the base cooldown plus skip penalties, capped
///    (the cap never undercuts the base), less the short-call (DOM-09) and
///    incoming-call (DOM-10) reductions, which apply only to real calls: not
///    manual, more than zero seconds.
func cooldownNextDue<P: CooldownParams>(
    _ params: P,
    contact: ContactSnapshot,
    context ctx: RuleContext,
    clock: Clock
) -> Date? {
    if contact.isIgnored { return nil }

    let now = clock.now()

    if let pausedUntil = contact.pausedUntil, pausedUntil > now {
        return pausedUntil
    }

    guard let lastCall = ctx.lastCallAt else { return now }

    if ctx.lastCallSource == .attempt {
        return lastCall.addingTimeInterval(AttemptCooldown.duration)
    }

    if ctx.lastCallSource == .callLog,
       ctx.lastCallDirection == .incoming,
       ctx.lastCallDurationSec == 0 {
        return lastCall
    }

    // Int64 arithmetic in minutes, as Android does in Long.
    let baseCooldownHours = Int64(params.cooldownMinHours)
    let skipExtension = Int64(params.skipPenaltyHours) * Int64(ctx.skipCount)
    let escalationCapMinutes = max(Int64(params.cooldownMaxHours), baseCooldownHours) * 60
    let rawCooldownMinutes = (baseCooldownHours + skipExtension) * 60
    let cappedCooldownMinutes = min(rawCooldownMinutes, escalationCapMinutes)

    let isRealCall = ctx.lastCallSource != .manual && ctx.lastCallDurationSec > 0

    let shortCallReductionMinutes: Int64 =
        (isRealCall && ctx.lastCallDurationSec < params.shortCallThresholdSeconds)
        ? cappedCooldownMinutes * Int64(params.shortCallResetPct) / 100
        : 0

    let incomingReductionMinutes: Int64 =
        (isRealCall && ctx.lastCallDirection == .incoming)
        ? cappedCooldownMinutes * Int64(params.incomingCallResetPct) / 100
        : 0

    let adjustedCooldownMinutes =
        max(cappedCooldownMinutes - shortCallReductionMinutes - incomingReductionMinutes, 0)

    return lastCall.addingTimeInterval(TimeInterval(adjustedCooldownMinutes * 60))
}
