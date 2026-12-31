import XCTest
@testable import OrbitCore

final class WidgetTests: XCTestCase {
    var clock: TestClock!
    var repo: OrbitRepository!

    override func setUpWithError() throws {
        clock = TestClock(T0)
        repo = try OrbitRepository(persistence: InMemoryPersistence(), clock: clock, normalizer: PhoneNormalizer(region: "US"))
    }

    private func seed(_ names: [String]) throws -> [Int64] {
        try repo.importContacts(names.enumerated().map { i, n in
            ImportedContact(identifier: "id-\(i)", displayName: n, phoneNumbers: ["555-010-\(String(format: "%04d", i))"])
        })
        return repo.data.contacts.map(\.id)
    }

    func testNoListsIsAnEmptyWidget() {
        XCTAssertEqual(repo.widgetSnapshot(), .empty)
    }

    func testTheLeadIsTheEarliestHeadAcrossLists() throws {
        let ids = try seed(["Ana", "Ben"])
        let family = try repo.createList(name: "Family", contactIds: [ids[0]])
        let friends = try repo.createList(name: "Friends", contactIds: [ids[1]])
        // Ana moves out, so Ben on Friends leads and Ana follows.
        try repo.later(contactId: ids[0], listId: family.id)
        let people = repo.widgetSnapshot().people
        XCTAssertEqual(people.map(\.name), ["Ben", "Ana"])
        XCTAssertEqual(people.map(\.listId), [friends.id, family.id])
    }

    func testOnePersonPerListAndNoOneTwice() throws {
        let ids = try seed(["Ana", "Ben"])
        let family = try repo.createList(name: "Family", contactIds: ids)
        _ = try repo.createList(name: "Friends", contactIds: [ids[0]])
        let people = repo.widgetSnapshot().people
        // Ana heads both lists: she shows once, with the first list's tap,
        // and Ben, second on Family, is not a head, so he does not show.
        XCTAssertEqual(people.map(\.name), ["Ana"])
        XCTAssertEqual(people.first?.listId, family.id)
    }

    func testArchivedListsAndTheLimitAreRespected() throws {
        let ids = try seed(["Ana", "Ben", "Cy", "Dee", "Eve", "Fay", "Gus", "Hal"])
        let archived = try repo.createList(name: "Old", contactIds: [ids[0]])
        try repo.setArchived(archived.id, true)
        for i in 1 ..< 8 { _ = try repo.createList(name: "L\(i)", contactIds: [ids[i]]) }
        let people = repo.widgetSnapshot().people
        XCTAssertEqual(people.count, WidgetSnapshot.keptPeople)
        XCTAssertFalse(people.contains { $0.name == "Ana" })
    }

    /// Codex on PR 34: the order turns with time alone, while Orbit is
    /// closed, so the timeline must already hold the turn.
    func testTheTimelineHoldsTheTurnWhenAStoredDueTimePasses() throws {
        let ids = try seed(["Ana", "Ben"])
        _ = try repo.createList(name: "Family", contactIds: [ids[0]])
        let friends = try repo.createList(name: "Friends", contactIds: [ids[1]])
        try repo.later(contactId: ids[1], listId: friends.id)
        let benDue = try XCTUnwrap(repo.data.memberships.first { $0.contactId == ids[1] }?.nextDueAt)

        let timeline = repo.widgetTimeline(from: T0)
        XCTAssertEqual(timeline.snapshot(at: T0).people.map(\.name), ["Ana", "Ben"])
        // Ana, never called, is due "now"; once Ben's due time passes, he leads.
        XCTAssertEqual(timeline.snapshot(at: benDue.addingTimeInterval(2)).people.map(\.name), ["Ben", "Ana"])
        // Only changes are kept.
        XCTAssertEqual(timeline.entries.count, 2)
        // Two writes in the same hour give the same timeline (no needless redraw).
        XCTAssertEqual(repo.widgetTimeline(from: T0).entries.map(\.snapshot), timeline.entries.map(\.snapshot))
    }

