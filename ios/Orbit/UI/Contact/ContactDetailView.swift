import OrbitCore
import SwiftUI

/// Contact detail: who they are, the lists they're on, and every call with
/// them (contact-detail README). Call is the screen's one accent.
struct ContactDetailView: View {
    @Environment(AppModel.self) private var model
    let contactId: Int64

    var body: some View {
        if let contact = model.contact(contactId) {
            content(contact)
        } else {
            MessageView(heading: "This person isn't in Orbit anymore.", message: "They may have been removed from your contacts.")
        }
    }

    private func content(_ contact: Contact) -> some View {
        let onLists = model.lists(containing: contactId)
        let addable = model.lists.filter { list in !onLists.contains { $0.id == list.id } }
        let calls = model.calls(contactId: contactId)
        return List {
            Section {
                VStack(alignment: .leading, spacing: OrbitTheme.Spacing.s2) {
                    PersonAvatar(contact: contact, size: 72)
                    Text(model.name(contact))
                        .font(OrbitTheme.Typography.contactName)
                        .foregroundStyle(OrbitTheme.Colors.foreground)
                        .accessibilityAddTraits(.isHeader)
                    Text(contact.phoneNumber)
                        .font(OrbitTheme.Typography.meta)
                        .foregroundStyle(OrbitTheme.Colors.foregroundMuted)
                    if let last = model.lastSpokeAt(contactId: contactId) {
                        Text(DueWording.spoke(last, now: Date()))
                            .font(OrbitTheme.Typography.meta)
                            .foregroundStyle(OrbitTheme.Colors.foregroundMuted)
                    }
                }
                .padding(.vertical, OrbitTheme.Spacing.s2)
                Button("Call \(model.name(contact))") { model.call(contact) }
                    .buttonStyle(AccentButtonStyle())
                    .listRowSeparator(.hidden)
                Button("Log a connection") { model.logManualCall(contact) }
                    .buttonStyle(QuietButtonStyle())
                    .listRowSeparator(.hidden)
            }

            Section("On these lists") {
                if onLists.isEmpty {
                    Text("Not on any list.")
                        .font(OrbitTheme.Typography.body)
                        .foregroundStyle(OrbitTheme.Colors.foregroundMuted)
                }
                ForEach(onLists) { list in
                    NavigationLink(value: Route.list(list.id)) {
                        Text(model.name(list)).font(OrbitTheme.Typography.body)
                    }
                    .frame(minHeight: OrbitTheme.tapMinimum)
                    .swipeActions {
                        Button("Remove", role: .destructive) { model.remove(contactId: contactId, from: list.id) }
                            .tint(OrbitTheme.Colors.danger)
                    }
                }
                if !addable.isEmpty {
                    Menu("Add to lists") {
                        ForEach(addable) { list in
                            Button(model.name(list)) { model.add(contactIds: [contactId], to: list.id) }
                        }
                    }
                    .font(OrbitTheme.Typography.body)
                    .frame(minHeight: OrbitTheme.tapMinimum)
                }
            }

            Section("Calls") {
                if calls.isEmpty {
                    Text("When you and \(model.name(contact)) talk, the call shows up here.")
                        .font(OrbitTheme.Typography.body)
                        .foregroundStyle(OrbitTheme.Colors.foregroundMuted)
                }
                ForEach(calls) { call in
                    CallRow(call: call, name: nil)
                }
            }
        }
        .listStyle(.insetGrouped)
        .scrollContentBackground(.hidden)
        .background(OrbitTheme.Colors.background.ignoresSafeArea())
        .navigationTitle(model.name(contact))
        .navigationBarTitleDisplayMode(.inline)
    }
}
