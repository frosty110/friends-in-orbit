import Foundation

/// A person's monogram and palette slot, a port of Android's `avatarInitials`
/// and `OrbitTones.indexForName`, so a person wears the same letters on the
/// same colour on both phones (WIDGET-11, DESIGN.md's Avatar).
public enum AvatarFace {
    /// Up to two letters: the first of each of the first two words. The first
    /// Unicode scalar, as Android takes the first code point, so a name that
    /// starts with an emoji draws the whole emoji, not half of one.
    public static func initials(_ name: String) -> String {
        name.split(separator: " ", omittingEmptySubsequences: true)
            .prefix(2)
            .compactMap { $0.unicodeScalars.first.map { String($0).uppercased() } }
            .joined()
    }

    /// Which of `count` palette entries a name gets: Java's string hash over
    /// 16-bit (UTF16) code units with 32-bit wraparound, as Android computes it, so the
    /// same name lands on the same colour.
    public static func paletteIndex(_ name: String, count: Int) -> Int {
        precondition(count > 0)
        var hash: Int32 = 0
        for unit in name.utf16 { hash = hash &* 31 &+ Int32(unit) }
        return Int(hash & Int32.max) % count
    }
}
