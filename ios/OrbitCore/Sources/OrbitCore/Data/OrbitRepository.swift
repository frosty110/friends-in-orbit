import Foundation

/// Why a change was refused. Every mutation either saves or throws one of
/// these (or the persistence error), never quietly does nothing (rules.md
/// Code 3), so the screen can say what happened.
public enum OrbitError: Error, Equatable {
    case contactMissing
    case listMissing
    /// The person is not on that list (any more).
    case membershipMissing
    case emptyListName
    case noPendingCall
}

/// The iPhone app's one place to read and change data. Every change is made
/// to a copy, saved, and only then becomes the current data, so a failed save
/// leaves memory and disk agreeing and the error reaches the caller.
public final class OrbitRepository {
    public private(set) var data: OrbitData
    private let persistence: OrbitPersistence
    private let clock: Clock
    private let normalizer: PhoneNormalizer

    public init(persistence: OrbitPersistence, clock: Clock = SystemClock(), normalizer: PhoneNormalizer = PhoneNormalizer()) throws {
        self.persistence = persistence
        self.clock = clock
        self.normalizer = normalizer
        self.data = try persistence.load()
    }

    // MARK: Reading

    /// Lists not archived, in their order.
    public var lists: [OrbitList] {
        data.lists.filter { !$0.isArchived }.sorted { ($0.sortOrder, $0.id) < ($1.sortOrder, $1.id) }
    }

    public func contact(_ id: Int64) -> Contact? {
        data.contacts.first { $0.id == id }
    }

    public func list(_ id: Int64) -> OrbitList? {
        data.lists.first { $0.id == id }
    }

    /// People who can be added to lists: not ignored, not archived, by name.
    public var addableContacts: [Contact] {
        data.contacts
            .filter { !$0.isIgnored && !$0.isArchived }
            .sorted { $0.displayName.localizedCaseInsensitiveCompare($1.displayName) == .orderedAscending }
    }

    public func memberCount(listId: Int64) -> Int {
        data.memberships.filter { $0.listId == listId }.count
    }

    public func memberships(listId: Int64) -> [Membership] {
        data.memberships.filter { $0.listId == listId }
    }

    /// The latest call event per contact.
    public func latestCalls() -> [Int64: CallEvent] {
        var latest: [Int64: CallEvent] = [:]
        for e in data.callEvents where (latest[e.contactId]?.occurredAt ?? .distantPast) <= e.occurredAt {
            latest[e.contactId] = e
        }
        return latest
    }

    /// The list's people in the order the card brings them up.
    /// The list in surfacing order. Pass the `now` the caller will check
    /// isDue against: a cold-start person is due at exactly the clock read
    /// here, so a later clock read elsewhere would always call them not due.
    public func sequence(listId: Int64, at now: Date? = nil) -> [SequencedContact] {
        guard let list = list(listId) else { return [] }
        let contactsById = Dictionary(uniqueKeysWithValues: data.contacts.map { ($0.id, $0) })
        return SurfaceOrder.sequence(
            list: list,
            memberships: memberships(listId: listId),
            contactsById: contactsById,
            latestCallByContact: latestCalls(),
            now: now ?? clock.now()
        )
    }

    /// What the widget shows now (WIDGET-01, WIDGET-02): every active list's
    /// head, ranked across lists, all sequenced at one instant.
    public func widgetSnapshot(at now: Date? = nil) -> WidgetSnapshot {
        let now = now ?? clock.now()
        let heads = lists.compactMap { list in sequence(listId: list.id, at: now).first.map { (list: list, head: $0) } }
        return WidgetSnapshot(people: WidgetSurface.people(heads: heads, at: now, max: WidgetSnapshot.keptPeople))
    }

    /// One list's first people, in its queue order (WIDGET-13).
    public func widgetSnapshot(listId: Int64, at now: Date) -> WidgetSnapshot {
        WidgetSnapshot(people: sequence(listId: listId, at: now).prefix(WidgetSnapshot.keptPeople).map {
            WidgetPerson($0, listId: listId, at: now)
        })
    }

