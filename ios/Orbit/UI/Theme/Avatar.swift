import OrbitCore
import SwiftUI

/// The one avatar for a person, everywhere they appear: their initials on a
/// colour picked from their name, always a circle (DESIGN.md's Avatar,
/// WIDGET-11). Decorative: the name is always written beside it, so
/// VoiceOver skips it. The letters are sized from the circle, not Dynamic
/// Type, so they stay inside it at any text size (a monogram, not reading
/// text). Address-book photos are not drawn yet.
struct Avatar: View {
    let name: String
    var size: CGFloat = 44

    /// Warm's five personality hues (Android's `warmTriples`: background,
    /// letters), the same in light and dark, as on Android.
    static let palette: [(background: Color, letters: Color)] = [
        (hex(0xEDD6CE), hex(0x9B4A32)), // terracotta
        (hex(0xD8E3D6), hex(0x4E6A4B)), // sage
        (hex(0xF2E2BF), hex(0x8B6821)), // amber
        (hex(0xF5E0DC), hex(0xA04838)), // brick
        (hex(0xF2ECE2), hex(0x6B6560)), // stone
    ]

    var body: some View {
        let tone = Self.palette[AvatarFace.paletteIndex(name, count: Self.palette.count)]
        Text(AvatarFace.initials(name))
            // Android's INITIALS_SCALE: the monogram is 0.36 of the circle.
            .font(.system(size: size * 0.36, weight: .semibold))
            .foregroundStyle(tone.letters)
            .lineLimit(1)
            .frame(width: size, height: size)
            .background(tone.background, in: Circle())
            .accessibilityHidden(true)
    }

    private static func hex(_ value: UInt32) -> Color {
        Color(red: Double((value >> 16) & 0xFF) / 255, green: Double((value >> 8) & 0xFF) / 255, blue: Double(value & 0xFF) / 255)
    }
}
