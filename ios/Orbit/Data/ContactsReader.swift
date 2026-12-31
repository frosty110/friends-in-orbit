import Contacts
import OrbitCore

/// Reads the address book for `ContactIngest`. On-device only; nothing leaves
/// the phone. PII-free layer: no logging here (rules.md Code 4).
struct ContactsReader {
    enum Access: Equatable {
        case granted
        case denied
        case notDetermined
    }

    private let store = CNContactStore()

    var access: Access {
        switch CNContactStore.authorizationStatus(for: .contacts) {
        case .authorized: return .granted
        case .notDetermined: return .notDetermined
        default:
            // .denied, .restricted, and iOS 18's .limited, which still lets
            // the app read the contacts the user chose.
            if #available(iOS 18.0, *), CNContactStore.authorizationStatus(for: .contacts) == .limited {
                return .granted
            }
            return .denied
        }
    }

    /// Asks for access the first time; afterwards returns what the user chose.
    func requestAccess() async throws -> Bool {
        try await store.requestAccess(for: .contacts)
    }

    /// The address book's small photos for these people, by identifier
    /// (WIDGET-11's "photo, else the monogram"). People without one, or
    /// gone from the address book, are left out. One fetch for all of them.
    func thumbnails(for identifiers: [String]) throws -> [String: Data] {
        guard access == .granted, !identifiers.isEmpty else { return [:] }
        let keys = [CNContactThumbnailImageDataKey as CNKeyDescriptor]
        let found = try store.unifiedContacts(matching: CNContact.predicateForContacts(withIdentifiers: identifiers), keysToFetch: keys)
        var photos: [String: Data] = [:]
        for contact in found {
            if let data = contact.thumbnailImageData { photos[contact.identifier] = data }
        }
        return photos
    }

    /// Everyone with a phone number, as `ImportedContact`s.
    func readAll() throws -> [ImportedContact] {
        let keys: [CNKeyDescriptor] = [
            CNContactFormatter.descriptorForRequiredKeys(for: .fullName),
            CNContactPhoneNumbersKey as CNKeyDescriptor,
        ]
        let request = CNContactFetchRequest(keysToFetch: keys)
        request.sortOrder = .userDefault
        var people: [ImportedContact] = []
        try store.enumerateContacts(with: request) { contact, _ in
            let numbers = contact.phoneNumbers.map { $0.value.stringValue }
            guard !numbers.isEmpty else { return }
            let name = CNContactFormatter.string(from: contact, style: .fullName) ?? ""
            people.append(ImportedContact(identifier: contact.identifier, displayName: name, phoneNumbers: numbers))
        }
        return people
    }
}
