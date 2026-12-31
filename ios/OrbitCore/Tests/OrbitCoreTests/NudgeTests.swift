import XCTest
@testable import OrbitCore

/// NOTIF-10 to NOTIF-12 on iPhone: the stored schedule and the plan of
/// repeating nudges.
final class NudgeTests: XCTestCase {
    func testTheDefaultMatchesAndroidsStoredJSONByteForByte() {
        XCTAssertEqual(
            NudgeSchedule.default.encodedJSON(),
            #"{"days":["MONDAY","TUESDAY","WEDNESDAY","THURSDAY","FRIDAY","SATURDAY","SUNDAY"],"times":["10:00"]}"#
        )
    }

    func testStoredJSONRoundTripsAndUnreadableMeansDefault() {
        let s = NudgeSchedule(days: [.FRIDAY, .MONDAY], times: [NudgeSchedule.Time(hour: 18, minute: 30)!, NudgeSchedule.Time(hour: 9, minute: 5)!])
        XCTAssertEqual(s.encodedJSON(), #"{"days":["MONDAY","FRIDAY"],"times":["18:30","09:05"]}"#)
        XCTAssertEqual(NudgeSchedule.fromStoredJSON(s.encodedJSON()), s)
        XCTAssertEqual(NudgeSchedule.fromStoredJSON(nil), .default)
        XCTAssertEqual(NudgeSchedule.fromStoredJSON(""), .default)
        XCTAssertEqual(NudgeSchedule.fromStoredJSON(#"{"days":["MONDAY"],"times":["25:00"]}"#), .default)
    }

    func testAFileSavedBeforeNudgesStillReads() throws {
        let old = #"{"id":1,"name":"Family","sortOrder":0,"isArchived":false,"template":"KEEP_IN_TOUCH"}"#
        let list = try JSONDecoder().decode(OrbitList.self, from: Data(old.utf8))
        XCTAssertTrue(list.sendsNudges)
        XCTAssertEqual(list.nudgeSchedule, .default)
    }

    func testThePlanLeavesOutArchivedPausedAndEmptyLists() {
        let on = OrbitList(id: 1, name: "A", sortOrder: 0, nudgeScheduleJSON: #"{"days":["MONDAY","SUNDAY"],"times":["10:00"]}"#)
        let archived = OrbitList(id: 2, name: "B", sortOrder: 1, isArchived: true)
        let paused = OrbitList(id: 3, name: "C", sortOrder: 2, nudgesPaused: true)
        let empty = OrbitList(id: 4, name: "D", sortOrder: 3)
        let plan = NudgePlan.requests(lists: [empty, paused, archived, on]) { $0 == 4 ? 0 : 1 }
        XCTAssertEqual(plan.map(\.identifier), ["nudge.1.2.10:00", "nudge.1.1.10:00"])
    }

    func testThePlanStopsAtTheSystemLimit() {
        let lists = (1 ... 20).map { OrbitList(id: Int64($0), name: "L\($0)", sortOrder: $0) }
        let plan = NudgePlan.requests(lists: lists) { _ in 1 }
        XCTAssertEqual(plan.count, NudgePlan.systemLimit)
        XCTAssertEqual(plan.first?.listId, 1)
    }
}
