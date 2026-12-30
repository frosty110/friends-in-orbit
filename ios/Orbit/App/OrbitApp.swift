import SwiftUI

/// The iPhone app's entry point. Screens arrive in reviewable steps (see
/// ios/README.md); this first step only proves the app builds against
/// OrbitCore and shows the theme.
@main
struct OrbitApp: App {
    var body: some Scene {
        WindowGroup {
            HomeView()
        }
    }
}
