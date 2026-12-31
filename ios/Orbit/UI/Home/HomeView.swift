import OrbitCore
import SwiftUI
import UIKit

/// Home: one card per list, each naming who comes up next (home README).
/// First run walks through the two things Home needs: contacts, then a list.
struct HomeView: View {
    @Environment(AppModel.self) private var model
    @State private var creatingList = false

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: OrbitTheme.Spacing.s4) {
                if !model.hasContacts {
                    ContactsStep()
                } else if model.lists.isEmpty {
                    FirstListStep { creatingList = true }
                } else {
                    ForEach(model.lists) { list in
                        NavigationLink(value: Route.list(list.id)) {
                            ListCard(list: list)
                        }
                        .buttonStyle(.plain)
                    }
                    Button("New list") { creatingList = true }
                        .buttonStyle(QuietButtonStyle())
                }
            }
            .padding(OrbitTheme.Spacing.s5)
        }
        .background(OrbitTheme.Colors.background.ignoresSafeArea())
        .navigationTitle("Orbit")
        .toolbar {
            ToolbarItem(placement: .topBarLeading) {
                NavigationLink("Call history", value: Route.callHistory)
            }
            ToolbarItem(placement: .topBarTrailing) {
                Menu {
                    NavigationLink("Lists", value: Route.lists)
                    NavigationLink("Settings", value: Route.settings)
                } label: {
                    Label("More", systemImage: "ellipsis.circle")
                }
            }
        }
        .navigationDestination(for: Route.self) { route in
            switch route {
            case .list(let id): CardView(listId: id)
            case .browse(let id): BrowseView(listId: id)
            case .contact(let id): ContactDetailView(contactId: id)
            case .callHistory: CallHistoryView()
            case .lists: ListsView()
            case .listSettings(let id): ListSettingsView(listId: id)
            case .settings: SettingsView()
            case .week(let id): WeekView(listId: id)
            }
        }
        .sheet(isPresented: $creatingList) {
            NewListView()
        }
    }
}

/// One list on Home: its name, how many people, and who is next.
private struct ListCard: View {
    @Environment(AppModel.self) private var model
    let list: OrbitList

    var body: some View {
        // The strip's seven days end today, so read the clock each minute:
        // Home left open past midnight moves on with it.
        TimelineView(.everyMinute) { context in
            card(now: context.date)
        }
    }

    @ViewBuilder
    private func card(now: Date) -> some View {
        let sequence = model.sequence(listId: list.id, at: now)
        let next = sequence.first
        VStack(alignment: .leading, spacing: OrbitTheme.Spacing.s2) {
            HStack {
                Text(model.name(list))
                    .font(OrbitTheme.Typography.listTile)
                    .foregroundStyle(OrbitTheme.Colors.foreground)
                Spacer()
                Text(peopleCount(model.memberCount(listId: list.id)))
                    .font(OrbitTheme.Typography.meta)
                    .foregroundStyle(OrbitTheme.Colors.foregroundMuted)
            }
            if let next {
                Text(nextLine(next, now: now))
                    .font(OrbitTheme.Typography.body)
                    .foregroundStyle(OrbitTheme.Colors.foregroundSoft)
            } else {
                Text("No one is in this list yet.")
                    .font(OrbitTheme.Typography.body)
                    .foregroundStyle(OrbitTheme.Colors.foregroundMuted)
            }
            // The strip opens the Week screen, on this week (HOME-15).
            NavigationLink(value: Route.week(list.id)) {
                WeekRow(days: model.week(listId: list.id, today: now))
            }
            .buttonStyle(.plain)
            .accessibilityHint("See your week")
            .padding(.top, OrbitTheme.Spacing.s2)
        }
        .padding(OrbitTheme.Spacing.s5)
        .frame(maxWidth: .infinity, minHeight: OrbitTheme.tapMinimum, alignment: .leading)
        .background(OrbitTheme.Colors.surface, in: RoundedRectangle(cornerRadius: OrbitTheme.Radius.large))
        .contentShape(Rectangle())
        .accessibilityElement(children: .contain)
    }

    private func nextLine(_ next: SequencedContact, now: Date) -> String {
        if next.isDue(at: now) { return "Next: \(model.name(next.contact))" }
        return "\(model.name(next.contact)) comes up \(DueWording.when(next.nextDueAt, now: now))."
    }

    private func peopleCount(_ n: Int) -> String { n == 1 ? "1 person" : "\(n) people" }
}

/// First run, step one: read the address book.
private struct ContactsStep: View {
    @Environment(AppModel.self) private var model
    @State private var reading = false

    var body: some View {
        VStack(alignment: .leading, spacing: OrbitTheme.Spacing.s4) {
            Text("Start with your contacts")
                .font(OrbitTheme.Typography.title)
                .foregroundStyle(OrbitTheme.Colors.foreground)
                .accessibilityAddTraits(.isHeader)
            Text("Orbit reads the contacts on this phone so you can put people on lists. Nothing leaves your phone.")
                .font(OrbitTheme.Typography.body)
                .foregroundStyle(OrbitTheme.Colors.foregroundMuted)
                .fixedSize(horizontal: false, vertical: true)
            if model.contactsAccess == .denied {
                Text("Orbit can't see your contacts. You can allow it in Settings.")
                    .font(OrbitTheme.Typography.body)
                    .foregroundStyle(OrbitTheme.Colors.foreground)
                    .fixedSize(horizontal: false, vertical: true)
                Button("Open Settings") {
                    if let url = URL(string: UIApplication.openSettingsURLString) { UIApplication.shared.open(url) }
                }
                .buttonStyle(AccentButtonStyle())
            } else {
                Button(reading ? "Reading your contacts…" : "Read my contacts") {
                    reading = true
                    Task {
                        await model.readContacts()
                        reading = false
                    }
                }
                .buttonStyle(AccentButtonStyle())
                .disabled(reading)
            }
        }
    }
}

