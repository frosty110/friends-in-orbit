import OrbitCore
import SwiftUI

/// A new list: a name, how it paces people, and who is on it.
struct NewListView: View {
    @Environment(AppModel.self) private var model
    @Environment(\.dismiss) private var dismiss
    @State private var name = ""
    @State private var template: RuleKind = .keepInTouch
    @State private var choosingPeople = false

    var body: some View {
        NavigationStack {
            Form {
                Section("Name") {
                    // Masked under the curtain once something is typed (PRIV-03).
                    if model.curtain && !name.isEmpty {
                        Text(AppModel.Names.list)
                            .font(OrbitTheme.Typography.body)
                            .frame(maxWidth: .infinity, minHeight: OrbitTheme.tapMinimum, alignment: .leading)
                    } else {
                        TextField("Family, old friends…", text: $name)
                            .font(OrbitTheme.Typography.body)
                            .frame(minHeight: OrbitTheme.tapMinimum)
                    }
                }
                Section("How it paces people") {
                    Picker("Rhythm", selection: $template) {
                        ForEach(RuleKind.allCases, id: \.self) { kind in
                            VStack(alignment: .leading) {
                                Text(kind.title).font(OrbitTheme.Typography.body)
                                Text(EveryLabel.text(hours: kind.defaultParams.baseIntervalHours).capitalizedFirst)
                                    .font(OrbitTheme.Typography.meta)
                                    .foregroundStyle(OrbitTheme.Colors.foregroundMuted)
                            }
                            .tag(kind)
                        }
                    }
                    .pickerStyle(.inline)
                    .labelsHidden()
                }
            }
            .navigationTitle("New list")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cancel") { dismiss() }
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Next") { choosingPeople = true }
                        .disabled(name.trimmingCharacters(in: .whitespaces).isEmpty)
                }
            }
            .navigationDestination(isPresented: $choosingPeople) {
                ContactPickerView(title: "Who's on it?", excludingListId: nil, embedded: true) { ids in
                    guard model.createList(name: name, template: template, contactIds: ids) != nil else { return false }
                    dismiss()
                    return true
                }
            }
        }
        .showsNotices()
    }
}

extension RuleKind {
    var title: String {
        switch self {
        case .keepInTouch: return "Keep in touch"
        case .lateNight: return "Late night"
        case .energize: return "Energize"
        }
    }
}

extension String {
    var capitalizedFirst: String { prefix(1).uppercased() + dropFirst() }
}

/// Pick people, with search. `excludingListId` hides people already on that list.
struct ContactPickerView: View {
    @Environment(AppModel.self) private var model
    @Environment(\.dismiss) private var dismiss
    let title: String
    let excludingListId: Int64?
    var embedded = false
    /// Saves the choice; returns whether it saved. On failure the picker
    /// stays open with the choice kept, so Try again is one tap.
    let done: ([Int64]) -> Bool

    @State private var query = ""
    @State private var chosen = Set<Int64>()

    var body: some View {
        if embedded {
            content
        } else {
            NavigationStack { content }
        }
    }

    private var content: some View {
        List(people) { contact in
            Button {
                if chosen.contains(contact.id) { chosen.remove(contact.id) } else { chosen.insert(contact.id) }
            } label: {
                HStack(spacing: OrbitTheme.Spacing.s3) {
                    PersonAvatar(contact: contact, size: 36)
                    Text(model.name(contact))
                        .font(OrbitTheme.Typography.body)
                        .foregroundStyle(OrbitTheme.Colors.foreground)
                    Spacer()
                    if chosen.contains(contact.id) {
                        Image(systemName: "checkmark")
                            .foregroundStyle(OrbitTheme.Colors.foreground)
                            .accessibilityHidden(true)
                    }
                }
                .frame(minHeight: OrbitTheme.tapMinimum)
            }
            .accessibilityAddTraits(chosen.contains(contact.id) ? .isSelected : [])
        }
        .searchable(text: model.masked($query), prompt: "Search people")
        .navigationTitle(title)
        .navigationBarTitleDisplayMode(.inline)
        .toolbar {
            if !embedded {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cancel") { dismiss() }
                }
            }
            ToolbarItem(placement: .confirmationAction) {
                Button(chosen.isEmpty ? "Done" : "Add \(chosen.count)") {
                    if done(Array(chosen)), !embedded { dismiss() }
                }
            }
        }
    }

    private var people: [Contact] {
        model.addableContacts.filter { contact in
            if let listId = excludingListId, model.isMember(contactId: contact.id, listId: listId) { return false }
            return query.isEmpty || contact.displayName.localizedCaseInsensitiveContains(query)
        }
    }
}
