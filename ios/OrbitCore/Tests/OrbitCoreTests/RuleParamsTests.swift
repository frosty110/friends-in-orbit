import XCTest
@testable import OrbitCore

/// Ports Android's `RuleParamsSerializationTest`, `OverrideResolverTest`,
/// `RuleIntervalTest` and `EngineFactoryTest`. The JSON strings are in the
/// exact form Android stores, so these also pin cross-platform compatibility.
final class RuleParamsTests: XCTestCase {
    func testDefaultsEncodeToJustTheType() throws {
        XCTAssertEqual(try RuleParams.keepInTouch(.defaults).encodedJSON(), #"{"type":"keepInTouch"}"#)
        XCTAssertEqual(try RuleParams.lateNight(.defaults).encodedJSON(), #"{"type":"lateNight"}"#)
        XCTAssertEqual(try RuleParams.energize(.defaults).encodedJSON(), #"{"type":"energize"}"#)
    }

    func testRoundTripsEachSubtype() throws {
        let all: [RuleParams] = [
            .keepInTouch(RuleParams.KeepInTouch.defaults.withIntervalHours(720)),
            .lateNight(.defaults),
            .energize(RuleParams.Energize(cooldownMinHours: 10, cooldownMaxHours: 20, escalationFactor: 2, skipPenaltyHours: 1, shortCallThresholdSeconds: 30, shortCallResetPct: 5, incomingCallResetPct: 6)),
        ]
        for p in all {
            XCTAssertEqual(try RuleParams.decode(json: try p.encodedJSON()), p)
        }
    }

    func testDecodesAndroidJSONWithMissingAndUnknownKeys() throws {
        let json = #"{"type":"keepInTouch","cooldownMinHours":720,"cooldownMaxHours":1008,"someFutureField":true}"#
        guard case .keepInTouch(let p) = try RuleParams.decode(json: json) else { return XCTFail("wrong subtype") }
        XCTAssertEqual(p.cooldownMinHours, 720)
        XCTAssertEqual(p.cooldownMaxHours, 1008)
        XCTAssertEqual(p.skipPenaltyHours, 24)
        XCTAssertEqual(p.incomingCallResetPct, 50)
    }

    func testUnknownTypeThrows() {
        XCTAssertThrowsError(try RuleParams.decode(json: #"{"type":"mystery"}"#)) { error in
            XCTAssertEqual(error as? RuleParams.UnknownTypeError, RuleParams.UnknownTypeError(type: "mystery"))
        }
    }

    func testContactOverrideBeatsListOverrideBeatsTemplate() throws {
        let template = #"{"type":"keepInTouch"}"#
        let list = #"{"type":"keepInTouch","cooldownMinHours":240}"#
        let contact = #"{"type":"energize"}"#
        XCTAssertEqual(try resolveParams(contactOverrideJSON: nil, listOverrideJSON: nil, templateJSON: template), .keepInTouch(.defaults))
        XCTAssertEqual(try resolveParams(contactOverrideJSON: nil, listOverrideJSON: list, templateJSON: template).baseIntervalHours, 240)
        XCTAssertEqual(try resolveParams(contactOverrideJSON: contact, listOverrideJSON: list, templateJSON: template), .energize(.defaults))
    }

    func testBaseIntervalAndHowOftenMove() {
        XCTAssertEqual(RuleParams.lateNight(.defaults).baseIntervalHours, 72)
        XCTAssertEqual(RuleParams.energize(.defaults).baseIntervalHours, 24)

        var kept = RuleParams.KeepInTouch.defaults
        kept.skipPenaltyHours = 12
        let moved = RuleParams.keepInTouchEvery(240, from: .keepInTouch(kept))
        XCTAssertEqual(moved.cooldownMinHours, 240)
        XCTAssertEqual(moved.skipPenaltyHours, 12, "Keep in touch keeps its other numbers")

        let fromLateNight = RuleParams.keepInTouchEvery(240, from: .lateNight(.defaults))
        XCTAssertEqual(fromLateNight, RuleParams.KeepInTouch.defaults.withIntervalHours(240))
        XCTAssertEqual(RuleParams.keepInTouchEvery(240, from: nil), RuleParams.KeepInTouch.defaults.withIntervalHours(240))
    }

    func testEngineForPicksTheMatchingEngine() {
        XCTAssertTrue(engine(for: .keepInTouch(.defaults)) is KeepInTouchEngine)
        XCTAssertTrue(engine(for: .lateNight(.defaults)) is LateNightEngine)
        XCTAssertTrue(engine(for: .energize(.defaults)) is EnergizeEngine)
    }
}
