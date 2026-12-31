import OrbitCore
import SwiftUI
import UIKit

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
                            Text(model.name(list))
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
                            Text(model.name(list))
                                .font(OrbitTheme.Typography.body)
                                .foregroundStyle(OrbitTheme.Colors.foregroundMuted)
                            Spacer()
                            Button("Restore") { model.restore(listId: list.id) }
                                .frame(minWidth: OrbitTheme.tapMinimum, minHeight: OrbitTheme.tapMinimum)
                                .accessibilityLabel("Restore \(model.name(list))")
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
                    // PRIV-03 covers text fields too: under the curtain the
                    // field gives way to the masked word, keeping the edit.
                    if model.curtain {
                        Text(AppModel.Names.list)
                            .font(OrbitTheme.Typography.body)
                            .frame(maxWidth: .infinity, alignment: .leading)
                    } else {
                        TextField("List name", text: $name)
                            .font(OrbitTheme.Typography.body)
                            .submitLabel(.done)
                            .onSubmit(save)
                    }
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
            if let list = model.list(listId) {
                NudgeSection(list: list)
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
        .navigationTitle(model.name(model.list(listId)))
        .navigationBarTitleDisplayMode(.inline)
        .onAppear { name = model.list(listId)?.name ?? "" }
        .confirmationDialog("Archive \(model.name(model.list(listId), or: "this list"))?", isPresented: $confirmingArchive, titleVisibility: .visible) {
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

/// "When to nudge" (LIST-25, NOTIF-10): Send nudges, the days, and the
/// times. Selected days use ink, never the accent (LIST-21).
private struct NudgeSection: View {
    @Environment(AppModel.self) private var model
    let list: OrbitList
    @State private var newTime = Calendar.current.date(bySettingHour: 18, minute: 0, second: 0, of: Date()) ?? Date()

    var body: some View {
        let schedule = list.nudgeSchedule
        Section {
            Toggle("Send nudges", isOn: Binding(
                get: { list.sendsNudges },
                set: { model.setSendsNudges(listId: list.id, $0) }
            ))
            .font(OrbitTheme.Typography.body)
            .tint(OrbitTheme.Colors.foreground)
            .frame(minHeight: OrbitTheme.tapMinimum)

            if list.sendsNudges {
                if model.nudgePermission == .denied {
                    Button("Notifications are off for Orbit. Open phone settings") {
                        if let url = URL(string: UIApplication.openSettingsURLString) { UIApplication.shared.open(url) }
                    }
                    .font(OrbitTheme.Typography.body)
                    .frame(minHeight: OrbitTheme.tapMinimum)
                }
                DayRow(selected: schedule.days) { days in
                    model.setNudgeSchedule(listId: list.id, NudgeSchedule(days: days, times: schedule.times))
                }
                ForEach(schedule.times, id: \.self) { time in
                    Text(Self.clock(time))
                        .font(OrbitTheme.Typography.body)
                        .frame(minHeight: OrbitTheme.tapMinimum)
                        .swipeActions {
                            Button("Remove", role: .destructive) {
                                model.setNudgeSchedule(listId: list.id, NudgeSchedule(days: schedule.days, times: schedule.times.filter { $0 != time }))
                            }
                            .tint(OrbitTheme.Colors.danger)
                        }
                }
                HStack {
                    DatePicker("New time", selection: $newTime, displayedComponents: .hourAndMinute)
                        .labelsHidden()
                    Spacer()
                    Button("Add time") {
                        let parts = Calendar.current.dateComponents([.hour, .minute], from: newTime)
                        guard let time = NudgeSchedule.Time(hour: parts.hour ?? 0, minute: parts.minute ?? 0),
                              !schedule.times.contains(time) else { return }
                        model.setNudgeSchedule(listId: list.id, NudgeSchedule(days: schedule.days, times: (schedule.times + [time]).sorted()))
                    }
                    .frame(minHeight: OrbitTheme.tapMinimum)
                }
            }
        } header: {
            Text("When to nudge")
        } footer: {
            Text(footer(schedule))
        }
    }

    private func footer(_ schedule: NudgeSchedule) -> String {
        guard list.sendsNudges else { return "Nudges are paused for this list." }
        if schedule.days.isEmpty || schedule.times.isEmpty { return "Pick a day and a time, or this list won't nudge." }
        return "A nudge says someone is ready when you are. It never names them on the lock screen."
    }

    static func clock(_ time: NudgeSchedule.Time) -> String {
        let date = Calendar.current.date(bySettingHour: time.hour, minute: time.minute, second: 0, of: Date()) ?? Date()
        return date.formatted(date: .omitted, time: .shortened)
    }
}

/// Seven day buttons, Monday first, each a 48pt target.
private struct DayRow: View {
    let selected: Set<NudgeSchedule.Day>
    let change: (Set<NudgeSchedule.Day>) -> Void

    private static let letters: [NudgeSchedule.Day: (short: String, full: String)] = [
        .MONDAY: ("M", "Monday"), .TUESDAY: ("T", "Tuesday"), .WEDNESDAY: ("W", "Wednesday"),
        .THURSDAY: ("T", "Thursday"), .FRIDAY: ("F", "Friday"), .SATURDAY: ("S", "Saturday"), .SUNDAY: ("S", "Sunday"),
    ]

    var body: some View {
        HStack(spacing: OrbitTheme.Spacing.s1) {
            ForEach(NudgeSchedule.Day.allCases, id: \.self) { day in
                let on = selected.contains(day)
                Button {
                    var days = selected
                    if on { days.remove(day) } else { days.insert(day) }
                    change(days)
                } label: {
                    Text(Self.letters[day]?.short ?? "")
                        .font(OrbitTheme.Typography.label)
                        .frame(maxWidth: .infinity, minHeight: OrbitTheme.tapMinimum)
                        .foregroundStyle(on ? OrbitTheme.Colors.background : OrbitTheme.Colors.foreground)
                        .background(on ? OrbitTheme.Colors.foreground : OrbitTheme.Colors.surfaceAlt, in: Circle())
                }
                .buttonStyle(.plain)
                .accessibilityLabel(Self.letters[day]?.full ?? "")
                .accessibilityAddTraits(on ? .isSelected : [])
            }
        }
    }
}