/// First run, step two: make a list.
private struct FirstListStep: View {
    let create: () -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: OrbitTheme.Spacing.s4) {
            Text("Make your first list")
                .font(OrbitTheme.Typography.title)
                .foregroundStyle(OrbitTheme.Colors.foreground)
                .accessibilityAddTraits(.isHeader)
            Text("A list is a few people you want to keep in touch with, like family or old friends. Orbit brings them up one at a time.")
                .font(OrbitTheme.Typography.body)
                .foregroundStyle(OrbitTheme.Colors.foregroundMuted)
                .fixedSize(horizontal: false, vertical: true)
            Button("Make a list", action: create)
                .buttonStyle(AccentButtonStyle())
        }
    }
}

/// "every day", "every 3 days", "every 2 weeks", in voice.md's plain words.
enum EveryLabel {
    static func text(hours: Int) -> String {
        let days = max(hours / 24, 1)
        if days == 1 { return "every day" }
        if days % 7 == 0 {
            let weeks = days / 7
            return weeks == 1 ? "every week" : "every \(weeks) weeks"
        }
        return "every \(days) days"
    }
}

/// The list's last seven days as rows, today last (HOME-15). Each call is a
/// segment in its direction's colour, as long as the call against the week's
/// busiest day. No counts: the rows show the balance (rules.md Design 9).
/// Android opens the Week screen from here (HOME-13); the iPhone app has no
/// Week screen yet, so the rows are not a tap target of their own.
private struct WeekRow: View {
    let days: [RhythmDay]

    private let segmentHeight: CGFloat = 12
    private let segmentLeast: Double = 8
    private let segmentGap: Double = 3

    var body: some View {
        let busiest = days.map(\.totalSeconds).max() ?? 0
        VStack(alignment: .leading, spacing: OrbitTheme.Spacing.s1) {
            HStack(spacing: OrbitTheme.Spacing.s3) {
                Label("See your week", systemImage: "chevron.right")
                    .labelStyle(TrailingIcon())
                    .font(OrbitTheme.Typography.label)
                    .foregroundStyle(OrbitTheme.Colors.foregroundMuted)
                Spacer()
                LegendKey(label: "You", color: OrbitTheme.Colors.outgoing)
                LegendKey(label: "Them", color: OrbitTheme.Colors.incoming)
            }
            .accessibilityHidden(true)
            Grid(alignment: .leading, horizontalSpacing: OrbitTheme.Spacing.s3, verticalSpacing: 2) {
                ForEach(Array(days.enumerated()), id: \.element.id) { index, day in
                    let isToday = index == days.count - 1
                    GridRow {
                        Text(isToday ? "Today" : day.start.formatted(.dateTime.weekday(.abbreviated).day()))
                            .font(OrbitTheme.Typography.labelWeight(isToday ? .semibold : .medium))
                            .foregroundStyle(isToday ? OrbitTheme.Colors.foreground : OrbitTheme.Colors.foregroundMuted)
                            .lineLimit(1)
                            .fixedSize()
                            .frame(minHeight: 24)
                            // One VoiceOver stop per day, named by the whole day;
                            // the track beside it says nothing more.
                            .accessibilityLabel(Rhythm.spokenDay(day))
                        DayTrack(day: day, busiest: busiest, height: segmentHeight, least: segmentLeast, gap: segmentGap)
                            .accessibilityHidden(true)
                    }
                }
            }
        }
    }
}

private struct DayTrack: View {
    let day: RhythmDay
    let busiest: Int
    let height: CGFloat
    let least: Double
    let gap: Double

    var body: some View {
        GeometryReader { geo in
            let segments = Rhythm.segments(
                seconds: day.calls.map(\.durationSec),
                busiest: busiest,
                width: Double(geo.size.width),
                gap: gap,
                least: least
            )
            ZStack(alignment: .leading) {
                Capsule().fill(OrbitTheme.Colors.line)
                ForEach(Array(zip(day.calls, segments)), id: \.0.id) { call, segment in
                    Capsule()
                        .fill(call.direction == .outgoing ? OrbitTheme.Colors.outgoing : OrbitTheme.Colors.incoming)
                        .frame(width: CGFloat(segment.width))
                        .offset(x: CGFloat(segment.start))
                }
            }
            .frame(height: height)
            .frame(maxHeight: .infinity)
        }
        .frame(height: height)
    }
}

private struct LegendKey: View {
    let label: String
    let color: Color

    var body: some View {
        HStack(spacing: OrbitTheme.Spacing.s1) {
            Capsule().fill(color).frame(width: 14, height: 6)
            Text(label)
                .font(OrbitTheme.Typography.label)
                .foregroundStyle(OrbitTheme.Colors.foregroundMuted)
        }
    }
}

/// Text, then its icon: "See your week ›".
private struct TrailingIcon: LabelStyle {
    func makeBody(configuration: Configuration) -> some View {
        HStack(spacing: OrbitTheme.Spacing.s1) {
            configuration.title
            configuration.icon.imageScale(.small)
        }
    }
}
