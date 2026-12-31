import Foundation

/// The rule templates a list can run, mirroring Android's `RuleKind`.
public enum RuleKind: String, Codable, CaseIterable, Sendable {
    case keepInTouch = "KEEP_IN_TOUCH"
    case lateNight = "LATE_NIGHT"
    case energize = "ENERGIZE"

    /// The template's params: its defaults.
    public var defaultParams: RuleParams {
        switch self {
        case .keepInTouch: return .keepInTouch(.defaults)
        case .lateNight: return .lateNight(.defaults)
        case .energize: return .energize(.defaults)
        }
    }
}

/// A person Orbit tracks, mirroring the fields of Android's `ContactEntity`
/// that the iPhone app uses so far.
public struct Contact: Codable, Equatable, Identifiable, Sendable {
    public let id: Int64
    /// The Contacts framework's identifier, when the person came from the
    /// address book.
    public var phoneContactIdentifier: String?
    public var phoneNumber: String
    public var normalizedPhone: String
    public var displayName: String
    public var firstSeenAt: Date
    public var isIgnored: Bool
    public var isArchived: Bool
    /// The person is no longer in the address book. Their history stays.
    public var isOrphaned: Bool
    public var pausedUntil: Date?
    /// A per-contact rule override, in RuleParams JSON (DOM-04).
    public var ruleOverrideJSON: String?

    public init(
        id: Int64,
        phoneContactIdentifier: String? = nil,
        phoneNumber: String,
        normalizedPhone: String,
        displayName: String,
        firstSeenAt: Date,
        isIgnored: Bool = false,
        isArchived: Bool = false,
        isOrphaned: Bool = false,
        pausedUntil: Date? = nil,
        ruleOverrideJSON: String? = nil
    ) {
        self.id = id
        self.phoneContactIdentifier = phoneContactIdentifier
        self.phoneNumber = phoneNumber
        self.normalizedPhone = normalizedPhone
        self.displayName = displayName
        self.firstSeenAt = firstSeenAt
        self.isIgnored = isIgnored
        self.isArchived = isArchived
        self.isOrphaned = isOrphaned
        self.pausedUntil = pausedUntil
        self.ruleOverrideJSON = ruleOverrideJSON
    }

    public var snapshot: ContactSnapshot {
        ContactSnapshot(id: id, isIgnored: isIgnored, pausedUntil: pausedUntil)
    }
}

/// A list of people, mirroring Android's `ListEntity`.
public struct OrbitList: Codable, Equatable, Identifiable, Sendable {
    public let id: Int64
    public var name: String
    public var sortOrder: Int
    public var isArchived: Bool
    public var template: RuleKind
    /// A per-list override, in RuleParams JSON (LIST-04). "How often" writes it.
    public var paramsOverrideJSON: String?
    /// The nudge days and times, in Android's JSON (NOTIF-10); nil means the
    /// default, every day at 10:00.
    public var nudgeScheduleJSON: String?
    /// "Send nudges" off. Optional so files saved before nudges existed still
    /// read; nil means nudges are on.
    public var nudgesPaused: Bool?

    public init(
        id: Int64,
        name: String,
        sortOrder: Int,
        isArchived: Bool = false,
        template: RuleKind = .keepInTouch,
        paramsOverrideJSON: String? = nil,
        nudgeScheduleJSON: String? = nil,
        nudgesPaused: Bool? = nil
    ) {
        self.id = id
        self.name = name
        self.sortOrder = sortOrder
        self.isArchived = isArchived
        self.template = template
        self.paramsOverrideJSON = paramsOverrideJSON
        self.nudgeScheduleJSON = nudgeScheduleJSON
        self.nudgesPaused = nudgesPaused
    }

    public var sendsNudges: Bool { nudgesPaused != true }
    public var nudgeSchedule: NudgeSchedule { NudgeSchedule.fromStoredJSON(nudgeScheduleJSON) }
}

/// A person's place on one list, mirroring Android's `ListMembershipEntity`.
/// `nextDueAt` is the source of truth for when they next come up there; nil
/// means never scheduled, so the engine's cold-start answer is used.
public struct Membership: Codable, Equatable, Sendable {
    public let contactId: Int64
    public let listId: Int64
    public var addedAt: Date
    public var nextDueAt: Date?
    public var skipCount: Int

    public init(contactId: Int64, listId: Int64, addedAt: Date, nextDueAt: Date? = nil, skipCount: Int = 0) {
        self.contactId = contactId
        self.listId = listId
        self.addedAt = addedAt
        self.nextDueAt = nextDueAt
        self.skipCount = skipCount
    }
}

/// One call, mirroring Android's `CallEventEntity`.
public struct CallEvent: Codable, Equatable, Identifiable, Sendable {
    public let id: Int64
    public let contactId: Int64
    public let occurredAt: Date
    public let direction: CallDirection
    public let durationSec: Int
    public let source: CallSource

    public init(id: Int64, contactId: Int64, occurredAt: Date, direction: CallDirection, durationSec: Int, source: CallSource) {
        self.id = id
        self.contactId = contactId
        self.occurredAt = occurredAt
        self.direction = direction
        self.durationSec = durationSec
        self.source = source
    }
}
