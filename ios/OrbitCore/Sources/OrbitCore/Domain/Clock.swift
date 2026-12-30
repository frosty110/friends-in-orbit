import Foundation

/// Injectable time source for the domain layer, the Swift twin of Android's
/// `domain/clock/Clock.kt`. Domain code that reads the current time depends on
/// `Clock`, never on `Date()` directly, so tests can pin and advance time.
public protocol Clock {
    func now() -> Date
}

/// Production clock.
public struct SystemClock: Clock {
    public init() {}
    public func now() -> Date { Date() }
}
