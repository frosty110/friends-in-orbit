import Foundation
@testable import OrbitCore

/// A clock tests can pin and move, like Android's `TestClock`.
final class TestClock: Clock {
    private(set) var current: Date
    init(_ start: Date) { current = start }
    func now() -> Date { current }
    func advance(hours: Double) { current = current.addingTimeInterval(hours * 3600) }
}

/// 2026-01-01T12:00:00Z, the same instant Android's engine tests start from.
let T0 = Date(timeIntervalSince1970: 1_767_268_800)

func hours(_ h: Int64) -> TimeInterval { TimeInterval(h * 3600) }
func minutes(_ m: Int64) -> TimeInterval { TimeInterval(m * 60) }
