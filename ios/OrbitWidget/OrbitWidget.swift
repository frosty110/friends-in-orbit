import OrbitCore
import SwiftUI
import WidgetKit

/// Orbit's home-screen widgets, the iPhone port of WIDGET-01 and WIDGET-02.
/// They only read the snapshot the app writes (WIDGET-03); they never open
/// Orbit's data file and never write.
@main
struct OrbitWidgets: WidgetBundle {
    var body: some Widget {
        NextCallWidget()
        CallSuggestionsWidget()
    }
}

struct SnapshotEntry: TimelineEntry {
    let date: Date
    let snapshot: WidgetSnapshot
}

/// Reads the app's timeline. The app asks for a redraw whenever it changes
/// (WIDGET-05) and rewrites it each time it comes to the front.
struct SnapshotProvider: TimelineProvider {
    static let sample = WidgetSnapshot(people: [
        WidgetPerson(contactId: 0, listId: 0, name: "Alex Rivera"),
        WidgetPerson(contactId: 0, listId: 0, name: "Sam Okafor"),
        WidgetPerson(contactId: 0, listId: 0, name: "Jo Lin"),
    ])

    func placeholder(in context: Context) -> SnapshotEntry {
        SnapshotEntry(date: Date(), snapshot: Self.sample)
    }

    func getSnapshot(in context: Context, completion: @escaping (SnapshotEntry) -> Void) {
        // The picker's preview shows a sample person (WIDGET-09).
        completion(SnapshotEntry(date: Date(), snapshot: context.isPreview ? Self.sample : Self.read()))
    }

    /// The app ranked ahead of time (WidgetTimeline), so each entry shows
    /// from its date; the past ones collapse into one shown now. Past the
    /// last entry nothing changes until the app writes again.
    func getTimeline(in context: Context, completion: @escaping (Timeline<SnapshotEntry>) -> Void) {
        let now = Date()
        let timeline = Self.readTimeline()
        var entries = [SnapshotEntry(date: now, snapshot: timeline.snapshot(at: now))]
        entries += timeline.entries.filter { $0.date > now }.map { SnapshotEntry(date: $0.date, snapshot: $0.snapshot) }
        completion(Timeline(entries: entries, policy: .never))
    }

    static func read() -> WidgetSnapshot { readTimeline().snapshot(at: Date()) }

    static func readTimeline() -> WidgetTimeline {
        let url = FileManager.default
            .containerURL(forSecurityApplicationGroupIdentifier: WidgetSnapshot.appGroup)?
            .appendingPathComponent(WidgetSnapshot.folderName, isDirectory: true)
            .appendingPathComponent(WidgetSnapshot.fileName)
        return WidgetTimeline.decoded(url.flatMap { try? Data(contentsOf: $0) })
    }
}

enum WidgetLinks {
    static func list(_ id: Int64) -> URL { URL(string: "orbit://list/\(id)")! }
    static func call(_ person: WidgetPerson) -> URL { URL(string: "orbit://call/\(person.contactId)?list=\(person.listId)")! }
}

// MARK: Next call (WIDGET-01)

struct NextCallWidget: Widget {
    var body: some WidgetConfiguration {
        StaticConfiguration(kind: "NextCall", provider: SnapshotProvider()) { entry in
            NextCallView(snapshot: entry.snapshot)
                .containerBackground(OrbitTheme.Colors.surface, for: .widget)
        }
        .configurationDisplayName("Next call")
        .description("The one person Orbit would suggest next.")
        .supportedFamilies([.systemSmall, .systemMedium])
    }
}

struct NextCallView: View {
    @Environment(\.widgetFamily) private var family
    let snapshot: WidgetSnapshot

    var body: some View {
        if let lead = snapshot.people.first {
            if family == .systemSmall {
                // A small widget is one tap target, so it cannot hold a Call
                // button of its own. Only Call dials (WIDGET-08), so the
                // whole widget opens the list's cards, one tap from Call.
                VStack(alignment: .leading, spacing: OrbitTheme.Spacing.s2) {
                    WidgetAvatar(name: lead.name, size: 40)
                    Spacer(minLength: 0)
                    UpNextLabel()
                    PersonName(name: lead.name, lines: 2)
                }
                .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .leading)
                .widgetURL(WidgetLinks.list(lead.listId))
            } else {
                HStack(spacing: OrbitTheme.Spacing.s4) {
                    // The face and the name are one link to the list's cards
                    // (WIDGET-08); only Call dials.
                    Link(destination: WidgetLinks.list(lead.listId)) {
                        HStack(spacing: OrbitTheme.Spacing.s4) {
                            WidgetAvatar(name: lead.name, size: 56)
                            VStack(alignment: .leading, spacing: OrbitTheme.Spacing.s2) {
                                UpNextLabel()
                                PersonName(name: lead.name, lines: 2)
                            }
                        }
                        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .leading)
                    }
                    CallLink(person: lead)
                }
            }
        } else {
            AllQuiet()
        }
    }
}

// MARK: Call suggestions (WIDGET-02)

