import XCTest
@testable import OrbitCore

final class AvatarTests: XCTestCase {
    func testInitialsTakeTheFirstTwoWords() {
        XCTAssertEqual(AvatarFace.initials("alex rivera"), "AR")
        XCTAssertEqual(AvatarFace.initials("  Kai  "), "K")
        XCTAssertEqual(AvatarFace.initials("Mary Ann Lee"), "MA")
        XCTAssertEqual(AvatarFace.initials("😀 Joy"), "😀J")
        XCTAssertEqual(AvatarFace.initials(""), "")
    }

    /// Values computed with Android's hash (Kotlin Int arithmetic), so both
    /// phones give a person the same colour, overflow included.
    func testThePaletteSlotMatchesAndroid() {
        XCTAssertEqual(AvatarFace.paletteIndex("Alex Rivera", count: 5), 0)
        XCTAssertEqual(AvatarFace.paletteIndex("Ana", count: 5), 2)
        XCTAssertEqual(AvatarFace.paletteIndex("Alexandria Montgomery-Smith", count: 5), 3)
        XCTAssertEqual(AvatarFace.paletteIndex("Bartholomew Featherstonehaugh", count: 5), 4)
        XCTAssertEqual(AvatarFace.paletteIndex("😀 Joy", count: 5), 1)
    }
}
