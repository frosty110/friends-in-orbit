import SwiftUI

/// The iPhone app's entry point.
@main
struct OrbitApp: App {
    @State private var model = AppModel()
    @Environment(\.scenePhase) private var scenePhase

    var body: some Scene {
        WindowGroup {
            RootView()
                .environment(model)
                .onChange(of: scenePhase) { _, phase in
                    if phase == .active { model.didBecomeActive() }
                }
        }
    }
}

/// Navigation, the notice line and the "Did you reach them?" question, around Home.
struct RootView: View {
    @Environment(AppModel.self) private var model

    var body: some View {
        @Bindable var model = model
        NavigationStack {
            if let failure = model.loadFailure {
                MessageView(heading: "Something's off here.", message: failure)
            } else {
                HomeView()
            }
        }
        // Plain ink for system controls (toolbar items, links, menus), so the
        // accent is spent only where a screen asks for it (rules.md Design 5).
        .tint(OrbitTheme.Colors.foreground)
        .showsNotices()
        .confirmationDialog(
            confirmTitle,
            isPresented: Binding(
                get: { model.confirmingCall != nil },
                set: { if !$0 { model.postponeAnswer() } }
            ),
            titleVisibility: .visible
        ) {
            // The suggested answer goes first; the user still picks (CALL-10).
            if model.suggestedAnswer == .didNotConnect {
                Button("Didn't connect") { model.answer(.didNotConnect) }
                Button("Reached them") { model.answer(.reached) }
            } else {
                Button("Reached them") { model.answer(.reached) }
                Button("Didn't connect") { model.answer(.didNotConnect) }
            }
            Button("Not now", role: .cancel) { model.postponeAnswer() }
        }
    }

    private var confirmTitle: String {
        guard let pending = model.confirmingCall, let name = model.contact(pending.contactId)?.displayName else {
            return "Did you reach them?"
        }
        return "Did you reach \(name)?"
    }
}
