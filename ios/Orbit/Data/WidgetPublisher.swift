import Foundation
import OrbitCore
import WidgetKit

/// Hands the widget what to draw (WIDGET-03, WIDGET-05, WIDGET-06).
///
/// The widget runs in its own process and cannot open Orbit's data file,
/// which is protected until the phone is unlocked. So after every change the
/// app writes a small snapshot (names and ids, no numbers) into the shared
/// App Group folder and asks WidgetKit to redraw. Writing only when the
/// snapshot changed keeps a burst of edits to one redraw, the job Android's
/// half-second debounce does.
final class WidgetPublisher {
    private var last: WidgetSnapshot?

    private var fileURL: URL? {
        FileManager.default
            .containerURL(forSecurityApplicationGroupIdentifier: WidgetSnapshot.appGroup)?
            .appendingPathComponent(WidgetSnapshot.fileName)
    }

    /// Throws when the write fails, so the caller can say so (Code 3). A
    /// build without the App Group (an unsigned simulator build) has no
    /// shared folder and no widget to feed, so there is nothing to write.
    func publish(_ snapshot: WidgetSnapshot) throws {
        guard snapshot != last, let fileURL else { return }
        // Readable after the first unlock, so the widget can draw on a
        // locked phone; the names on it are marked private, so iOS hides
        // them while it is locked.
        try snapshot.encoded().write(to: fileURL, options: [.atomic, .completeFileProtectionUntilFirstUserAuthentication])
        last = snapshot
        WidgetCenter.shared.reloadAllTimelines()
    }
}