    private func widgetEntry(at now: Date) -> WidgetTimeline.Entry {
        WidgetTimeline.Entry(
            date: now,
            snapshot: widgetSnapshot(at: now),
            byList: Dictionary(uniqueKeysWithValues: lists.map { ($0.id, widgetSnapshot(listId: $0.id, at: now)) })
        )
    }

    /// Applies the Laters tapped on the widget (WIDGET-17), each as of when
    /// it was tapped, in one save: on the list a one-list widget follows, or
    /// on every list the person is on. A person or list gone since is
    /// skipped, and so is a tap applied before (the queue survived a failed
    /// clear) or covered by an earlier one in the queue (a double tap that
    /// raced past the widget's own check). Returns how many memberships
    /// moved.
    @discardableResult
    public func applyWidgetLaters(_ requests: [WidgetLaterQueue.Request]) throws -> Int {
        guard !requests.isEmpty else { return 0 }
        let applied = Set(data.appliedWidgetLaters ?? [])
        var seen: [WidgetLaterQueue.Request] = []
        var kept: [WidgetLaterQueue.Request] = []
        for request in requests.sorted(by: { $0.tappedAt < $1.tappedAt }) {
            defer { seen.append(request) }
            if applied.contains(request.id) || seen.contains(where: { $0.covers(request) }) { continue }
            kept.append(request)
        }
        var moved = 0
        try mutate { d in
            d.appliedWidgetLaters = requests.map(\.id)
            for request in kept {
                let active = Set(d.lists.filter { !$0.isArchived }.map(\.id))
                for i in d.memberships.indices where d.memberships[i].contactId == request.contactId {
                    let listId = d.memberships[i].listId
                    guard request.listId.map({ $0 == listId }) ?? active.contains(listId) else { continue }
                    let amount = Schedule.moveAmount(memberCount: d.memberships.filter { $0.listId == listId }.count)
                    d.memberships[i].nextDueAt = Schedule.nextDueAfterLater(d.memberships[i], now: request.tappedAt, amount: amount)
                    d.memberships[i].skipCount += 1
                    moved += 1
                }
            }
        }
        return moved
    }

    /// The widget's snapshots from `now` to the horizon. It ranks at now, at
    /// the top of every hour, and just past each instant the order can
    /// turn on (a stored due time passing, a pause ending), and keeps only
    /// the entries that change what the widget shows. Hours are on the
    /// hour, so two writes within an hour produce the same timeline.
    public func widgetTimeline(from now: Date? = nil, horizon: TimeInterval = WidgetTimeline.horizon) -> WidgetTimeline {
        let now = now ?? clock.now()
        let end = now.addingTimeInterval(horizon)
        var instants = Set<Date>()
        var hour = Date(timeIntervalSinceReferenceDate: (now.timeIntervalSinceReferenceDate / 3600).rounded(.down) * 3600 + 3600)
        while hour <= end {
            instants.insert(hour)
            hour.addTimeInterval(3600)
        }
        // A stored due time ties with a never-called person's "now" at that
        // instant, and the tie goes to the never-called one, so rank a
        // second after. A pause is over at its end.
        for m in data.memberships { if let due = m.nextDueAt { instants.insert(due.addingTimeInterval(1)) } }
        for c in data.contacts { if let paused = c.pausedUntil { instants.insert(paused) } }
        var entries = [widgetEntry(at: now)]
        for instant in instants.filter({ $0 > now && $0 <= end }).sorted() {
            let entry = widgetEntry(at: instant)
            if let last = entries.last, entry.snapshot == last.snapshot, entry.byList == last.byList { continue }
            entries.append(entry)
        }
        return WidgetTimeline(entries: entries, lists: lists.map { .init(id: $0.id, name: $0.name) })
    }

    /// When you last spoke: the latest connection, never an attempt. Android's
    /// `lastSpokeAt` (HOME-3); attempts still count for scheduling.
    public func lastSpokeAt(contactId: Int64) -> Date? {
        data.callEvents
            .filter { $0.contactId == contactId && $0.source != .attempt }
            .map(\.occurredAt)
            .max()
    }