struct CallSuggestionsWidget: Widget {
    var body: some WidgetConfiguration {
        StaticConfiguration(kind: "CallSuggestions", provider: SnapshotProvider()) { entry in
            CallSuggestionsView(snapshot: entry.snapshot)
                .containerBackground(OrbitTheme.Colors.surface, for: .widget)
        }
        .configurationDisplayName("Call suggestions")
        .description("Who's next, and up to two more from your other lists.")
        .supportedFamilies([.systemMedium, .systemLarge])
    }
}

struct CallSuggestionsView: View {
    @Environment(\.widgetFamily) private var family
    let snapshot: WidgetSnapshot

    var body: some View {
        if let lead = snapshot.people.first {
            if family == .systemMedium {
                medium(lead)
            } else {
                large(lead)
            }
        } else {
            AllQuiet()
        }
    }

    /// A medium widget is about 158 points tall, too short for three
    /// stacked 48-point rows, so the lead sits on the left with Call under
    /// the name and the others stack on the right (WIDGET-07).
    private func medium(_ lead: WidgetPerson) -> some View {
        HStack(alignment: .top, spacing: OrbitTheme.Spacing.s4) {
            VStack(alignment: .leading, spacing: OrbitTheme.Spacing.s2) {
                Link(destination: WidgetLinks.list(lead.listId)) {
                    VStack(alignment: .leading, spacing: OrbitTheme.Spacing.s1) {
                        UpNextLabel()
                        PersonName(name: lead.name, lines: 2)
                    }
                    .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
                }
                CallLink(person: lead)
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            if snapshot.people.count > 1 {
                VStack(alignment: .leading, spacing: 0) {
                    others
                    Spacer(minLength: 0)
                }
                .frame(maxWidth: .infinity, alignment: .leading)
            }
        }
    }

    /// The others open their list's cards, one tap from Call. One accent
    /// element per widget: the lead's Call (Design 5).
    private var others: some View {
        ForEach(Array(snapshot.people.dropFirst().enumerated()), id: \.offset) { _, person in
            Link(destination: WidgetLinks.list(person.listId)) {
                Text(person.name)
                    .font(OrbitTheme.Typography.body)
                    .foregroundStyle(OrbitTheme.Colors.foregroundSoft)
                    .lineLimit(1)
                    .privacySensitive()
                    .frame(maxWidth: .infinity, minHeight: OrbitTheme.tapMinimum, alignment: .leading)
            }
        }
    }

    private func large(_ lead: WidgetPerson) -> some View {
            VStack(alignment: .leading, spacing: OrbitTheme.Spacing.s3) {
                HStack(spacing: OrbitTheme.Spacing.s4) {
                    Link(destination: WidgetLinks.list(lead.listId)) {
                        VStack(alignment: .leading, spacing: OrbitTheme.Spacing.s1) {
                            UpNextLabel()
                            PersonName(name: lead.name, lines: 1)
                        }
                        .frame(maxWidth: .infinity, alignment: .leading)
                    }
                    CallLink(person: lead)
                }
                others
                Spacer(minLength: 0)
            }
    }
}

// MARK: Pieces

/// The app's avatar (WIDGET-11). Its letters are as private as the name, so
/// iOS hides them on a locked phone too.
struct WidgetAvatar: View {
    let name: String
    let size: CGFloat

    var body: some View {
        Avatar(name: name, size: size).privacySensitive()
    }
}

struct UpNextLabel: View {
    var body: some View {
        Text("Up next")
            .font(OrbitTheme.Typography.label)
            .foregroundStyle(OrbitTheme.Colors.foregroundMuted)
    }
}

/// A name is private: iOS hides it while the phone is locked (StandBy), the
/// place Android's per-widget "Show names and faces" protects.
struct PersonName: View {
    let name: String
    let lines: Int

    var body: some View {
        Text(name)
            .font(OrbitTheme.Typography.listTile)
            .foregroundStyle(OrbitTheme.Colors.foreground)
            .lineLimit(lines)
            .minimumScaleFactor(0.9)
            .privacySensitive()
    }
}

/// The lead's labelled Call, the widget's one accent element. It opens
/// Orbit, which dials and remembers the call (CALL-08).
struct CallLink: View {
    let person: WidgetPerson

    var body: some View {
        Link(destination: WidgetLinks.call(person)) {
            Label("Call", systemImage: "phone.fill")
                .font(OrbitTheme.Typography.body.weight(.semibold))
                .foregroundStyle(OrbitTheme.Colors.onAccent)
                .padding(.horizontal, OrbitTheme.Spacing.s4)
                .frame(minWidth: OrbitTheme.tapMinimum, minHeight: OrbitTheme.tapMinimum)
                .background(OrbitTheme.Colors.accent, in: Capsule())
        }
        .accessibilityLabel("Call \(person.name)")
    }
}

/// WIDGET-10: a lull, not a finish line. A tap opens Orbit.
struct AllQuiet: View {
    var body: some View {
        VStack(spacing: OrbitTheme.Spacing.s2) {
            Image(systemName: "circle.dashed")
                .font(OrbitTheme.Typography.title)
                .foregroundStyle(OrbitTheme.Colors.foregroundSubtle)
                .accessibilityHidden(true)
            Text("All quiet for now.")
                .font(OrbitTheme.Typography.body)
                .foregroundStyle(OrbitTheme.Colors.foregroundMuted)
                .multilineTextAlignment(.center)
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
    }
}
