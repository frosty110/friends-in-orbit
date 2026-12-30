import Foundation

/// The flat wait after a reach-out that did not connect (`CallSource.attempt`),
/// mirroring Android's `domain/rule/AttemptCooldown.kt`. An attempt is not a
/// connection: it should neither nag you to redial tomorrow nor push the person
/// out for the full cadence. Every engine uses the same three days.
public enum AttemptCooldown {
    public static let duration: TimeInterval = 3 * 24 * 60 * 60
}
