import Foundation

/// The scheduling arithmetic the card's actions share: Later, Sooner and a
/// logged call. Ports of Android's `MoveAmount.kt`, `SkipContactUseCase`,
/// `SurfaceSoonerUseCase` and `MarkCalledUseCase`, as pure functions.
public enum Schedule {
    /// How far Later and Sooner move someone (CARD-02): a day on a list of up
    /// to 10 people, three days on a bigger one. Nothing on screen says the
    /// amount.
    public static func moveAmount(memberCount: Int) -> TimeInterval {
        memberCount <= 10 ? 24 * 3600 : 3 * 24 * 3600
    }

    /// Later (DOM-07): out by the move amount, counted from now when the
    /// person was already overdue, so Later always pushes them down.
    public static func nextDueAfterLater(_ membership: Membership, now: Date, amount: TimeInterval) -> Date {
        max(membership.nextDueAt ?? now, now).addingTimeInterval(amount)
    }

    /// Sooner: earlier by the move amount, but never before now.
    public static func nextDueAfterSooner(_ membership: Membership, now: Date, amount: TimeInterval) -> Date {
        max(now, (membership.nextDueAt ?? now).addingTimeInterval(-amount))
    }

    /// When the person next comes up on `list` after `event` (DOM-06), with
    /// skips reset. Nil when the engine says never (an ignored contact).
    public static func nextDueAfterCall(_ event: CallEvent, contact: Contact, list: OrbitList, clock: Clock) throws -> Date? {
        let params = try params(for: contact, on: list)
        return engine(for: params).nextDue(
            contact: contact.snapshot,
            context: context(lastCall: event, skipCount: 0, params: params),
            clock: clock
        )
    }

    /// Contact override beats the list's override beats the template (DOM-04).
    public static func params(for contact: Contact, on list: OrbitList) throws -> RuleParams {
        try resolveParams(
            contactOverrideJSON: contact.ruleOverrideJSON,
            listOverrideJSON: list.paramsOverrideJSON,
            templateJSON: try list.template.defaultParams.encodedJSON()
        )
    }

    static func context(lastCall: CallEvent?, skipCount: Int, params: RuleParams) -> RuleContext {
        RuleContext(
            lastCallAt: lastCall?.occurredAt,
            lastCallDurationSec: lastCall?.durationSec ?? 0,
            lastCallDirection: lastCall?.direction,
            lastCallSource: lastCall?.source,
            skipCount: skipCount,
            params: params
        )
    }
}
