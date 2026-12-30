import Foundation

/// The numbers every cadence engine reads. Keep in touch, Late night and
/// Energize are one algorithm with different starting values (Android's
/// `RuleInterval.kt` says the same), so their parameter types share this shape.
public protocol CooldownParams: Equatable, Sendable {
    var cooldownMinHours: Int { get }
    var cooldownMaxHours: Int { get }
    var escalationFactor: Double { get }
    var skipPenaltyHours: Int { get }
    var shortCallThresholdSeconds: Int { get }
    var shortCallResetPct: Int { get }
    var incomingCallResetPct: Int { get }

    /// The template's starting values.
    static var defaults: Self { get }

    init(
        cooldownMinHours: Int,
        cooldownMaxHours: Int,
        escalationFactor: Double,
        skipPenaltyHours: Int,
        shortCallThresholdSeconds: Int,
        shortCallResetPct: Int,
        incomingCallResetPct: Int
    )
}

/// Tunable parameters per rule template, mirroring Android's
/// `domain/rule/RuleParams.kt` (DOM-03). Stored as JSON in exactly Android's
/// format: a `"type"` discriminator (`keepInTouch`, `lateNight`, `energize`),
/// fields left out when they hold the default, unknown keys ignored. That keeps
/// an export from one platform readable on the other.
public enum RuleParams: Equatable, Sendable {
    case keepInTouch(KeepInTouch)
    case lateNight(LateNight)
    case energize(Energize)

    public struct KeepInTouch: CooldownParams {
        public var cooldownMinHours: Int
        public var cooldownMaxHours: Int
        public var escalationFactor: Double
        public var skipPenaltyHours: Int
        public var shortCallThresholdSeconds: Int
        public var shortCallResetPct: Int
        public var incomingCallResetPct: Int

        public static let defaults = KeepInTouch(
            cooldownMinHours: 48,
            cooldownMaxHours: 336,
            escalationFactor: 1.5,
            skipPenaltyHours: 24,
            shortCallThresholdSeconds: 60,
            shortCallResetPct: 25,
            incomingCallResetPct: 50
        )

        /// Skip-escalation room kept above the chosen interval: the template
        /// defaults' span, 336h - 48h = 288h. Same value as Android.
        public static let skipHeadroomHours = 288

        public init(
            cooldownMinHours: Int,
            cooldownMaxHours: Int,
            escalationFactor: Double,
            skipPenaltyHours: Int,
            shortCallThresholdSeconds: Int,
            shortCallResetPct: Int,
            incomingCallResetPct: Int
        ) {
            self.cooldownMinHours = cooldownMinHours
            self.cooldownMaxHours = cooldownMaxHours
            self.escalationFactor = escalationFactor
            self.skipPenaltyHours = skipPenaltyHours
            self.shortCallThresholdSeconds = shortCallThresholdSeconds
            self.shortCallResetPct = shortCallResetPct
            self.incomingCallResetPct = incomingCallResetPct
        }

        /// A copy tuned to "aim for every N hours", with both cooldown bounds
        /// moved together. Moving only the minimum let the default 336h cap
        /// silently turn "every 30 days" into "every 14 days" on Android; the
        /// rule engine README calls this "Interval honesty".
        public func withIntervalHours(_ hours: Int) -> KeepInTouch {
            let interval = max(hours, 1)
            var copy = self
            copy.cooldownMinHours = interval
            copy.cooldownMaxHours = interval + Self.skipHeadroomHours
            return copy
        }
    }

    public struct LateNight: CooldownParams {
        public var cooldownMinHours: Int
        public var cooldownMaxHours: Int
        public var escalationFactor: Double
        public var skipPenaltyHours: Int
        public var shortCallThresholdSeconds: Int
        public var shortCallResetPct: Int
        public var incomingCallResetPct: Int

        public static let defaults = LateNight(
            cooldownMinHours: 72,
            cooldownMaxHours: 504,
            escalationFactor: 1.25,
            skipPenaltyHours: 48,
            shortCallThresholdSeconds: 60,
            shortCallResetPct: 20,
            incomingCallResetPct: 40
        )

        public init(
            cooldownMinHours: Int,
            cooldownMaxHours: Int,
            escalationFactor: Double,
            skipPenaltyHours: Int,
            shortCallThresholdSeconds: Int,
            shortCallResetPct: Int,
            incomingCallResetPct: Int
        ) {
            self.cooldownMinHours = cooldownMinHours
            self.cooldownMaxHours = cooldownMaxHours
            self.escalationFactor = escalationFactor
            self.skipPenaltyHours = skipPenaltyHours
            self.shortCallThresholdSeconds = shortCallThresholdSeconds
            self.shortCallResetPct = shortCallResetPct
            self.incomingCallResetPct = incomingCallResetPct
        }
    }

    public struct Energize: CooldownParams {
        public var cooldownMinHours: Int
        public var cooldownMaxHours: Int
        public var escalationFactor: Double
        public var skipPenaltyHours: Int
        public var shortCallThresholdSeconds: Int
        public var shortCallResetPct: Int
        public var incomingCallResetPct: Int

        public static let defaults = Energize(
            cooldownMinHours: 24,
            cooldownMaxHours: 168,
            escalationFactor: 1.75,
            skipPenaltyHours: 12,
            shortCallThresholdSeconds: 60,
            shortCallResetPct: 30,
            incomingCallResetPct: 60
        )

