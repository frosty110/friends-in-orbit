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
        let ids = try seed(["Ana", "Ben", "Cy", "Dee", "Eve"])
        let archived = try repo.createList(name: "Old", contactIds: [ids[0]])
        try repo.setArchived(archived.id, true)
        for i in 1 ..< 5 { _ = try repo.createList(name: "L\(i)", contactIds: [ids[i]]) }
        let people = repo.widgetSnapshot().people
        XCTAssertEqual(people.count, WidgetSnapshot.maxPeople)
        XCTAssertFalse(people.contains { $0.name == "Ana" })
    }

    func testTheSnapshotRoundTripsAndABadFileIsEmpty() throws {
        let snapshot = WidgetSnapshot(people: [WidgetPerson(contactId: 1, listId: 2, name: "Ana")])
        XCTAssertEqual(WidgetSnapshot.decoded(try snapshot.encoded()), snapshot)
        XCTAssertEqual(WidgetSnapshot.decoded(nil), .empty)
        XCTAssertEqual(WidgetSnapshot.decoded(Data("nope".utf8)), .empty)
    }
}