    func testTheTimelineHoldsAPauseEnding() throws {
        let ids = try seed(["Ana"])
        _ = try repo.createList(name: "Family", contactIds: ids)
        var data = repo.data
        data.contacts[0].pausedUntil = T0.addingTimeInterval(5 * 3600)
        repo = try OrbitRepository(persistence: InMemoryPersistence(data), clock: clock)
        let timeline = repo.widgetTimeline(from: T0)
        XCTAssertEqual(timeline.snapshot(at: T0), .empty)
        XCTAssertEqual(timeline.snapshot(at: T0.addingTimeInterval(5 * 3600)).people.map(\.name), ["Ana"])
    }

    func testTheSnapshotRoundTripsAndABadFileIsEmpty() throws {
        let snapshot = WidgetSnapshot(people: [WidgetPerson(contactId: 1, listId: 2, name: "Ana")])
        XCTAssertEqual(WidgetSnapshot.decoded(try snapshot.encoded()), snapshot)
        XCTAssertEqual(WidgetSnapshot.decoded(nil), .empty)
        XCTAssertEqual(WidgetSnapshot.decoded(Data("nope".utf8)), .empty)
        let timeline = WidgetTimeline(entries: [.init(date: T0, snapshot: snapshot)])
        XCTAssertEqual(WidgetTimeline.decoded(try timeline.encoded()), timeline)
        XCTAssertEqual(WidgetTimeline.decoded(nil), .empty)
        XCTAssertEqual(timeline.snapshot(at: T0.addingTimeInterval(-60)), snapshot)
    }

    // MARK: Widget settings and Later (WIDGET-13, WIDGET-17)

    func testAOneListWidgetShowsThatListsQueueAndAnArchivedListAsksForAnother() throws {
        let ids = try seed(["Ana", "Ben", "Cy"])
        let family = try repo.createList(name: "Family", contactIds: [ids[0], ids[1]])
        let friends = try repo.createList(name: "Friends", contactIds: [ids[2]])
        try repo.later(contactId: ids[0], listId: family.id)
        let timeline = repo.widgetTimeline(from: T0)
        XCTAssertEqual(timeline.lists.map(\.name), ["Family", "Friends"])
        XCTAssertEqual(timeline.snapshot(at: T0, listId: family.id)?.people.map(\.name), ["Ben", "Ana"])
        XCTAssertEqual(timeline.snapshot(at: T0, listId: friends.id)?.people.map(\.name), ["Cy"])

        try repo.setArchived(family.id, true)
        XCTAssertNil(repo.widgetTimeline(from: T0).snapshot(at: T0, listId: family.id))
        XCTAssertNil(repo.widgetTimeline(from: T0).snapshot(at: T0, listId: 999))
    }

    func testAWidgetLaterHidesThePersonForADay() {
        let queue = WidgetLaterQueue(requests: [.init(contactId: 1, listId: nil, tappedAt: T0)])
        XCTAssertEqual(queue.hidden(at: T0.addingTimeInterval(60)), [1])
        XCTAssertEqual(queue.hidden(at: T0.addingTimeInterval(25 * 3600)), [])
        // The widget needs an entry when the request stops hiding.
        XCTAssertEqual(queue.expiries(after: T0), [T0.addingTimeInterval(24 * 3600)])
        XCTAssertEqual(queue.expiries(after: T0.addingTimeInterval(25 * 3600)), [])
        XCTAssertEqual(WidgetLaterQueue.decoded(try? queue.encoded()), queue)
        XCTAssertEqual(WidgetLaterQueue.decoded(nil), WidgetLaterQueue())
    }

