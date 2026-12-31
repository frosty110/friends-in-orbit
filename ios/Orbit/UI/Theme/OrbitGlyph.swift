import SwiftUI

/// The Orbit glyph: two rings round a dot, the shape of Android's launcher
/// icon, its themed monochrome layer and the nudge's status-bar icon
/// (`ic_notification.xml`, drawn on a 24-point grid: rings of radius 9 and
/// 5 with a 1.75 stroke, a dot of radius 1.75). The widget's empty and
/// "Choose a list" states show it (WIDGET-10, WIDGET-11, WIDGET-13).
/// Decorative: the words beside it say what it means.
struct OrbitGlyph: View {
    var size: CGFloat = 32
    var color: Color = OrbitTheme.Colors.foregroundSubtle

    var body: some View {
        let unit = size / 24
        ZStack {
            Circle().stroke(color, lineWidth: 1.75 * unit).frame(width: 18 * unit, height: 18 * unit)
            Circle().stroke(color, lineWidth: 1.75 * unit).frame(width: 10 * unit, height: 10 * unit)
            Circle().fill(color).frame(width: 3.5 * unit, height: 3.5 * unit)
        }
        .frame(width: size, height: size)
        .accessibilityHidden(true)
    }
}
