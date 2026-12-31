import XCTest
@testable import OrbitCore

/// Ports Android's `LateNightEngineTest`.
final class LateNightEngineTests: XCTestCase {
    func testTruthTableWithDefaults() {
        let p = RuleParams.LateNight.defaults
        assertCooldownTruthTable(engine: LateNightEngine(params: p), params: p, wrap: RuleParams.lateNight)
    }

    func testDefaultsMatchAndroid() {
        let p = RuleParams.LateNight.defaults
        XCTAssertEqual([p.cooldownMinHours, p.cooldownMaxHours, p.skipPenaltyHours, p.shortCallThresholdSeconds, p.shortCallResetPct, p.incomingCallResetPct], [72, 504, 48, 60, 20, 40])
        XCTAssertEqual(p.escalationFactor, 1.25)
    }
}
