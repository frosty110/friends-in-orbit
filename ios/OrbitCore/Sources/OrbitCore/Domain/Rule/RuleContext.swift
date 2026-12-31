import Foundation

/// A wall-clock time of day, for a list's active hours.
public struct TimeOfDay: Equatable, Sendable {
    public let hour: Int
    public let minute: Int

    public init(hour: Int, minute: Int = 0) {
        self.hour = hour
        self.minute = minute
    }
}

/// Everything an engine needs about one contact's recent calls, mirroring
/// Android's `domain/rule/RuleContext.kt`. The `lastCall*` fields are nil when
/// the contact has no call events: engines read a nil `lastCallAt` as a cold
/// start and surface the person at once.
public struct RuleContext: Equatable, Sendable {
    public let lastCallAt: Date?
    public let lastCallDurationSec: Int
    public let lastCallDirection: CallDirection?
    public let lastCallSource: CallSource?
    public let skipCount: Int
    public let params: RuleParams
    public let activeHoursStart: TimeOfDay?
    public let activeHoursEnd: TimeOfDay?

    public init(
        lastCallAt: Date?,
        lastCallDurationSec: Int = 0,
        lastCallDirection: CallDirection? = nil,
        lastCallSource: CallSource? = nil,
        skipCount: Int = 0,
        params: RuleParams,
        activeHoursStart: TimeOfDay? = nil,
        activeHoursEnd: TimeOfDay? = nil
    ) {
        self.lastCallAt = lastCallAt
        self.lastCallDurationSec = lastCallDurationSec
        self.lastCallDirection = lastCallDirection
        self.lastCallSource = lastCallSource
        self.skipCount = skipCount
        self.params = params
        self.activeHoursStart = activeHoursStart
        self.activeHoursEnd = activeHoursEnd
    }
}
