import Foundation

/// Everything the iPhone app stores, in one value. Small by design: a few
/// hundred people and their calls. Saved whole, atomically, by an
/// `OrbitPersistence`, so a crash can never leave half a write.
public struct OrbitData: Codable, Equatable, Sendable {
    /// Bumped when the shape changes in a way old files cannot decode.
    public var schemaVersion: Int
    public var contacts: [Contact]
    public var lists: [OrbitList]
    public var memberships: [Membership]
    public var callEvents: [CallEvent]
    /// A call started from Orbit, waiting for "Did you reach them?" (CALL-08).
    public var pendingCall: PendingCall?
    public var nextId: Int64
    /// The widget Laters already applied that may still sit in the widget's
    /// queue (WIDGET-17): the queue is cleared after the save, so if that
    /// clear fails they are read again and must not move anyone twice.
    /// Holds only ids from the last queue read. Optional so older files
    /// decode.
    public var appliedWidgetLaters: [UUID]?

    public static let currentSchemaVersion = 1

    public init(
        contacts: [Contact] = [],
        lists: [OrbitList] = [],
        memberships: [Membership] = [],
        callEvents: [CallEvent] = [],
        pendingCall: PendingCall? = nil,
        nextId: Int64 = 1
    ) {
        self.schemaVersion = Self.currentSchemaVersion
        self.contacts = contacts
        self.lists = lists
        self.memberships = memberships
        self.callEvents = callEvents
        self.pendingCall = pendingCall
        self.nextId = nextId
    }

    mutating func takeId() -> Int64 {
        defer { nextId += 1 }
        return nextId
    }
}

/// Where `OrbitData` lives.
public protocol OrbitPersistence {
    func load() throws -> OrbitData
    func save(_ data: OrbitData) throws
}

/// Keeps data in memory only: tests and previews.
public final class InMemoryPersistence: OrbitPersistence {
    public private(set) var stored: OrbitData
    public var failNextSave = false

    public init(_ data: OrbitData = OrbitData()) { stored = data }

    public func load() throws -> OrbitData { stored }

    public func save(_ data: OrbitData) throws {
        if failNextSave {
            failNextSave = false
            throw CocoaError(.fileWriteUnknown)
        }
        stored = data
    }
}

/// A JSON file in the app's Application Support folder, written atomically.
///
/// Encryption at rest (Android's ADR 0002, SQLCipher) comes from iOS Data
/// Protection here: the file is written with `.completeFileProtection`, so
/// iOS keeps it encrypted whenever the phone is locked. That is the
/// platform's own mechanism rather than a second key to manage.
public final class FilePersistence: OrbitPersistence {
    public let url: URL

    public init(url: URL) { self.url = url }

    /// `Application Support/Orbit/orbit.json`, kept out of iCloud and computer
    /// backups. iOS backs up Application Support by default, and Orbit's data
    /// never leaves the phone ("No automatic cloud backup", privacy-and-lock);
    /// moving it to another phone is the user's own encrypted export.
    public static func standard() throws -> FilePersistence {
        let base = try FileManager.default.url(
            for: .applicationSupportDirectory, in: .userDomainMask, appropriateFor: nil, create: true
        )
        var folder = base.appendingPathComponent("Orbit", isDirectory: true)
        try FileManager.default.createDirectory(at: folder, withIntermediateDirectories: true)
        var values = URLResourceValues()
        values.isExcludedFromBackup = true
        try folder.setResourceValues(values)
        return FilePersistence(url: folder.appendingPathComponent("orbit.json"))
    }

    public func load() throws -> OrbitData {
        guard FileManager.default.fileExists(atPath: url.path) else { return OrbitData() }
        // Dates use Foundation's default encoding (seconds as a Double), which
        // round-trips exactly; ISO 8601 would drop the fraction of a second.
        return try JSONDecoder().decode(OrbitData.self, from: Data(contentsOf: url))
    }

    public func save(_ data: OrbitData) throws {
        let encoder = JSONEncoder()
        encoder.outputFormatting = [.sortedKeys]
        var options: Data.WritingOptions = [.atomic]
        #if os(iOS)
        options.insert(.completeFileProtection)
        #endif
        try encoder.encode(data).write(to: url, options: options)
    }
}
