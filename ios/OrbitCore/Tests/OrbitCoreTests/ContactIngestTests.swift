import XCTest
@testable import OrbitCore

final class ContactIngestTests: XCTestCase {
    let us = PhoneNormalizer(region: "US")

    func testNormalizerMatchesTheCommonUSSpellings() {
        XCTAssertEqual(us.normalize("(555) 010-2030"), "+15550102030")
        XCTAssertEqual(us.normalize("1 555 010 2030"), "+15550102030")
        XCTAssertEqual(us.normalize("+1 555-010-2030"), "+15550102030")
        XCTAssertEqual(us.normalize("+44 20 7946 0000"), "+442079460000")
        XCTAssertEqual(us.normalize("  "), "")
        XCTAssertEqual(us.normalize(us.normalize("(555) 010-2030")), "+15550102030", "idempotent")
    }

    func testInsertsRefreshesAndOrphans() {
        var data = OrbitData()
        let first = ContactIngest.merge([
            ImportedContact(identifier: "a", displayName: "Ana", phoneNumbers: ["555-010-0001"]),
            ImportedContact(identifier: "b", displayName: "Ben", phoneNumbers: ["555-010-0002"]),
            ImportedContact(identifier: "c", displayName: "No number", phoneNumbers: []),
        ], into: &data, normalizer: us, now: T0)
        XCTAssertEqual(first, ContactIngest.Result(inserted: 2, refreshed: 0, orphaned: 0))

        // Ana renamed and found under a new identifier by her number; Ben gone.
        let second = ContactIngest.merge([
            ImportedContact(identifier: "a2", displayName: "Ana Lima", phoneNumbers: ["(555) 010-0001"]),
        ], into: &data, normalizer: us, now: T0)
        XCTAssertEqual(second, ContactIngest.Result(inserted: 0, refreshed: 1, orphaned: 1))
        XCTAssertEqual(data.contacts.map(\.displayName), ["Ana Lima", "Ben"])
        XCTAssertEqual(data.contacts.map(\.isOrphaned), [false, true])

        // Reading the same thing again changes nothing.
        let third = ContactIngest.merge([
            ImportedContact(identifier: "a2", displayName: "Ana Lima", phoneNumbers: ["(555) 010-0001"]),
        ], into: &data, normalizer: us, now: T0)
        XCTAssertEqual(third, ContactIngest.Result())
    }

    func testANewNumberUnderTheSameIdentifierReplacesTheOldOne() {
        var data = OrbitData()
        _ = ContactIngest.merge([ImportedContact(identifier: "a", displayName: "Ana", phoneNumbers: ["555-010-0001"])], into: &data, normalizer: us, now: T0)
        let r = ContactIngest.merge([ImportedContact(identifier: "a", displayName: "Ana", phoneNumbers: ["555-010-0002"])], into: &data, normalizer: us, now: T0)
        XCTAssertEqual(r, ContactIngest.Result(inserted: 0, refreshed: 1, orphaned: 0))
        XCTAssertEqual(data.contacts.count, 1)
        XCTAssertEqual(data.contacts[0].normalizedPhone, "+15550100002")
        XCTAssertEqual(data.contacts[0].phoneNumber, "555-010-0002")

        // Reading it again matches by the new number and changes nothing.
        XCTAssertEqual(ContactIngest.merge([ImportedContact(identifier: "a", displayName: "Ana", phoneNumbers: ["555-010-0002"])], into: &data, normalizer: us, now: T0), ContactIngest.Result())
    }

    /// Codex on PR 30: a number passing to another identity must not leave the
    /// old identifier pointing at the row, or the next person overwrites it.
    func testANumberThatMovesToSomeoneElseDoesNotSwallowTheNextPerson() {
        var data = OrbitData()
        _ = ContactIngest.merge([ImportedContact(identifier: "a", displayName: "Ana", phoneNumbers: ["555-010-0001"])], into: &data, normalizer: us, now: T0)
        let r = ContactIngest.merge([
            ImportedContact(identifier: "b", displayName: "Ben", phoneNumbers: ["555-010-0001"]),
            ImportedContact(identifier: "a", displayName: "Ana", phoneNumbers: ["555-010-0002"]),
        ], into: &data, normalizer: us, now: T0)
        XCTAssertEqual(r, ContactIngest.Result(inserted: 1, refreshed: 1, orphaned: 0))
        XCTAssertEqual(Set(data.contacts.map(\.displayName)), ["Ana", "Ben"])
        XCTAssertEqual(data.contacts.first { $0.displayName == "Ben" }?.normalizedPhone, "+15550100001")
        XCTAssertEqual(data.contacts.first { $0.displayName == "Ana" }?.normalizedPhone, "+15550100002")
    }
}
