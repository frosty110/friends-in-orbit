import Foundation

/// A person as the address book gives them, before Orbit knows them.
public struct ImportedContact: Equatable, Sendable {
    public let identifier: String
    public let displayName: String
    public let phoneNumbers: [String]

    public init(identifier: String, displayName: String, phoneNumbers: [String]) {
        self.identifier = identifier
        self.displayName = displayName
        self.phoneNumbers = phoneNumbers
    }
}

/// Merges an address-book read into Orbit's contacts, a port of the idea in
/// Android's `IngestPhoneContactsUseCase`: insert new people, refresh the
/// names of people Orbit knows, and mark people who left the address book as
/// orphaned rather than deleting them, so their history, lists and notes stay.
/// Matching is by normalized phone number, then by the address-book
/// identifier, so a new phone keeps everyone's history.
public enum ContactIngest {
    public struct Result: Equatable, Sendable {
        public var inserted = 0
        public var refreshed = 0
        public var orphaned = 0
    }

    public static func merge(
        _ imported: [ImportedContact],
        into data: inout OrbitData,
        normalizer: PhoneNormalizer,
        now: Date
    ) -> Result {
        var result = Result()
        var indexByPhone: [String: Int] = [:]
        var indexByIdentifier: [String: Int] = [:]
        for (i, c) in data.contacts.enumerated() {
            indexByPhone[c.normalizedPhone] = i
            if let id = c.phoneContactIdentifier { indexByIdentifier[id] = i }
        }

        var seen = Set<Int>()
        for person in imported {
            // One Orbit contact per person: their first number that normalizes
            // to something. A person with no usable number cannot be called.
            guard let raw = person.phoneNumbers.first(where: { !normalizer.normalize($0).isEmpty }) else { continue }
            let normalized = normalizer.normalize(raw)
            let name = person.displayName.trimmingCharacters(in: .whitespacesAndNewlines)

            if let i = indexByPhone[normalized] ?? indexByIdentifier[person.identifier] {
                seen.insert(i)
                var c = data.contacts[i]
                let before = c
                if !name.isEmpty { c.displayName = name }
                // Matched by identifier with a new number: the person changed
                // their number. The model keeps one number, so take the new one,
                // unless another Orbit contact already has it.
                if c.normalizedPhone != normalized, indexByPhone[normalized] == nil {
                    indexByPhone[c.normalizedPhone] = nil
                    c.phoneNumber = raw
                    c.normalizedPhone = normalized
                    indexByPhone[normalized] = i
                }
                // A phone match can move the row to another address-book
                // identity. Keep the identifier index in step, or a later
                // person with the old identifier would land on this row too.
                if c.phoneContactIdentifier != person.identifier {
                    if let old = c.phoneContactIdentifier, indexByIdentifier[old] == i {
                        indexByIdentifier[old] = nil
                    }
                    indexByIdentifier[person.identifier] = i
                }
                c.phoneContactIdentifier = person.identifier
                c.isOrphaned = false
                if c != before {
                    data.contacts[i] = c
                    result.refreshed += 1
                }
            } else {
                let contact = Contact(
                    id: data.takeId(),
                    phoneContactIdentifier: person.identifier,
                    phoneNumber: raw,
                    normalizedPhone: normalized,
                    displayName: name.isEmpty ? raw : name,
                    firstSeenAt: now
                )
                data.contacts.append(contact)
                let i = data.contacts.count - 1
                indexByPhone[normalized] = i
                indexByIdentifier[person.identifier] = i
                seen.insert(i)
                result.inserted += 1
            }
        }

        for i in data.contacts.indices where !seen.contains(i) {
            if data.contacts[i].phoneContactIdentifier != nil, !data.contacts[i].isOrphaned {
                data.contacts[i].isOrphaned = true
                result.orphaned += 1
            }
        }
        return result
    }
}
