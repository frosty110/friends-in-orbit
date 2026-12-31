import Foundation

/// The few contact fields the rule engines read. Mirrors Android's
/// `domain/rule/ContactSnapshot.kt`: engines take this, not a stored row, so
/// tests can build one by hand.
public struct ContactSnapshot: Equatable, Sendable {
    public let id: Int64
    public let isIgnored: Bool
    public let pausedUntil: Date?

    public init(id: Int64, isIgnored: Bool = false, pausedUntil: Date? = nil) {
        self.id = id
        self.isIgnored = isIgnored
        self.pausedUntil = pausedUntil
    }
}
