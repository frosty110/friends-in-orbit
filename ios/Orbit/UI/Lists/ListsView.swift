import OrbitCore
import SwiftUI

/// Lists: every list, a way to make one, and the archived ones to restore
/// (orbit-lists README, LIST-02, LIST-24).
struct ListsView: View {
    @Environment(AppModel.self) private var model
    @State private var creating = false

    var body: some View {
        List {
            Section {
                // LIST-23: a list opens its cards, everywhere. Its settings are
                // in the deck's menu, and on a long press here.
                ForEach(model.lists) { list in
                    NavigationLink(value: Route.list(list.id)) {
                        VStack(alignment: .leading, spacing: OrbitTheme.Spacing.s1) {
                            Text(list.name)
                                .font(OrbitTheme.Typography.body)
                                .foregroundStyle(OrbitTheme.Colors.foreground)
                            Text(summary(list))
                                .font(OrbitTheme.Typography.meta)
                                .foregroundStyle(OrbitTheme.Colors.foregroundMuted)
                        }
                        .frame(minHeight: OrbitTheme.tapMinimum)
                    }
                    .contextMenu {
                        NavigationLink("List settings", value: Route.listSettings(list.id))
                    }
                }
                Button("New list") { creating = true }
                    .font(OrbitTheme.Typography.body)
                    .frame(minHeight: OrbitTheme.tapMinimum)
            }
            if !model.archivedLists.isEmpty {
                Section("Archived") {
                    ForEach(model.archivedLists) { list in
                        HStack {
                            Text(list.name)
                                .font(OrbitTheme.Typography.body)
                                .foregroundStyle(OrbitTheme.Colors.foregroundMuted)
                            Spacer()
                            Button("Restore") { model.restore(listId: list.id) }
                                .frame(minWidth: OrbitTheme.tapMinimum, minHeight: OrbitTheme.tapMinimum)
                                .accessibilityLabel("Restore \(list.name)")
                        }
                    }
                }
            }
        }
        .listStyle(.insetGrouped)
        .scrollContentBackground(.hidden)
        .background(OrbitTheme.Colors.background.ignoresSafeArea())
        .navigationTitle("Lists")
        .navigationBarTitleDisplayMode(.inline)
        .sheet(isPresented: $creating) { NewListView() }
    }

    private func summary(_ list: OrbitList) -> String {
        let n = model.memberCount(listId: list.id)
        let people = n == 1 ? "1 person" : "\(n) people"
        guard let hours = model.everyHours(listId: list.id) else { return people }
        return "\(people), \(EveryLabel.text(hours: hours))"
    }
}

/// One list's settings: its name (LIST-26), how often (LIST-30), and Archive.
struct ListSettingsView: View {
    @Environment(AppModel.self) private var model
    @Environment(\.dismiss) private var dismiss
    let listId: Int64
    @State private var name = ""
    @State private var confirmingArchive = false

    /// The "How often" choices, in hours: a fixed set plus whatever the list
    /// runs on now, so the picker always shows the real rhythm.
    private static let presets = [24, 48, 72, 168, 336, 720, 2160]
    private var choices: [Int] {
        let current = model.everyHours(listId: listId)
        return Array(Set(Self.presets + (current.map { [$0] } ?? []))).sorted()
    }

    var body: some View {
        Form {
            Section("Name") {
                HStack {
                    TextField("List name", text: $name)
                        .font(OrbitTheme.Typography.body)
                        .submitLabel(.done)
                        .onSubmit(save)
                    if name.trimmingCharacters(in: .whitespacesAndNewlines) != (model.list(listId)?.name ?? "") {
                        Button("Save list name", action: save)
                            .frame(minHeight: OrbitTheme.tapMinimum)
                    }
                }
                .frame(minHeight: OrbitTheme.tapMinimum)
            }
            Section("How often") {
                Picker("Bring someone up", selection: howOften) {
                    ForEach(choices, id: \.self) { hours in
                        Text(EveryLabel.text(hours: hours).capitalizedFirst).tag(hours)
                    }
                }
                .pickerStyle(.inline)
                .labelsHidden()
            }
            Section {
                NavigationLink(value: Route.browse(listId)) {
                    Text("People on this list").font(OrbitTheme.Typography.body)
                }
                .frame(minHeight: OrbitTheme.tapMinimum)
                Button("Archive list", role: .destructive) { confirmingArchive = true }
                    .foregroundStyle(OrbitTheme.Colors.danger)
                    .frame(minHeight: OrbitTheme.tapMinimum)
            } footer: {
                Text("An archived list leaves your orbit. Restore it from Lists and everyone is still on it.")
            }
        }
        .scrollContentBackground(.hidden)
        .background(OrbitTheme.Colors.background.ignoresSafeArea())
        .navigationTitle(model.list(listId)?.name ?? "")
        .navigationBarTitleDisplayMode(.inline)
        .onAppear { name = model.list(listId)?.name ?? "" }
        .confirmationDialog("Archive \(model.list(listId)?.name ?? "this list")?", isPresented: $confirmingArchive, titleVisibility: .visible) {
            Button("Archive list", role: .destructive) {
                if model.archive(listId: listId) { dismiss() }
            }
        }
    }

    /// The picker shows the list's current rhythm; a choice saves at once.
    private var howOften: Binding<Int> {
        Binding(
            get: { model.everyHours(listId: listId) ?? 48 },
            set: { model.setHowOften(listId: listId, hours: $0) }
        )
    }

    private func save() {
        // A blank name keeps the old one (LIST-26).
        if name.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
            name = model.list(listId)?.name ?? ""
            return
        }
        model.rename(listId: listId, to: name)
    }
}