        public init(
            cooldownMinHours: Int,
            cooldownMaxHours: Int,
            escalationFactor: Double,
            skipPenaltyHours: Int,
            shortCallThresholdSeconds: Int,
            shortCallResetPct: Int,
            incomingCallResetPct: Int
        ) {
            self.cooldownMinHours = cooldownMinHours
            self.cooldownMaxHours = cooldownMaxHours
            self.escalationFactor = escalationFactor
            self.skipPenaltyHours = skipPenaltyHours
            self.shortCallThresholdSeconds = shortCallThresholdSeconds
            self.shortCallResetPct = shortCallResetPct
            self.incomingCallResetPct = incomingCallResetPct
        }
    }
}

// MARK: - JSON, in Android's stored format

extension RuleParams: Codable {
    enum CodingKeys: String, CodingKey {
        case type
        case cooldownMinHours
        case cooldownMaxHours
        case escalationFactor
        case skipPenaltyHours
        case shortCallThresholdSeconds
        case shortCallResetPct
        case incomingCallResetPct
    }

    /// Thrown for a `"type"` this version does not know. Never decoded to a
    /// default engine: a wrong engine running quietly is worse than a refusal
    /// (rules.md Code 3), which is also why Android dispatches on the decoded type.
    public struct UnknownTypeError: Error, Equatable {
        public let type: String
    }

    public init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        let type = try c.decode(String.self, forKey: .type)
        switch type {
        case "keepInTouch": self = .keepInTouch(try Self.fields(c))
        case "lateNight": self = .lateNight(try Self.fields(c))
        case "energize": self = .energize(try Self.fields(c))
        default: throw UnknownTypeError(type: type)
        }
    }

    public func encode(to encoder: Encoder) throws {
        var c = encoder.container(keyedBy: CodingKeys.self)
        switch self {
        case .keepInTouch(let p):
            try c.encode("keepInTouch", forKey: .type)
            try Self.encodeFields(p, into: &c)
        case .lateNight(let p):
            try c.encode("lateNight", forKey: .type)
            try Self.encodeFields(p, into: &c)
        case .energize(let p):
            try c.encode("energize", forKey: .type)
            try Self.encodeFields(p, into: &c)
        }
    }

    private static func fields<P: CooldownParams>(_ c: KeyedDecodingContainer<CodingKeys>) throws -> P {
        let d = P.defaults
        return P(
            cooldownMinHours: try c.decodeIfPresent(Int.self, forKey: .cooldownMinHours) ?? d.cooldownMinHours,
            cooldownMaxHours: try c.decodeIfPresent(Int.self, forKey: .cooldownMaxHours) ?? d.cooldownMaxHours,
            escalationFactor: try c.decodeIfPresent(Double.self, forKey: .escalationFactor) ?? d.escalationFactor,
            skipPenaltyHours: try c.decodeIfPresent(Int.self, forKey: .skipPenaltyHours) ?? d.skipPenaltyHours,
            shortCallThresholdSeconds: try c.decodeIfPresent(Int.self, forKey: .shortCallThresholdSeconds)
                ?? d.shortCallThresholdSeconds,
            shortCallResetPct: try c.decodeIfPresent(Int.self, forKey: .shortCallResetPct) ?? d.shortCallResetPct,
            incomingCallResetPct: try c.decodeIfPresent(Int.self, forKey: .incomingCallResetPct)
                ?? d.incomingCallResetPct
        )
    }

    /// Writes only the fields that differ from the template's defaults, like
    /// Android's `encodeDefaults = false`.
    private static func encodeFields<P: CooldownParams>(
        _ p: P,
        into c: inout KeyedEncodingContainer<CodingKeys>
    ) throws {
        let d = P.defaults
        if p.cooldownMinHours != d.cooldownMinHours { try c.encode(p.cooldownMinHours, forKey: .cooldownMinHours) }
        if p.cooldownMaxHours != d.cooldownMaxHours { try c.encode(p.cooldownMaxHours, forKey: .cooldownMaxHours) }
        if p.escalationFactor != d.escalationFactor { try c.encode(p.escalationFactor, forKey: .escalationFactor) }
        if p.skipPenaltyHours != d.skipPenaltyHours { try c.encode(p.skipPenaltyHours, forKey: .skipPenaltyHours) }
        if p.shortCallThresholdSeconds != d.shortCallThresholdSeconds {
            try c.encode(p.shortCallThresholdSeconds, forKey: .shortCallThresholdSeconds)
        }
        if p.shortCallResetPct != d.shortCallResetPct { try c.encode(p.shortCallResetPct, forKey: .shortCallResetPct) }
        if p.incomingCallResetPct != d.incomingCallResetPct {
            try c.encode(p.incomingCallResetPct, forKey: .incomingCallResetPct)
        }
    }

    /// Decodes stored params JSON.
    public static func decode(json: String) throws -> RuleParams {
        try JSONDecoder().decode(RuleParams.self, from: Data(json.utf8))
    }

    /// Encodes to the stored JSON form, keys sorted so the same params always
    /// produce the same string.
    public func encodedJSON() throws -> String {
        let encoder = JSONEncoder()
        encoder.outputFormatting = [.sortedKeys]
        return String(decoding: try encoder.encode(self), as: UTF8.self)
    }
}
