import SwiftUI
import UIKit
import UserNotifications

/// The iPhone app's entry point.
@main
struct OrbitApp: App {
    @UIApplicationDelegateAdaptor(AppDelegate.self) private var appDelegate
    @State private var model = AppModel()
    @Environment(\.scenePhase) private var scenePhase

    var body: some Scene {
        WindowGroup {
            RootView()
                .environment(model)
                .onAppear { appDelegate.model = model }
                .onOpenURL { model.open($0) }
                .onChange(of: scenePhase) { _, phase in
                    // PRIV-03: down the moment Orbit stops being in front,
                    // before iOS takes the app switcher's picture.
                    model.setCurtain(phase != .active)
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
        NavigationStack(path: $model.path) {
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
        guard let pending = model.confirmingCall, let contact = model.contact(pending.contactId) else {
            return "Did you reach them?"
        }
        return "Did you reach \(model.name(contact))?"
    }
}

/// Receives a tapped nudge and opens its list (NOTIF-14's tap, without the
/// name iOS can't know at the slot).
@MainActor
final class AppDelegate: NSObject, UIApplicationDelegate, UNUserNotificationCenterDelegate {
    weak var model: AppModel? {
        didSet {
            // A nudge tapped at launch arrives before the model is set.
            if let listId = waitingListId, let model {
                waitingListId = nil
                model.openList(listId)
            }
        }
    }
    private var waitingListId: Int64?

    func application(_ application: UIApplication, didFinishLaunchingWithOptions launchOptions: [UIApplication.LaunchOptionsKey: Any]? = nil) -> Bool {
        UNUserNotificationCenter.current().delegate = self
        return true
    }

    /// A nudge that arrives while Orbit is open shows as usual.
    func userNotificationCenter(_ center: UNUserNotificationCenter, willPresent notification: UNNotification) async -> UNNotificationPresentationOptions {
        [.banner, .list, .sound]
    }

    func userNotificationCenter(_ center: UNUserNotificationCenter, didReceive response: UNNotificationResponse) async {
        guard let number = response.notification.request.content.userInfo["listId"] as? NSNumber else { return }
        let listId = number.int64Value
        if let model {
            model.openList(listId)
        } else {
            waitingListId = listId
        }
    }
}