    public func calls(contactId: Int64) -> [CallEvent] {
        data.callEvents.filter { $0.contactId == contactId }.sorted { $0.occurredAt > $1.occurredAt }
    }

    /// Every call, newest first (the call log).
    public var allCalls: [CallEvent] {
        data.callEvents.sorted { ($0.occurredAt, $0.id) > ($1.occurredAt, $1.id) }
    }

    /// The lists a person is on, leaving archived lists out (LIST-24).
    public func lists(containing contactId: Int64) -> [OrbitList] {
        let ids = Set(data.memberships.filter { $0.contactId == contactId }.map(\.listId))
        return lists.filter { ids.contains($0.id) }
    }

    /// Lists that were archived, newest first, for Restore (LIST-02).
    public var archivedLists: [OrbitList] {
        data.lists.filter(\.isArchived).sorted { $0.id > $1.id }
    }

    // MARK: Lists

    @discardableResult
    /// Makes a list and puts `contactIds` on it in one save, so a failed
    /// save leaves neither an empty list nor half its people behind.
    public func createList(name: String, template: RuleKind = .keepInTouch, contactIds: [Int64] = []) throws -> OrbitList {
        let trimmed = name.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty else { throw OrbitError.emptyListName }
        let now = clock.now()
        var created: OrbitList?
        try mutate { d in
            let order = (d.lists.map(\.sortOrder).max() ?? -1) + 1
            let list = OrbitList(id: d.takeId(), name: trimmed, sortOrder: order, template: template)
            d.lists.append(list)
            try Self.addMembers(contactIds, to: list.id, in: &d, at: now)
            created = list
        }
        return created!
    }

    /// "How often" (LIST-30): the list runs Keep in touch every `hours`.
    public func setHowOften(listId: Int64, hours: Int) throws {
        try mutate { d in
            guard let i = d.lists.firstIndex(where: { $0.id == listId }) else { throw OrbitError.listMissing }
            let current = try? Schedule.params(for: Contact.placeholder, on: d.lists[i])
            let params = RuleParams.keepInTouchEvery(hours, from: current)
            d.lists[i].template = .keepInTouch
            d.lists[i].paramsOverrideJSON = try RuleParams.keepInTouch(params).encodedJSON()
        }
    }

    /// How often the list brings someone up, in hours (LIST-30), or nil when
    /// its params can't be read.
    public func everyHours(listId: Int64) -> Int? {
        guard let list = list(listId) else { return nil }
        return (try? Schedule.params(for: Contact.placeholder, on: list))?.baseIntervalHours
    }

    /// LIST-26: a blank name keeps the old one; an unchanged one writes nothing.
    public func renameList(_ listId: Int64, to name: String) throws {
        let trimmed = name.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty else { throw OrbitError.emptyListName }
        guard let current = list(listId) else { throw OrbitError.listMissing }
        guard current.name != trimmed else { return }
        try mutate { d in
            guard let i = d.lists.firstIndex(where: { $0.id == listId }) else { throw OrbitError.listMissing }
            d.lists[i].name = trimmed
        }
    }

    /// LIST-02 and LIST-24: archive or restore. Memberships are kept, so a
    /// restored list comes back whole.
    public func setArchived(_ listId: Int64, _ archived: Bool) throws {
        try mutate { d in
            guard let i = d.lists.firstIndex(where: { $0.id == listId }) else { throw OrbitError.listMissing }
            d.lists[i].isArchived = archived
        }
    }

    /// "When to nudge" (NOTIF-10, LIST-25). A schedule with no days or no
    /// times is stored as is: the list then sends nothing, which the editor
    /// says.
    public func setNudgeSchedule(_ listId: Int64, _ schedule: NudgeSchedule) throws {
        try mutate { d in
            guard let i = d.lists.firstIndex(where: { $0.id == listId }) else { throw OrbitError.listMissing }
            d.lists[i].nudgeScheduleJSON = schedule.encodedJSON()
        }
    }

