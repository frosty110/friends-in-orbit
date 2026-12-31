import Foundation

/// One person on the widget, and where a tap on them goes.
public struct WidgetPerson: Codable, Equatable, Sendable {
    public let contactId: Int64
    /// The list whose head they are: a tap opens that list's cards
    /// (WIDGET-08).
    public let listId: Int64
    public let name: String
    /// Their place in their list's order (SurfaceOrder's keys), so the
    /// widget can rank a replacement head across lists after a Later
    /// without opening Orbit's data. A nil `dueAt` means "due now": a
    /// never-called, never-moved person's due time is the instant it is
    /// asked, so storing it would make every hourly entry differ and the
    /// timeline stop collapsing unchanged ones; the widget reads it as the
    /// time it draws. Files written before these keys also read as nil.
    public let dueAt: Date?
    public let lastCalledAt: Date?

    public init(contactId: Int64, listId: Int64, name: String, dueAt: Date? = nil, lastCalledAt: Date? = nil) {
        self.contactId = contactId
        self.listId = listId
        self.name = name
        self.dueAt = dueAt
        self.lastCalledAt = lastCalledAt
    }
}

/// What the widget draws at one instant, written by the app (inside a
/// `WidgetTimeline`) into the shared App Group container and only read by
/// the widget (WIDGET-03's narrow door: the
/// widget never opens Orbit's own data file). It holds names and ids and no
/// phone number: Call opens Orbit, which dials and logs the call (CALL-08).
public struct WidgetSnapshot: Codable, Equatable, Sendable {
    /// The lead first, then other lists' heads, one person per list.
    public var people: [WidgetPerson]

    public init(people: [WidgetPerson]) { self.people = people }

    public static let empty = WidgetSnapshot(people: [])
    public static let appGroup = "group.io.github.frosty110.orbit"
    /// In the App Group folder: Widget/snapshot.json, a folder kept out of
    /// backups.
    public static let folderName = "Widget"
    public static let fileName = "snapshot.json"
    /// Address-book photos for the people on the timeline, one file each,
    /// named by contact id (WIDGET-11), in the same folder kept out of
    /// backups.
    public static let photosFolderName = "Photos"
    public static func photoFileName(_ contactId: Int64) -> String { "\(contactId).img" }
    /// "Call suggestions" shows the lead and up to two more (WIDGET-02).
    public static let maxPeople = 3
    /// How many of a list's queue are kept, so a few Laters on the widget
    /// still leave someone to show before Orbit next runs (WIDGET-17).
    public static let keptPeople = 6

    public func encoded() throws -> Data { try JSONEncoder().encode(self) }

    /// A missing or unreadable file reads as empty, so the widget shows
    /// "All quiet for now." rather than a stale or broken face.
    public static func decoded(_ data: Data?) -> WidgetSnapshot {
        guard let data, let snapshot = try? JSONDecoder().decode(WidgetSnapshot.self, from: data) else { return .empty }
        return snapshot
    }
}

/// What the widget shows from each instant on, so it stays right while
/// Orbit is closed. The widget can't rank (it never opens the data), and
/// the ranking moves with time alone: a never-called person is due "now",
/// so someone whose stored due time passes overtakes them, and a pause
/// ends. So the app ranks ahead of time and the widget shows each entry
/// from its date (WIDGET-05's hourly sweep, done in advance).
public struct WidgetTimeline: Codable, Equatable, Sendable {
    public struct Entry: Codable, Equatable, Sendable {
        public let date: Date
        /// "Every list": each list's head, ranked across lists.
        public let snapshot: WidgetSnapshot
        /// One list's queue, for a widget set to follow that list
        /// (WIDGET-13): its first people in Browse's order.
        public let byList: [Int64: WidgetSnapshot]
        public init(date: Date, snapshot: WidgetSnapshot, byList: [Int64: WidgetSnapshot] = [:]) {
            self.date = date
            self.snapshot = snapshot
            self.byList = byList
        }

