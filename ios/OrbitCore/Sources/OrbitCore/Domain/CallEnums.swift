import Foundation

/// Which way a call went. Raw values match the Android app's enum names
/// (`data/entity/Enums.kt`), so exported data reads the same on both platforms.
public enum CallDirection: String, Codable, Equatable, Sendable {
    case outgoing = "OUTGOING"
    case incoming = "INCOMING"
}

/// Where a call event came from. Same three cases as Android, so the rule
/// engines stay identical across platforms.
///
/// - `callLog`: a call Orbit saw connect. On Android that is a row in the
///   system call log. On iPhone it is a call started from Orbit that the user
///   confirmed reaching (CALL-10 in features/call-detection/README.md).
/// - `manual`: a connection the user logged by hand (another app, in person).
/// - `attempt`: a reach-out that did not connect. It nudges the rotation a
///   little (`AttemptCooldown`) but never counts as a connection.
public enum CallSource: String, Codable, Equatable, Sendable {
    case callLog = "CALL_LOG"
    case manual = "MANUAL"
    case attempt = "ATTEMPT"
}