    /// "Send nudges" on or off.
    public func setSendsNudges(_ listId: Int64, _ on: Bool) throws {
        try mutate { d in
            guard let i = d.lists.firstIndex(where: { $0.id == listId }) else { throw OrbitError.listMissing }
            d.lists[i].nudgesPaused = on ? nil : true
        }
    }

    /// The nudges that should be waiting with the system now.
    public var nudgeRequests: [NudgeRequest] {
        NudgePlan.requests(lists: data.lists, memberCount: memberCount(listId:))
    }

    /// Adds people to a list. Someone already on it stays where they are.
    public func add(contactIds: [Int64], toList listId: Int64) throws {
        let now = clock.now()
        try mutate { d in try Self.addMembers(contactIds, to: listId, in: &d, at: now) }
    }

    private static func addMembers(_ contactIds: [Int64], to listId: Int64, in d: inout OrbitData, at now: Date) throws {
        guard d.lists.contains(where: { $0.id == listId }) else { throw OrbitError.listMissing }
        for id in contactIds {
            guard d.contacts.contains(where: { $0.id == id }) else { throw OrbitError.contactMissing }
            if d.memberships.contains(where: { $0.contactId == id && $0.listId == listId }) { continue }
            d.memberships.append(Membership(contactId: id, listId: listId, addedAt: now))
        }
    }

    public func remove(contactId: Int64, fromList listId: Int64) throws {
        try mutate { d in
            let before = d.memberships.count
            d.memberships.removeAll { $0.contactId == contactId && $0.listId == listId }
            if d.memberships.count == before { throw OrbitError.membershipMissing }
        }
    }

    // MARK: Contacts

    @discardableResult
    public func importContacts(_ imported: [ImportedContact]) throws -> ContactIngest.Result {
        var result = ContactIngest.Result()
        let now = clock.now()
        try mutate { d in
            result = ContactIngest.merge(imported, into: &d, normalizer: normalizer, now: now)
        }
        return result
    }

    // MARK: The card's moves (CARD-02)

    /// Later: further out on this list, and one more skip. Returns the
    /// move, for Undo (CARD-02).
    @discardableResult
    public func later(contactId: Int64, listId: Int64) throws -> Move {
        let now = clock.now()
        return try move(contactId: contactId, listId: listId) { m, amount in
            m.nextDueAt = Schedule.nextDueAfterLater(m, now: now, amount: amount)
            m.skipCount += 1
        }
    }

    /// Sooner: earlier on this list, never before now. Skips are untouched.
    @discardableResult
    public func sooner(contactId: Int64, listId: Int64) throws -> Move {
        let now = clock.now()
        return try move(contactId: contactId, listId: listId) { m, amount in
            m.nextDueAt = Schedule.nextDueAfterSooner(m, now: now, amount: amount)
        }
    }

    /// A Later or Sooner, kept so it can be undone: the membership before
    /// and after.
    public struct Move: Equatable, Sendable {
        public let before: Membership
        public let after: Membership
    }

    private func move(contactId: Int64, listId: Int64, _ change: (inout Membership, TimeInterval) -> Void) throws -> Move {
        var result: Move?
        try mutate { d in
            guard let i = d.memberships.firstIndex(where: { $0.contactId == contactId && $0.listId == listId }) else {
                throw OrbitError.membershipMissing
            }
            let amount = Schedule.moveAmount(memberCount: d.memberships.filter { $0.listId == listId }.count)
            let before = d.memberships[i]
            change(&d.memberships[i], amount)
            result = Move(before: before, after: d.memberships[i])
        }
        guard let result else { throw OrbitError.membershipMissing }
        return result
    }

