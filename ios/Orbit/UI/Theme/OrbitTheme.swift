import SwiftUI
import UIKit

/// The iPhone theme, read by every screen (rules.md Design 1: tokens only).
/// Values are copied from design/colors_and_type.css, the source both apps'
/// themes follow; when the CSS changes, this file and Android's ui/theme
/// change with it, in one commit.
enum OrbitTheme {
    enum Colors {
        static let background = dynamic(light: 0xFAF6F0, dark: 0x1F1C1A)      // --bg
        static let backgroundSubtle = dynamic(light: 0xF2ECE2, dark: 0x25211F) // --bg-subtle
        static let surface = dynamic(light: 0xFFFFFF, dark: 0x2B2724)          // --surface
        static let surfaceAlt = dynamic(light: 0xF2ECE2, dark: 0x35302C)       // --surface-alt
        static let foreground = dynamic(light: 0x211E1C, dark: 0xF0EBE4)       // --fg
        static let foregroundSoft = dynamic(light: 0x3A3531, dark: 0xDDD5CC)   // --fg-soft
        static let foregroundMuted = dynamic(light: 0x6B6560, dark: 0xC9C2B9)  // --fg-muted
        static let foregroundSubtle = dynamic(light: 0x716A63, dark: 0x9D978F) // --fg-subtle
        static let line = dynamic(light: 0xE5DDD1, dark: 0x3D3631)             // --line
        static let accent = dynamic(light: 0xB85338, dark: 0xD87560)           // --accent
        static let accentPressed = dynamic(light: 0x90412C, dark: 0xD3654D)    // --accent-press
        static let accentTint = dynamic(light: 0xEDD6CE, dark: 0x4A2D24)       // --accent-tint
        static let onAccent = dynamic(light: 0xFFFFFF, dark: 0x211E1C)         // --accent-fg
        static let positive = dynamic(light: 0x87A383, dark: 0x87A383)         // --positive (fills only)
        static let positiveText = dynamic(light: 0x5D7859, dark: 0x87A383)     // --positive-text
        static let danger = dynamic(light: 0x8E5141, dark: 0xD9836F)           // --danger
        static let outgoing = dynamic(light: 0xBE185D, dark: 0xEC4899)         // --direction-outgoing
        static let incoming = dynamic(light: 0x0D9488, dark: 0x5EEAD4)         // --direction-incoming
    }

    /// --space-1 to --space-10, in points.
    enum Spacing {
        static let s1: CGFloat = 4
        static let s2: CGFloat = 8
        static let s3: CGFloat = 12
        static let s4: CGFloat = 16
        static let s5: CGFloat = 20
        static let s6: CGFloat = 24
        static let s7: CGFloat = 32
        static let s8: CGFloat = 40
        static let s9: CGFloat = 56
        static let s10: CGFloat = 72
    }

    enum Radius {
        static let small: CGFloat = 8    // --radius-sm
        static let medium: CGFloat = 12  // --radius-md, buttons
        static let large: CGFloat = 16   // --radius-lg, cards
        static let extraLarge: CGFloat = 24 // --radius-xl, the contact card
    }

    /// rules.md Design 3: 48 points, above Apple's 44.
    static let tapMinimum: CGFloat = 48

    /// Type sizes from the CSS, each scaled with Dynamic Type relative to the
    /// text style it sits nearest (rules.md Design 2: body never below 16).
    enum Typography {
        static let hero = scaled(32, .semibold, relativeTo: .largeTitle)
        static let contactName = scaled(28, .semibold, relativeTo: .largeTitle) // --fs-contact-name, the card face
        static let title = scaled(24, .semibold, relativeTo: .title2)
        static let listTile = scaled(17, .medium, relativeTo: .headline)
        static let body = scaled(16, .regular, relativeTo: .body)
        static let meta = scaled(14, .regular, relativeTo: .subheadline)
        static let label = scaled(13, .medium, relativeTo: .footnote)
        static let micro = scaled(12, .regular, relativeTo: .caption)

        /// The label and body sizes in another of Inter's weights (today's
        /// row, a button's title). Use these, not `.weight(_:)`, which can't
        /// pick a static face.
        static func labelWeight(_ weight: Font.Weight) -> Font { scaled(13, weight, relativeTo: .footnote) }
        static func bodyWeight(_ weight: Font.Weight) -> Font { scaled(16, weight, relativeTo: .body) }

        /// Inter by its face's PostScript name, one file per weight (the
        /// bundled static faces; a weight modifier on the family can fall
        /// back to the system font). Scales with Dynamic Type.
        private static func scaled(_ size: CGFloat, _ weight: Font.Weight, relativeTo style: Font.TextStyle) -> Font {
            Font.custom(face(weight), size: size, relativeTo: style)
        }

        static func face(_ weight: Font.Weight) -> String {
            switch weight {
            case .bold, .heavy, .black: return "Inter-Bold"
            case .semibold: return "Inter-SemiBold"
            case .medium: return "Inter-Medium"
            default: return "Inter-Regular"
            }
        }
    }

    /// --dur-base and --dur-slow (rules.md Design 8: motion stays calm).
    enum Motion {
        static let base = Animation.timingCurve(0.22, 1, 0.36, 1, duration: 0.25)
        static let slow = Animation.timingCurve(0.22, 1, 0.36, 1, duration: 0.35)
    }

    private static func dynamic(light: UInt32, dark: UInt32) -> Color {
        Color(UIColor { traits in
            UIColor(rgb: traits.userInterfaceStyle == .dark ? dark : light)
        })
    }
}

private extension UIColor {
    convenience init(rgb: UInt32) {
        self.init(
            red: CGFloat((rgb >> 16) & 0xFF) / 255,
            green: CGFloat((rgb >> 8) & 0xFF) / 255,
            blue: CGFloat(rgb & 0xFF) / 255,
            alpha: 1
        )
    }
}
