import Foundation

/// One person in a list's sequence, in the order the card brings them up
/// (BROWSE-07), mirroring Android's `SequencedContact`.
public struct SequencedContact: Equatable, Sendable {
    public let contact: Contact
    public let membership: Membership
    /// The stored `nextDueAt`, or the engine's cold-start answer when the
    /// membership has never been scheduled.
    public let nextDueAt: Date
    public let lastCalledAt: Date?

    public func isDue(at now: Date) -> Bool { nextDueAt <= now }
}

/// The one ordering of a list's people, a port of Android's `SurfaceOrder`.
/// The card's next person and the whole sequence both read it, so they cannot
/// disagree about who is first.
public enum SurfaceOrder {
    /// The list's sequence at `now`.
    ///
    /// Leaves out ignored (IGNORE-04), archived (CONTACT-06) and paused people.
    /// Surfaces by the stored `nextDueAt` (Android's SWIPE-FIX: Later, Sooner
    /// and a call all write it); asks the engine only for a membership that
    /// has none. Orders by `nextDueAt`, then last call (never called first),
    /// then contact id, so there is no randomness.
    ///
    /// `now` is read once by the caller and handed to the engines through a
    /// fixed clock, so two cold-start people cannot get different "now"s.
    public static func sequence(
        list: OrbitList,
        memberships: [Membership],
        contactsById: [Int64: Contact],
        latestCallByContact: [Int64: CallEvent],
        now: Date
    ) -> [SequencedContact] {
        let clock = FixedClock(now)
        return memberships.compactMap { membership -> SequencedContact? in
            guard let contact = contactsById[membership.contactId] else { return nil }
            if contact.isIgnored || contact.isArchived { return nil }
            if let paused = contact.pausedUntil, paused > now { return nil }

            let lastCall = latestCallByContact[contact.id]
            let nextDue: Date
            if let stored = membership.nextDueAt {
                nextDue = stored
            } else {
                guard let params = try? Schedule.params(for: contact, on: list),
                      let due = engine(for: params).nextDue(
                          contact: contact.snapshot,
                          context: Schedule.context(lastCall: lastCall, skipCount: membership.skipCount, params: params),
                          clock: clock
                      )
                else { return nil }
                nextDue = due
            }
            return SequencedContact(contact: contact, membership: membership, nextDueAt: nextDue, lastCalledAt: lastCall?.occurredAt)
        }
        .sorted(by: isOrderedBefore)
    }

    static func isOrderedBefore(_ a: SequencedContact, _ b: SequencedContact) -> Bool {
        if a.nextDueAt != b.nextDueAt { return a.nextDueAt < b.nextDueAt }
        let aLast = a.lastCalledAt ?? .distantPast
        let bLast = b.lastCalledAt ?? .distantPast
        if aLast != bLast { return aLast < bLast }
        return a.contact.id < b.contact.id
    }
}

/// A clock stopped at one instant.
public struct FixedClock: Clock {
    public let instant: Date
    public init(_ instant: Date) { self.instant = instant }
    public func now() -> Date { instant }
}
