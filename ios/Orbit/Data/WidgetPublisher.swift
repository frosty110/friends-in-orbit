import Foundation
import OrbitCore
import WidgetKit

/// Hands the widget what to draw (WIDGET-03, WIDGET-05, WIDGET-06).
///
/// The widget runs in its own process and cannot open Orbit's data file,
/// which is protected until the phone is unlocked. So after every change the
/// app writes a small timeline of snapshots (names and ids, no numbers)
/// into the shared App Group folder and asks WidgetKit to redraw. Writing only when the
/// snapshot changed keeps a burst of edits to one redraw, the job Android's
/// half-second debounce does.
final class WidgetPublisher {
    private var last: WidgetTimeline?

    /// A folder of its own, kept out of backups like Orbit's data file
    /// (`FilePersistence.standard()`): the snapshot holds names, and the
    /// local-only promise (privacy-and-lock) covers this copy too.
    private func fileURL() throws -> URL? {
        guard let group = FileManager.default.containerURL(forSecurityApplicationGroupIdentifier: WidgetSnapshot.appGroup) else { return nil }
        var folder = group.appendingPathComponent(WidgetSnapshot.folderName, isDirectory: true)
        try FileManager.default.createDirectory(at: folder, withIntermediateDirectories: true)
        var values = URLResourceValues()
        values.isExcludedFromBackup = true
        try folder.setResourceValues(values)
        return folder.appendingPathComponent(WidgetSnapshot.fileName)
    }

    /// Throws when the write fails, so the caller can say so (Code 3). A
    /// build without the App Group (an unsigned simulator build) has no
    /// shared folder and no widget to feed, so there is nothing to write.
    func publish(_ timeline: WidgetTimeline) throws {
        guard timeline != last, var fileURL = try fileURL() else { return }
        // Readable after the first unlock, so the widget can draw on a
        // locked phone; the names on it are marked private, so iOS hides
        // them while it is locked.
        try timeline.encoded().write(to: fileURL, options: [.atomic, .completeFileProtectionUntilFirstUserAuthentication])
        // An atomic write replaces the file, which drops its own flag, so
        // set it again; the folder's flag already covers it.
        var values = URLResourceValues()
        values.isExcludedFromBackup = true
        try fileURL.setResourceValues(values)
        last = timeline
        WidgetCenter.shared.reloadAllTimelines()
    }

    /// Hands the Laters tapped on the widget to `apply` (WIDGET-17) and
    /// takes out of the queue the ones it applied, coordinated with the
    /// widget, which adds to the same file. A request the widget adds while
    /// this runs stays for next time. Throws when `apply` does, leaving
    /// the queue as it was, so nothing tapped is lost.
    func takeLaters(_ apply: ([WidgetLaterQueue.Request]) throws -> Void) throws {
        guard let folder = try fileURL()?.deletingLastPathComponent() else { return }
        let url = folder.appendingPathComponent(WidgetLaterQueue.fileName)
        guard FileManager.default.fileExists(atPath: url.path) else { return }
        var coordinationError: NSError?
        var failure: Error?
        NSFileCoordinator().coordinate(writingItemAt: url, options: .forMerging, error: &coordinationError) { url in
            let queue = WidgetLaterQueue.decoded(try? Data(contentsOf: url))
            guard !queue.requests.isEmpty else { return }
            do {
                try apply(queue.requests)
                try WidgetLaterQueue().encoded().write(to: url, options: [.atomic, .completeFileProtectionUntilFirstUserAuthentication])
                last = nil // the timeline must be written again
            } catch {
                failure = error
            }
        }
        if let error = coordinationError ?? failure { throw error }
    }
}