    /// Undo of a Later or Sooner (CARD-02). It never overwrites something
    /// newer: if the membership is no longer what the move left (a call, a
    /// later move, a removal), nothing is written and it returns false, so
    /// the caller can say "Can't undo that now."
    public func undo(_ move: Move) throws -> Bool {
        guard let current = data.memberships.first(where: { $0.contactId == move.after.contactId && $0.listId == move.after.listId }),
              current == move.after else { return false }
        try mutate { d in
            guard let i = d.memberships.firstIndex(where: { $0.contactId == move.after.contactId && $0.listId == move.after.listId }) else {
                throw OrbitError.membershipMissing
            }
            d.memberships[i] = move.before
        }
        return true
    }

    // MARK: Calls (CALL-08 to CALL-12)

    /// The user tapped Call: remember who, before handing off to the Phone app.
    public func startCall(contactId: Int64) throws {
        let now = clock.now()
        try mutate { d in
            guard d.contacts.contains(where: { $0.id == contactId }) else { throw OrbitError.contactMissing }
            d.pendingCall = PendingCall(contactId: contactId, startedAt: now)
        }
    }

    /// What to do about the pending call now that Orbit is back in front.
    /// Nil when there is none.
    public func returnAction(observation: CallObservation?, policy: CallLoggingPolicy) -> ReturnAction? {
        guard let pending = data.pendingCall else { return nil }
        return policy.onReturn(pending: pending, observation: observation, now: clock.now())
    }

    /// The user answered "Did you reach them?".
    @discardableResult
    public func resolvePendingCall(answer: CallAnswer, observation: CallObservation?, policy: CallLoggingPolicy) throws -> CallEvent {
        guard let pending = data.pendingCall else { throw OrbitError.noPendingCall }
        return try log(policy.resolve(pending: pending, answer: answer, observation: observation), clearingPending: true)
    }

    /// Drops the pending call without logging anything.
    public func discardPendingCall() throws {
        try mutate { d in d.pendingCall = nil }
    }

    /// A call made outside Orbit, logged by hand (CALL-12).
    @discardableResult
    public func logManualCall(contactId: Int64, at: Date? = nil) throws -> CallEvent {
        let draft = CallEventDraft(contactId: contactId, occurredAt: at ?? clock.now(), durationSec: 0, direction: .outgoing, source: .manual)
        return try log(draft, clearingPending: false)
    }

    /// Stores a call and reschedules the person on every list they are on
    /// (DOM-06), with skips reset, in one save. An attempt reschedules too:
    /// the engines give it the short flat cooldown. A call older than the
    /// person's latest one (a manual entry for last week) is stored as history
    /// and reschedules nothing: the schedule follows the latest call.
    @discardableResult
    public func log(_ draft: CallEventDraft, clearingPending: Bool) throws -> CallEvent {
        var stored: CallEvent?
        try mutate { d in
            guard let contact = d.contacts.first(where: { $0.id == draft.contactId }) else { throw OrbitError.contactMissing }
            let event = CallEvent(
                id: d.takeId(),
                contactId: draft.contactId,
                occurredAt: draft.occurredAt,
                direction: draft.direction,
                durationSec: draft.durationSec,
                source: draft.source
            )
            let latestBefore = d.callEvents.filter { $0.contactId == contact.id }.map(\.occurredAt).max()
            d.callEvents.append(event)
            let isLatest = latestBefore.map { event.occurredAt >= $0 } ?? true
            for i in d.memberships.indices where isLatest && d.memberships[i].contactId == contact.id {
                guard let list = d.lists.first(where: { $0.id == d.memberships[i].listId }) else { continue }
                d.memberships[i].nextDueAt = try Schedule.nextDueAfterCall(event, contact: contact, list: list, clock: clock)
                d.memberships[i].skipCount = 0
            }
            if clearingPending { d.pendingCall = nil }
            stored = event
        }
        return stored!
    }

    // MARK: Saving

    private func mutate(_ change: (inout OrbitData) throws -> Void) throws {
        var copy = data
        try change(&copy)
        try persistence.save(copy)
        data = copy
    }
}

extension Contact {
    /// A contact with no override, for resolving a list's own params.
    static let placeholder = Contact(id: 0, phoneNumber: "", normalizedPhone: "", displayName: "", firstSeenAt: .distantPast)
}