    func testTheAppAppliesWidgetLatersOnEveryListOrOne() throws {
        let ids = try seed(["Ana"])
        let family = try repo.createList(name: "Family", contactIds: ids)
        let friends = try repo.createList(name: "Friends", contactIds: ids)
        func due(_ listId: Int64) -> Date? { repo.data.memberships.first { $0.contactId == ids[0] && $0.listId == listId }?.nextDueAt }

        // An every-list widget moves her on both lists, as of the tap.
        XCTAssertEqual(try repo.applyWidgetLaters([.init(contactId: ids[0], listId: nil, tappedAt: T0)]), 2)
        XCTAssertEqual(due(family.id), T0.addingTimeInterval(24 * 3600))
        XCTAssertEqual(due(friends.id), T0.addingTimeInterval(24 * 3600))

        // A one-list widget moves her on that list only.
        let later = T0.addingTimeInterval(48 * 3600)
        XCTAssertEqual(try repo.applyWidgetLaters([.init(contactId: ids[0], listId: friends.id, tappedAt: later)]), 1)
        XCTAssertEqual(due(family.id), T0.addingTimeInterval(24 * 3600))
        XCTAssertEqual(due(friends.id), later.addingTimeInterval(24 * 3600))
    }

    func testAnEveryListLaterLetsTheNextPersonOnThatListStepUp() throws {
        let ids = try seed(["Ana", "Ben"])
        _ = try repo.createList(name: "Family", contactIds: ids)
        let timeline = repo.widgetTimeline(from: T0)
        // One list, so "Every list" holds only its head.
        XCTAssertEqual(timeline.snapshot(at: T0).people.map(\.name), ["Ana"])
        let laters = WidgetLaterQueue(requests: [.init(contactId: ids[0], listId: nil, tappedAt: T0)])
        XCTAssertEqual(timeline.people(at: T0.addingTimeInterval(60), listId: nil, laters: laters)?.map(\.name), ["Ben"])
        // Nothing pending: the app's own ranking, unchanged.
        XCTAssertEqual(timeline.people(at: T0, listId: nil, laters: WidgetLaterQueue())?.map(\.name), ["Ana"])
    }

    func testAOneListLaterHidesThePersonOnlyOnThatList() throws {
        let ids = try seed(["Ana", "Ben", "Cy"])
        let family = try repo.createList(name: "Family", contactIds: [ids[0], ids[1]])
        let friends = try repo.createList(name: "Friends", contactIds: [ids[0], ids[2]])
        let timeline = repo.widgetTimeline(from: T0)
        let laters = WidgetLaterQueue(requests: [.init(contactId: ids[0], listId: family.id, tappedAt: T0)])
        let soon = T0.addingTimeInterval(60)
        XCTAssertEqual(timeline.people(at: soon, listId: family.id, laters: laters)?.map(\.name), ["Ben"])
        // Orbit won't move her on Friends, so a Friends widget keeps her.
        XCTAssertEqual(timeline.people(at: soon, listId: friends.id, laters: laters)?.first?.name, "Ana")
        // "Every list": Family's next person steps up, and she still heads Friends.
        XCTAssertEqual(Set(timeline.people(at: soon, listId: nil, laters: laters)?.map(\.name) ?? []), ["Ana", "Ben"])
        XCTAssertNil(timeline.people(at: soon, listId: 999, laters: laters))
    }

    func testAStepUpTurnsTheOrderWhenTheirDueTimePasses() throws {
        // Codex on PR 36: Ana and Ben on Family, Cy never called on Friends.
        let ids = try seed(["Ana", "Ben", "Cy"])
        let family = try repo.createList(name: "Family", contactIds: [ids[0], ids[1]])
        _ = try repo.createList(name: "Friends", contactIds: [ids[2]])
        try repo.later(contactId: ids[1], listId: family.id)
        let benDue = try XCTUnwrap(repo.data.memberships.first { $0.contactId == ids[1] }?.nextDueAt)
        let timeline = repo.widgetTimeline(from: T0)
        let tapped = T0.addingTimeInterval(3600)
        let laters = WidgetLaterQueue(requests: [.init(contactId: ids[0], listId: nil, tappedAt: tapped)])
        // With Ana hidden, never-called Cy leads until Ben's due time passes.
        XCTAssertEqual(timeline.people(at: tapped, listId: nil, laters: laters)?.map(\.name), ["Cy", "Ben"])
        XCTAssertEqual(timeline.people(at: benDue.addingTimeInterval(1), listId: nil, laters: laters)?.map(\.name), ["Ben", "Cy"])
        // So the widget has an entry there.
        XCTAssertTrue(timeline.turns(after: tapped, until: tapped.addingTimeInterval(24 * 3600)).contains(benDue.addingTimeInterval(1)))
    }

