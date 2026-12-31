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
}
