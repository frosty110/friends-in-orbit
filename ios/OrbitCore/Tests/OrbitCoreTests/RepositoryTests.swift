import XCTest
@testable import OrbitCore

final class RepositoryTests: XCTestCase {
    var clock: TestClock!
    var store: InMemoryPersistence!
    var repo: OrbitRepository!

    override func setUpWithError() throws {
        clock = TestClock(T0)
        store = InMemoryPersistence()
        repo = try OrbitRepository(persistence: store, clock: clock, normalizer: PhoneNormalizer(region: "US"))
    }

    private func seed(_ names: [String]) throws -> [Int64] {
        try repo.importContacts(names.enumerated().map { i, n in
            ImportedContact(identifier: "id-\(i)", displayName: n, phoneNumbers: ["555-010-\(String(format: "%04d", i))"])
        })
        return repo.data.contacts.map(\.id)
    }

    /// Codex on PR 31: the list and its people are one save.
    func testAFailedSaveLeavesNoHalfMadeList() throws {
        let ids = try seed(["Ana", "Ben"])
        store.failNextSave = true
        XCTAssertThrowsError(try repo.createList(name: "Family", contactIds: ids))
        XCTAssertTrue(repo.lists.isEmpty)
        XCTAssertTrue(repo.data.memberships.isEmpty)
        let list = try repo.createList(name: "Family", contactIds: ids)
        XCTAssertEqual(repo.lists.map(\.id), [list.id])
        XCTAssertEqual(repo.memberCount(listId: list.id), 2)
    }

    /// Codex on PR 31: "Didn't connect" must not read as "Spoke today".
    func testAnAttemptIsNotWhenYouLastSpoke() throws {
        let id = try seed(["Ana"])[0]
        XCTAssertNil(repo.lastSpokeAt(contactId: id))
        _ = try repo.logManualCall(contactId: id, at: T0.addingTimeInterval(-hours(48)))
        _ = try repo.log(CallEventDraft(contactId: id, occurredAt: T0, durationSec: 0, direction: .outgoing, source: .attempt), clearingPending: false)
        XCTAssertEqual(repo.lastSpokeAt(contactId: id), T0.addingTimeInterval(-hours(48)))
    }

    /// Codex on PR 31 (P1): a new person is due at the sequencing clock, so
    /// sequencing and the due check must use the same instant.
    func testANewPersonIsDueAtTheInstantTheListWasSequenced() throws {
        let ids = try seed(["Ana"])
        let list = try repo.createList(name: "Family", contactIds: ids)
        let later = T0.addingTimeInterval(90)
        let head = try XCTUnwrap(repo.sequence(listId: list.id, at: later).first)
        XCTAssertTrue(head.isDue(at: later))
    }

    func testRenameKeepsTheOldNameWhenBlankAndWritesNothingWhenUnchanged() throws {
        let list = try repo.createList(name: "Family")
        XCTAssertThrowsError(try repo.renameList(list.id, to: "  ")) { XCTAssertEqual($0 as? OrbitError, .emptyListName) }
        store.failNextSave = true
        XCTAssertNoThrow(try repo.renameList(list.id, to: " Family "))
        store.failNextSave = false
        try repo.renameList(list.id, to: "Kin")
        XCTAssertEqual(repo.list(list.id)?.name, "Kin")
    }

    func testAnArchivedListIsOutOfYourOrbitAndRestoresWhole() throws {
        let ids = try seed(["Ana"])
        let list = try repo.createList(name: "Family", contactIds: ids)
        try repo.setArchived(list.id, true)
        XCTAssertTrue(repo.lists.isEmpty)
        XCTAssertTrue(repo.lists(containing: ids[0]).isEmpty)
        XCTAssertEqual(repo.archivedLists.map(\.id), [list.id])
        try repo.setArchived(list.id, false)
        XCTAssertEqual(repo.lists(containing: ids[0]).map(\.id), [list.id])
        XCTAssertEqual(repo.memberCount(listId: list.id), 1)
    }

    func testAllCallsAreNewestFirst() throws {
        let id = try seed(["Ana"])[0]
        _ = try repo.logManualCall(contactId: id, at: T0.addingTimeInterval(-hours(5)))
        _ = try repo.logManualCall(contactId: id, at: T0)
        XCTAssertEqual(repo.allCalls.map(\.occurredAt), [T0, T0.addingTimeInterval(-hours(5))])
    }

