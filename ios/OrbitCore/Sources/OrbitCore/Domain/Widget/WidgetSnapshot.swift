import Foundation

/// One person on the widget, and where a tap on them goes.
public struct WidgetPerson: Codable, Equatable, Sendable {
    public let contactId: Int64
    /// The list whose head they are: a tap opens that list's cards
    /// (WIDGET-08).
    public let listId: Int64
    public let name: String

    public init(contactId: Int64, listId: Int64, name: String) {
        self.contactId = contactId
        self.listId = listId
        self.name = name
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
    /// "Call suggestions" shows the lead and up to two more (WIDGET-02).
    public static let maxPeople = 3
    /// How many are kept, so a few Laters on the widget still leave someone
    /// to show before Orbit next runs (WIDGET-17).
    public static let keptPeople = 6

    /// The people still to show once those moved to later on the widget,
    /// and not yet applied by the app, are taken out.
    public func hiding(_ contactIds: Set<Int64>) -> WidgetSnapshot {
        contactIds.isEmpty ? self : WidgetSnapshot(people: people.filter { !contactIds.contains($0.contactId) })
    }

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
    public static func people(heads: [(list: OrbitList, head: SequencedContact)], max: Int = WidgetSnapshot.maxPeople) -> [WidgetPerson] {
        let ranked = heads.enumerated().sorted { a, b in
            if SurfaceOrder.isOrderedBefore(a.element.head, b.element.head) { return true }
            if SurfaceOrder.isOrderedBefore(b.element.head, a.element.head) { return false }
            return a.offset < b.offset // the same person heading two lists: Lists order
        }
        var seen = Set<Int64>()
        var people: [WidgetPerson] = []
        for (_, entry) in ranked where people.count < max {
            guard seen.insert(entry.head.contact.id).inserted else { continue }
            people.append(WidgetPerson(contactId: entry.head.contact.id, listId: entry.list.id, name: entry.head.contact.displayName))
        }
        return people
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
        public init(contactId: Int64, listId: Int64?, tappedAt: Date) {
            self.contactId = contactId
            self.listId = listId
            self.tappedAt = tappedAt
        }
    }

    public var requests: [Request]
    public init(requests: [Request] = []) { self.requests = requests }

    public static let fileName = "laters.json"

    /// The people the widget hides until Orbit applies their moves. A move
    /// goes at least a day, so after a day the request no longer hides.
    public func hidden(at now: Date) -> Set<Int64> {
        Set(requests.filter { now.timeIntervalSince($0.tappedAt) < 24 * 3600 }.map(\.contactId))
    }

    public func encoded() throws -> Data { try JSONEncoder().encode(self) }

    public static func decoded(_ data: Data?) -> WidgetLaterQueue {
        guard let data, let queue = try? JSONDecoder().decode(WidgetLaterQueue.self, from: data) else { return WidgetLaterQueue() }
        return queue
    }
}