    func testADoubleTapOrAReplayedQueueMovesThePersonOnce() throws {
        // Codex on PR 36.
        let ids = try seed(["Ana", "Ben"])
        let family = try repo.createList(name: "Family", contactIds: ids)
        func due() -> Date? { repo.data.memberships.first { $0.contactId == ids[0] && $0.listId == family.id }?.nextDueAt }

        // The widget refuses a second tap on someone it already hides.
        var queue = WidgetLaterQueue()
        XCTAssertTrue(queue.add(.init(contactId: ids[0], listId: family.id, tappedAt: T0)))
        XCTAssertFalse(queue.add(.init(contactId: ids[0], listId: family.id, tappedAt: T0.addingTimeInterval(1))))
        XCTAssertFalse(queue.add(.init(contactId: ids[0], listId: family.id, tappedAt: T0.addingTimeInterval(2))))
        // An every-list tap is not covered by a one-list one.
        XCTAssertTrue(queue.add(.init(contactId: ids[0], listId: nil, tappedAt: T0.addingTimeInterval(3))))

        // A race past that check still moves her once.
        let first = WidgetLaterQueue.Request(contactId: ids[0], listId: family.id, tappedAt: T0)
        let again = WidgetLaterQueue.Request(contactId: ids[0], listId: family.id, tappedAt: T0.addingTimeInterval(1))
        XCTAssertEqual(try repo.applyWidgetLaters([first, again]), 1)
        let moved = due()
        // The queue wasn't cleared and is read again: nothing moves twice.
        XCTAssertEqual(try repo.applyWidgetLaters([first, again]), 0)
        XCTAssertEqual(due(), moved)
        // A new tap a day on is a real Later.
        let next = WidgetLaterQueue.Request(contactId: ids[0], listId: family.id, tappedAt: T0.addingTimeInterval(25 * 3600))
        XCTAssertEqual(try repo.applyWidgetLaters([first, again, next]), 1)
    }

    func testATimelineFromBeforePerListQueuesStillDecodes() throws {
        let old = #"{"entries":[{"date":0,"snapshot":{"people":[{"contactId":1,"listId":2,"name":"Ana"}]}}]}"#
        let timeline = WidgetTimeline.decoded(Data(old.utf8))
        XCTAssertEqual(timeline.entries.first?.snapshot.people.map(\.name), ["Ana"])
        XCTAssertEqual(timeline.lists, [])
    }

    func testUndoOnTheWidgetTakesTheTapBackForTenSeconds() {
        var queue = WidgetLaterQueue()
        let tap = WidgetLaterQueue.Request(contactId: 1, listId: 7, tappedAt: T0)
        queue.add(tap)
        // Only the widget following that list offers it, and only for ten seconds.
        XCTAssertEqual(queue.undoable(at: T0.addingTimeInterval(5), listId: 7), tap)
        XCTAssertNil(queue.undoable(at: T0.addingTimeInterval(5), listId: nil))
        XCTAssertNil(queue.undoable(at: T0.addingTimeInterval(10), listId: 7))
        XCTAssertEqual(queue.undoEnds(after: T0), [T0.addingTimeInterval(10)])
        // The newest tap's button; an old one can't take a newer tap back.
        let newer = WidgetLaterQueue.Request(contactId: 2, listId: 7, tappedAt: T0.addingTimeInterval(3))
        queue.add(newer)
        XCTAssertEqual(queue.undoable(at: T0.addingTimeInterval(5), listId: 7), newer)
        // Undo writes nothing to Orbit: the tap leaves the queue, and the
        // person shows again at once. A second Undo tap does nothing.
        XCTAssertTrue(queue.remove(newer.id))
        XCTAssertFalse(queue.remove(newer.id))
        XCTAssertEqual(queue.hidden(at: T0.addingTimeInterval(5)), [1])
    }
}
