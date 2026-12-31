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

/// What the widget draws, written by the app into the shared App Group
/// container and only read by the widget (WIDGET-03's narrow door: the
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

    public func encoded() throws -> Data { try JSONEncoder().encode(self) }

    /// A missing or unreadable file reads as empty, so the widget shows
    /// "All quiet for now." rather than a stale or broken face.
    public static func decoded(_ data: Data?) -> WidgetSnapshot {
        guard let data, let snapshot = try? JSONDecoder().decode(WidgetSnapshot.self, from: data) else { return .empty }
        return snapshot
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
