import XCTest
@testable import OrbitCore

final class UndoTests: XCTestCase {
    var clock: TestClock!
    var store: InMemoryPersistence!
    var repo: OrbitRepository!

    override func setUpWithError() throws {
        clock = TestClock(T0)
        store = InMemoryPersistence()
        repo = try OrbitRepository(persistence: store, clock: clock, normalizer: PhoneNormalizer(region: "US"))
    }

    private func family() throws -> (contact: Int64, list: Int64) {
        try repo.importContacts([ImportedContact(identifier: "a", displayName: "Ana", phoneNumbers: ["555-010-0001"])])
        let id = repo.data.contacts[0].id
        let list = try repo.createList(name: "Family", contactIds: [id])
        return (id, list.id)
    }

    private func membership(_ ids: (contact: Int64, list: Int64)) -> Membership? {
        repo.data.memberships.first { $0.contactId == ids.contact && $0.listId == ids.list }
    }

    func testUndoBringsBackTheTimeAndTheSkip() throws {
        let ids = try family()
        let before = membership(ids)
        let move = try repo.later(contactId: ids.contact, listId: ids.list)
        XCTAssertEqual(membership(ids)?.skipCount, 1)
        XCTAssertTrue(try repo.undo(move))
        XCTAssertEqual(membership(ids), before)
    }

    func testUndoNeverOverwritesSomethingNewer() throws {
        let ids = try family()
        let first = try repo.later(contactId: ids.contact, listId: ids.list)
        clock.advance(hours: 1)
        try repo.sooner(contactId: ids.contact, listId: ids.list)
        let newer = membership(ids)
        XCTAssertFalse(try repo.undo(first))
        XCTAssertEqual(membership(ids), newer)
    }

    func testAFailedUndoChangesNothing() throws {
        let ids = try family()
        let move = try repo.later(contactId: ids.contact, listId: ids.list)
        store.failNextSave = true
        XCTAssertThrowsError(try repo.undo(move))
        XCTAssertEqual(membership(ids), move.after)
    }
}