        /// A timeline written before per-list queues still decodes, so an
        /// update keeps the widget's faces until Orbit next writes.
        public init(from decoder: Decoder) throws {
            let c = try decoder.container(keyedBy: CodingKeys.self)
            date = try c.decode(Date.self, forKey: .date)
            snapshot = try c.decode(WidgetSnapshot.self, forKey: .snapshot)
            byList = try c.decodeIfPresent([Int64: WidgetSnapshot].self, forKey: .byList) ?? [:]
        }
    }

    /// A list a widget can follow, for Widget settings' picker.
    public struct ListChoice: Codable, Equatable, Sendable {
        public let id: Int64
        public let name: String
        public init(id: Int64, name: String) {
            self.id = id
            self.name = name
        }
    }

    /// Oldest first; each differs from the one before it.
    public var entries: [Entry]
    /// The active lists, in Lists order (WIDGET-13's choices).
    public var lists: [ListChoice]
    public init(entries: [Entry], lists: [ListChoice] = []) {
        self.entries = entries
        self.lists = lists
    }

    public init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        entries = try c.decode([Entry].self, forKey: .entries)
        lists = try c.decodeIfPresent([ListChoice].self, forKey: .lists) ?? []
    }

    public static let empty = WidgetTimeline(entries: [])
    /// How far ahead the app ranks. Two days covers a Later (one day, or
    /// three on a big list) on a phone left alone overnight; the app
    /// rewrites it every time it comes to the front.
    public static let horizon: TimeInterval = 48 * 3600

    /// What to show at `now`: the last entry dated at or before it, or the
    /// first one when the clock reads earlier than every entry.
    public func snapshot(at now: Date) -> WidgetSnapshot {
        entry(at: now)?.snapshot ?? .empty
    }

    /// One list's people at `now`. Nil when the list is no longer active
    /// (archived or deleted): the widget then asks for another list rather
    /// than fall back to every list (WIDGET-13).
    public func snapshot(at now: Date, listId: Int64) -> WidgetSnapshot? {
        guard lists.contains(where: { $0.id == listId }) else { return nil }
        return entry(at: now)?.byList[listId] ?? .empty
    }

    public func entry(at now: Date) -> Entry? {
        entries.last { $0.date <= now } ?? entries.first
    }

    /// What a widget shows at `now`, once the Laters tapped on widgets and
    /// not yet applied by Orbit are taken out (WIDGET-17). Nil when it
    /// follows a list that is no longer active.
    ///
    /// A Later moves the person only where Orbit will move them: on the
    /// list it was tapped for, or on every list. So a one-list widget skips
    /// only the requests for its list (or every list), and "Every list"
    /// picks each list's first person still showing there and ranks those
    /// heads again, the way WidgetSurface does, so the next person on the
    /// same list steps up rather than the widget going quiet.
    public func people(at now: Date, listId: Int64?, laters: WidgetLaterQueue) -> [WidgetPerson]? {
        if let listId {
            guard let queue = snapshot(at: now, listId: listId) else { return nil }
            let hidden = laters.hidden(at: now, onList: listId)
            return queue.people.filter { !hidden.contains($0.contactId) }
        }
        guard let entry = entry(at: now) else { return [] }
        if laters.hidden(at: now).isEmpty { return entry.snapshot.people }
        var heads: [(order: Int, person: WidgetPerson)] = []
        for (order, list) in lists.enumerated() {
            let hidden = laters.hidden(at: now, onList: list.id)
            if let head = entry.byList[list.id]?.people.first(where: { !hidden.contains($0.contactId) }) {
                heads.append((order, head))
            }
        }
        let ranked = heads.sorted { a, b in
            let aDue = a.person.dueAt ?? now, bDue = b.person.dueAt ?? now
            if aDue != bDue { return aDue < bDue }
            let aLast = a.person.lastCalledAt ?? .distantPast, bLast = b.person.lastCalledAt ?? .distantPast
            if aLast != bLast { return aLast < bLast }
            if a.person.contactId != b.person.contactId { return a.person.contactId < b.person.contactId }
            return a.order < b.order
        }
        var seen = Set<Int64>()
        return ranked.map(\.person).filter { seen.insert($0.contactId).inserted }
    }

    /// Everyone the timeline may show, so the app can hand the widget
    /// their photos and drop the rest.
    public var contactIds: Set<Int64> {
        Set(entries.flatMap { entry in entry.snapshot.people + entry.byList.values.flatMap(\.people) }.map(\.contactId))
    }

    /// The instants in (`now`, `end`] where a queued person's due time
    /// passes, a second after it like the app's own instants. The app
    /// collapses entries whose unfiltered faces don't change, so when a
    /// pending Later lets a later person step up, their due time can turn
    /// the widget's ranking with no entry there; the widget adds these
    /// while any Later is pending.
    public func turns(after now: Date, until end: Date) -> [Date] {
        let dues = entries.flatMap { $0.byList.values.flatMap(\.people) }.compactMap(\.dueAt)
        return Set(dues.map { $0.addingTimeInterval(1) }).filter { $0 > now && $0 <= end }.sorted()
    }

    public func encoded() throws -> Data { try JSONEncoder().encode(self) }

    /// A missing or unreadable file reads as empty: "All quiet for now."
    public static func decoded(_ data: Data?) -> WidgetTimeline {
        guard let data, let timeline = try? JSONDecoder().decode(WidgetTimeline.self, from: data) else { return .empty }
        return timeline
    }
}

