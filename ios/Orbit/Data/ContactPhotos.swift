import Observation
import OrbitCore
import UIKit

/// Address-book photos for avatars, read once per person per launch and
/// kept in memory only. Reading happens off the main thread; a view asks
/// for a person's photo in its `.task` and draws the monogram until (or
/// unless) one arrives. PII-free layer: no logging (rules.md Code 4).
@MainActor
@Observable
final class ContactPhotos {
    /// nil inside means "looked, there is none".
    private var cache: [String: UIImage?] = [:]
    private var loading: Set<String> = []

    func photo(for contact: Contact) -> UIImage? {
        guard let id = contact.phoneContactIdentifier else { return nil }
        return cache[id] ?? nil
    }

    func load(for contact: Contact) async {
        guard let id = contact.phoneContactIdentifier, cache[id] == nil, loading.insert(id).inserted else { return }
        let data = await Task.detached(priority: .utility) {
            try? ContactsReader().thumbnails(for: [id])[id]
        }.value
        loading.remove(id)
        cache[id] = .some(data.flatMap(UIImage.init(data:)))
    }
}