    func testCreatingAListNeedsAName() {
        XCTAssertThrowsError(try repo.createList(name: "   ")) { XCTAssertEqual($0 as? OrbitError, .emptyListName) }
        XCTAssertTrue(repo.lists.isEmpty)
    }

    func testColdStartPeopleComeUpInIdOrderAndAreDueNow() throws {
        let ids = try seed(["Ana", "Ben", "Cy"])
        let list = try repo.createList(name: "Family")
        try repo.add(contactIds: ids.reversed(), toList: list.id)
        let seq = repo.sequence(listId: list.id)
        XCTAssertEqual(seq.map(\.contact.displayName), ["Ana", "Ben", "Cy"])
        XCTAssertTrue(seq.allSatisfy { $0.isDue(at: T0) })
    }

    func testAddingSomeoneTwiceKeepsOneMembership() throws {
        let ids = try seed(["Ana"])
        let list = try repo.createList(name: "Family")
        try repo.add(contactIds: ids, toList: list.id)
        try repo.add(contactIds: ids, toList: list.id)
        XCTAssertEqual(repo.memberCount(listId: list.id), 1)
    }

    func testLaterMovesAPersonBehindTheOthersByADayOnASmallList() throws {
        let ids = try seed(["Ana", "Ben"])
        let list = try repo.createList(name: "Family")
        try repo.add(contactIds: ids, toList: list.id)
        try repo.later(contactId: ids[0], listId: list.id)
        let seq = repo.sequence(listId: list.id)
        XCTAssertEqual(seq.map(\.contact.displayName), ["Ben", "Ana"])
        XCTAssertEqual(seq[1].nextDueAt, T0.addingTimeInterval(24 * 3600))
        XCTAssertEqual(seq[1].membership.skipCount, 1)
    }

    func testSoonerNeverMovesBeforeNow() throws {
        let ids = try seed(["Ana"])
        let list = try repo.createList(name: "Family")
        try repo.add(contactIds: ids, toList: list.id)
        try repo.sooner(contactId: ids[0], listId: list.id)
        XCTAssertEqual(repo.sequence(listId: list.id)[0].nextDueAt, T0)
    }

    func testABigListMovesThreeDays() {
        XCTAssertEqual(Schedule.moveAmount(memberCount: 10), 24 * 3600)
        XCTAssertEqual(Schedule.moveAmount(memberCount: 11), 3 * 24 * 3600)
    }

    func testAConfirmedCallReschedulesEveryListAndClearsThePendingCall() throws {
        let ids = try seed(["Ana"])
        let family = try repo.createList(name: "Family")
        let weekly = try repo.createList(name: "Energize", template: .energize)
        try repo.add(contactIds: ids, toList: family.id)
        try repo.add(contactIds: ids, toList: weekly.id)
        try repo.later(contactId: ids[0], listId: family.id)

        try repo.startCall(contactId: ids[0])
        clock.advance(hours: 0.1)
        let policy = ConfirmOnReturnPolicy()
        let observation = CallObservation.ended(connected: true, connectedSeconds: 300)
        XCTAssertEqual(repo.returnAction(observation: observation, policy: policy), .ask(PendingCall(contactId: ids[0], startedAt: T0), suggested: .reached))

        let event = try repo.resolvePendingCall(answer: .reached, observation: observation, policy: policy)
        XCTAssertEqual(event.source, .callLog)
        XCTAssertNil(repo.data.pendingCall)

        let fam = repo.memberships(listId: family.id)[0]
        XCTAssertEqual(fam.nextDueAt, T0.addingTimeInterval(48 * 3600), "Keep in touch base cadence from the call")
        XCTAssertEqual(fam.skipCount, 0, "a call resets skips")
        XCTAssertEqual(repo.memberships(listId: weekly.id)[0].nextDueAt, T0.addingTimeInterval(24 * 3600))
        XCTAssertEqual(store.stored, repo.data, "saved")
    }