/// The widget's one cross-list ranking, a port of Android's
/// `WidgetSurfaceUseCase` for "Every list": each active list's head, ranked
/// across lists the way each list ranks its own people (SurfaceOrder), one
/// entry per person. ADR 0008's time-of-day weight is 1 for every list since
/// no list has active hours (LIST-25), so it is left out.
public enum WidgetSurface {
    public static func people(heads: [(list: OrbitList, head: SequencedContact)], at now: Date, max: Int = WidgetSnapshot.maxPeople) -> [WidgetPerson] {
        let ranked = heads.enumerated().sorted { a, b in
            if SurfaceOrder.isOrderedBefore(a.element.head, b.element.head) { return true }
            if SurfaceOrder.isOrderedBefore(b.element.head, a.element.head) { return false }
            return a.offset < b.offset // the same person heading two lists: Lists order
        }
        var seen = Set<Int64>()
        var people: [WidgetPerson] = []
        for (_, entry) in ranked where people.count < max {
            guard seen.insert(entry.head.contact.id).inserted else { continue }
            people.append(WidgetPerson(entry.head, listId: entry.list.id, at: now))
        }
        return people
    }
}

extension WidgetPerson {
    /// A cold start (no stored due time and no call at all) is the
    /// engine's "due now" (cooldownNextDue's `return now`) and is stored as
    /// nil (see `dueAt`). Equality with the instant is not the test: a
    /// stored due time landing on an hourly instant would read as nil there
    /// and split the timeline.
    public init(_ head: SequencedContact, listId: Int64, at now: Date) {
        let coldStart = head.membership.nextDueAt == nil && head.lastCalledAt == nil
        self.init(contactId: head.contact.id, listId: listId, name: head.contact.displayName,
                  dueAt: coldStart ? nil : head.nextDueAt, lastCalledAt: head.lastCalledAt)
    }
}

/// Laters tapped on the widget, waiting for Orbit to apply them (WIDGET-17).
/// The widget can't open Orbit's data, so it writes the tap here, in the
/// App Group folder, and hides the person at once; the app applies each
/// move, as of when it was tapped, the next time it runs.
public struct WidgetLaterQueue: Codable, Equatable, Sendable {
    public struct Request: Codable, Equatable, Sendable {
        public let contactId: Int64
        /// The list a one-list widget follows; nil on an every-list widget,
        /// which moves the person on every list they are on, or the same
        /// name could come straight back from another list.
        public let listId: Int64?
        public let tappedAt: Date
        /// Which tap this is, so Orbit applies it once even if the queue
        /// could not be cleared after a save and is read again.
        public let id: UUID
        public init(contactId: Int64, listId: Int64?, tappedAt: Date, id: UUID = UUID()) {
            self.contactId = contactId
            self.listId = listId
            self.tappedAt = tappedAt
            self.id = id
        }

