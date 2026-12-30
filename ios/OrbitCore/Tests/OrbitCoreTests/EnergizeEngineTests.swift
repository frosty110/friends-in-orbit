import XCTest
@testable import OrbitCore

/// Ports Android's `EnergizeEngineTest`.
final class EnergizeEngineTests: XCTestCase {
    func testTruthTableWithDefaults() {
        let p = RuleParams.Energize.defaults
        assertCooldownTruthTable(engine: EnergizeEngine(params: p), params: p, wrap: RuleParams.energize)
    }

    func testDefaultsMatchAndroid() {
        let p = RuleParams.Energize.defaults
        XCTAssertEqual([p.cooldownMinHours, p.cooldownMaxHours, p.skipPenaltyHours, p.shortCallThresholdSeconds, p.shortCallResetPct, p.incomingCallResetPct], [24, 168, 12, 60, 30, 60])
        XCTAssertEqual(p.escalationFactor, 1.75)
    }

    func testKeepInTouchAlsoPassesTheSharedTable() {
        let p = RuleParams.KeepInTouch.defaults
        assertCooldownTruthTable(engine: KeepInTouchEngine(params: p), params: p, wrap: RuleParams.keepInTouch)
    }
}