    func testDidNotConnectIsAnAttemptThreeDaysOut() throws {
        let ids = try seed(["Ana"])
        let list = try repo.createList(name: "Family")
        try repo.add(contactIds: ids, toList: list.id)
        try repo.startCall(contactId: ids[0])
        try repo.resolvePendingCall(answer: .didNotConnect, observation: nil, policy: ConfirmOnReturnPolicy())
        XCTAssertEqual(repo.memberships(listId: list.id)[0].nextDueAt, T0.addingTimeInterval(AttemptCooldown.duration))
    }

    func testManualCallsAreLogged() throws {
        let ids = try seed(["Ana"])
        let event = try repo.logManualCall(contactId: ids[0])
        XCTAssertEqual(event.source, .manual)
        XCTAssertEqual(repo.calls(contactId: ids[0]).count, 1)
    }

    func testLoggingAnOlderCallKeepsTheScheduleFromTheLatestOne() throws {
        let ids = try seed(["Ana"])
        let list = try repo.createList(name: "Family")
        try repo.add(contactIds: ids, toList: list.id)
        try repo.logManualCall(contactId: ids[0])
        let afterToday = repo.memberships(listId: list.id)[0].nextDueAt
        XCTAssertEqual(afterToday, T0.addingTimeInterval(48 * 3600))
        try repo.logManualCall(contactId: ids[0], at: T0.addingTimeInterval(-7 * 24 * 3600))
        XCTAssertEqual(repo.memberships(listId: list.id)[0].nextDueAt, afterToday)
        XCTAssertEqual(repo.calls(contactId: ids[0]).count, 2, "the older call is still history")
    }

    func testAFailedSaveThrowsAndChangesNothing() throws {
        let ids = try seed(["Ana"])
        let list = try repo.createList(name: "Family")
        try repo.add(contactIds: ids, toList: list.id)
        let before = repo.data
        store.failNextSave = true
        XCTAssertThrowsError(try repo.later(contactId: ids[0], listId: list.id))
        XCTAssertEqual(repo.data, before)
        XCTAssertEqual(store.stored, before)
    }

    func testMovingSomeoneNotOnTheListSaysSo() throws {
        let ids = try seed(["Ana"])
        let list = try repo.createList(name: "Family")
        XCTAssertThrowsError(try repo.later(contactId: ids[0], listId: list.id)) {
            XCTAssertEqual($0 as? OrbitError, .membershipMissing)
        }
    }

    func testIgnoredPausedAndArchivedPeopleAreLeftOut() throws {
        let ids = try seed(["Ana", "Ben", "Cy", "Dee"])
        let list = try repo.createList(name: "Family")
        try repo.add(contactIds: ids, toList: list.id)
        var data = repo.data
        data.contacts[0].isIgnored = true
        data.contacts[1].pausedUntil = T0.addingTimeInterval(3600)
        data.contacts[2].isArchived = true
        repo = try OrbitRepository(persistence: InMemoryPersistence(data), clock: clock)
        XCTAssertEqual(repo.sequence(listId: list.id).map(\.contact.displayName), ["Dee"])
    }

    func testHowOftenWritesKeepInTouchWithBothBounds() throws {
        let list = try repo.createList(name: "Late", template: .lateNight)
        try repo.setHowOften(listId: list.id, hours: 720)
        let stored = try XCTUnwrap(repo.list(list.id))
        XCTAssertEqual(stored.template, .keepInTouch)
        let params = try RuleParams.decode(json: try XCTUnwrap(stored.paramsOverrideJSON))
        XCTAssertEqual(params, .keepInTouch(RuleParams.KeepInTouch.defaults.withIntervalHours(720)))
    }

    func testFilePersistenceRoundTripsExactly() throws {
        let url = FileManager.default.temporaryDirectory.appendingPathComponent("orbit-\(UUID().uuidString).json")
        defer { try? FileManager.default.removeItem(at: url) }
        let file = FilePersistence(url: url)
        XCTAssertEqual(try file.load(), OrbitData(), "no file reads as empty")

        let fileRepo = try OrbitRepository(persistence: file, clock: TestClock(T0.addingTimeInterval(0.25)))
        try fileRepo.importContacts([ImportedContact(identifier: "a", displayName: "Ana", phoneNumbers: ["+44 20 7946 0000"])])
        try fileRepo.startCall(contactId: fileRepo.data.contacts[0].id)
        XCTAssertEqual(try file.load(), fileRepo.data)
    }
}