        public init(from decoder: Decoder) throws {
            let c = try decoder.container(keyedBy: CodingKeys.self)
            contactId = try c.decode(Int64.self, forKey: .contactId)
            listId = try c.decodeIfPresent(Int64.self, forKey: .listId)
            tappedAt = try c.decode(Date.self, forKey: .tappedAt)
            id = try c.decodeIfPresent(UUID.self, forKey: .id) ?? UUID()
        }

        /// Whether `other`, tapped later, is the same move again: the same
        /// person, on a list this one already moves them on, while this one
        /// still hides them. The widget only shows that person from a stale
        /// face (a double tap before it redraws), so it is not a new Later.
        public func covers(_ other: Request) -> Bool {
            contactId == other.contactId
                && (listId == nil || listId == other.listId)
                && other.tappedAt.timeIntervalSince(tappedAt) < WidgetLaterQueue.hideFor
        }
    }

    public var requests: [Request]
    public init(requests: [Request] = []) { self.requests = requests }

    public static let fileName = "laters.json"

    /// How long the widget a Later was tapped on offers Undo (WIDGET-18).
    public static let undoShownFor: TimeInterval = 10

    /// The Later a widget following `listId` (nil: every list) may still
    /// undo at `now`: its newest tap, while Orbit hasn't applied it and
    /// within ten seconds. Undo takes that request out of the queue, so
    /// Orbit never writes it; each button names its own request, so a tap
    /// on an old picture can't undo a newer Later.
    public func undoable(at now: Date, listId: Int64?) -> Request? {
        requests
            .filter { $0.listId == listId && now >= $0.tappedAt && now.timeIntervalSince($0.tappedAt) < Self.undoShownFor }
            .max { $0.tappedAt < $1.tappedAt }
    }

    /// When pending Undo buttons leave, after `now`.
    public func undoEnds(after now: Date) -> [Date] {
        Set(requests.map { $0.tappedAt.addingTimeInterval(Self.undoShownFor) }).filter { $0 > now }.sorted()
    }

    /// Takes a tap back out. Returns whether it was still there; gone means
    /// Orbit applied it already, or a second Undo tap came first.
    @discardableResult
    public mutating func remove(_ id: UUID) -> Bool {
        let before = requests.count
        requests.removeAll { $0.id == id }
        return requests.count < before
    }

    /// Adds a tap unless a pending one already covers it (see `covers`).
    /// Returns whether it was added.
    @discardableResult
    public mutating func add(_ request: Request) -> Bool {
        guard !requests.contains(where: { $0.covers(request) }) else { return false }
        requests.append(request)
        return true
    }

    /// A move goes at least a day, so after a day a request no longer hides.
    public static let hideFor: TimeInterval = 24 * 3600

    /// Everyone with a pending request at `now`, on any list.
    public func hidden(at now: Date) -> Set<Int64> {
        Set(requests.filter { pending($0, at: now) }.map(\.contactId))
    }

    /// The people hidden on one list's queue: requests for that list, or
    /// for every list. A request for another list leaves them showing here,
    /// since Orbit won't move them here either.
    public func hidden(at now: Date, onList listId: Int64) -> Set<Int64> {
        Set(requests.filter { pending($0, at: now) && ($0.listId == nil || $0.listId == listId) }.map(\.contactId))
    }

    /// When pending requests stop hiding, after `now`: the widget needs an
    /// entry then, or a person would stay hidden while Orbit stays closed.
    public func expiries(after now: Date) -> [Date] {
        Set(requests.map { $0.tappedAt.addingTimeInterval(Self.hideFor) }).filter { $0 > now }.sorted()
    }

    private func pending(_ request: Request, at now: Date) -> Bool {
        now.timeIntervalSince(request.tappedAt) < Self.hideFor
    }

    public func encoded() throws -> Data { try JSONEncoder().encode(self) }

    public static func decoded(_ data: Data?) -> WidgetLaterQueue {
        guard let data, let queue = try? JSONDecoder().decode(WidgetLaterQueue.self, from: data) else { return WidgetLaterQueue() }
        return queue
    }
}
