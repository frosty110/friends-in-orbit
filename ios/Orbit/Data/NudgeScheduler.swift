import Foundation
import OrbitCore
import UserNotifications

/// Hands the plan of repeating nudges to iOS (NOTIF-10 to NOTIF-13).
///
/// iOS runs nothing at the slot, so the nudge's words are fixed when it is
/// planned. They are the lock-screen sentence Android uses for every nudge's
/// public version (NOTIF-13): no person, no list name. Naming the next person
/// (NOTIF-14) would need the app to run at the slot, which iOS does not allow.
final class NudgeScheduler {
    static let prefix = "nudge."
    private let center = UNUserNotificationCenter.current()

    enum Permission { case allowed, denied, notAsked }

    func permission() async -> Permission {
        switch await center.notificationSettings().authorizationStatus {
        case .authorized, .provisional, .ephemeral: return .allowed
        case .denied: return .denied
        case .notDetermined: return .notAsked
        @unknown default: return .denied
        }
    }

    /// Asks once; no badge, so nothing puts a number on Orbit's icon (NOTIF-17).
    @discardableResult
    func requestPermission() async -> Bool {
        (try? await center.requestAuthorization(options: [.alert, .sound])) ?? false
    }

    /// Replaces every pending nudge with `requests`. Other notifications are
    /// left alone.
    func replace(with requests: [NudgeRequest]) async throws {
        let pending = await center.pendingNotificationRequests()
        let stale = pending.map(\.identifier).filter { $0.hasPrefix(Self.prefix) }
        center.removePendingNotificationRequests(withIdentifiers: stale)
        guard await permission() == .allowed else { return }
        for request in requests {
            let content = UNMutableNotificationContent()
            content.title = "Someone is ready when you are"
            content.body = "Want to call?"
            content.sound = .default
            content.threadIdentifier = "list.\(request.listId)"
            content.userInfo = ["listId": request.listId]
            var when = DateComponents()
            when.weekday = request.weekday
            when.hour = request.time.hour
            when.minute = request.time.minute
            let trigger = UNCalendarNotificationTrigger(dateMatching: when, repeats: true)
            try await center.add(UNNotificationRequest(identifier: request.identifier, content: content, trigger: trigger))
        }
    }
}
