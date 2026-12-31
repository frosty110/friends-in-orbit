import AppIntents
import UIKit
import OrbitCore
import SwiftUI
import WidgetKit

/// Orbit's home-screen widgets, the iPhone port of WIDGET-01 and WIDGET-02.
/// They read the timeline the app writes (WIDGET-03) and never open Orbit's
/// data file. Their one write is Later (WIDGET-17), which goes into a queue
/// in the App Group folder for the app to apply.
@main
struct OrbitWidgets: WidgetBundle {
    var body: some Widget {
        NextCallWidget()
        CallSuggestionsWidget()
    }
}

// MARK: Files in the App Group folder

enum WidgetFiles {
    static var folder: URL? {
        FileManager.default
            .containerURL(forSecurityApplicationGroupIdentifier: WidgetSnapshot.appGroup)?
            .appendingPathComponent(WidgetSnapshot.folderName, isDirectory: true)
    }

    static func readTimeline() -> WidgetTimeline {
        WidgetTimeline.decoded(folder.flatMap { try? Data(contentsOf: $0.appendingPathComponent(WidgetSnapshot.fileName)) })
    }

    /// A person's address-book photo, written by the app (WIDGET-11).
    static func photo(_ contactId: Int64) -> UIImage? {
        guard let url = folder?
            .appendingPathComponent(WidgetSnapshot.photosFolderName, isDirectory: true)
            .appendingPathComponent(WidgetSnapshot.photoFileName(contactId)) else { return nil }
        return UIImage(contentsOfFile: url.path)
    }

    static func readLaters() -> WidgetLaterQueue {
        WidgetLaterQueue.decoded(folder.flatMap { try? Data(contentsOf: $0.appendingPathComponent(WidgetLaterQueue.fileName)) })
    }

    /// Adds a Later to the queue, coordinated with the app, which takes
    /// requests out of the same file when it applies them.
    static func appendLater(_ request: WidgetLaterQueue.Request) throws {
        try changeLaters { queue in queue.add(request) }
    }

    /// Takes a pending Later back out (WIDGET-18).
    static func removeLater(_ id: UUID) throws {
        try changeLaters { queue in queue.remove(id) }
    }

    /// Reads, changes and writes the queue under one coordinated write, so
    /// the app's `takeLaters` never interleaves. Writes only when `change`
    /// says it changed something.
    private static func changeLaters(_ change: (inout WidgetLaterQueue) -> Bool) throws {
        guard let folder else { throw CocoaError(.fileNoSuchFile) }
        try FileManager.default.createDirectory(at: folder, withIntermediateDirectories: true)
        let url = folder.appendingPathComponent(WidgetLaterQueue.fileName)
        var coordinationError: NSError?
        var writeError: Error?
        NSFileCoordinator().coordinate(writingItemAt: url, options: .forMerging, error: &coordinationError) { url in
            var queue = WidgetLaterQueue.decoded(try? Data(contentsOf: url))
            // A double tap (already queued) or a second Undo: nothing to write.
            guard change(&queue) else { return }
            do {
                try queue.encoded().write(to: url, options: [.atomic, .completeFileProtectionUntilFirstUserAuthentication])
                var values = URLResourceValues()
                values.isExcludedFromBackup = true
                var target = url
                try target.setResourceValues(values)
            } catch {
                writeError = error
            }
        }
        if let error = coordinationError ?? writeError { throw error }
    }
}

// MARK: Widget settings (WIDGET-12 to WIDGET-16)

/// A list a widget can follow, or "Every list".
struct ListEntity: AppEntity {
    static let everyListId = "all"
    static var typeDisplayRepresentation: TypeDisplayRepresentation = "List"
    static var defaultQuery = ListQuery()

    let id: String
    let name: String

    var displayRepresentation: DisplayRepresentation { DisplayRepresentation(title: "\(name)") }
    var listId: Int64? { id == Self.everyListId ? nil : Int64(id) }

    static let everyList = ListEntity(id: everyListId, name: "Every list")
}

/// "Every list", then each active list in Lists order (WIDGET-13).
struct ListQuery: EntityQuery {
    func entities(for identifiers: [String]) async throws -> [ListEntity] {
        let all = try await suggestedEntities()
        return identifiers.compactMap { id in all.first { $0.id == id } }
    }

    func suggestedEntities() async throws -> [ListEntity] {
        [ListEntity.everyList] + WidgetFiles.readTimeline().lists.map { ListEntity(id: String($0.id), name: $0.name) }
    }

    func defaultResult() async -> ListEntity? { .everyList }
}

/// Two settings per placed widget, and deliberately no more (WIDGET-12).
struct WidgetSettingsIntent: WidgetConfigurationIntent {
    static var title: LocalizedStringResource = "Widget settings"
    static var description = IntentDescription("Choose who this widget suggests.")

    @Parameter(title: "Suggest people from")
    var list: ListEntity?

    @Parameter(title: "Show names and faces", default: true)
    var showNames: Bool
}

// MARK: Later (WIDGET-17)

/// Later on the widget: hides the lead at once and queues the move, which
/// Orbit applies, as of the tap, the next time it runs. It opens nothing.
struct LaterIntent: AppIntent {
    static var title: LocalizedStringResource = "Later"
    static var isDiscoverable = false

    @Parameter(title: "Person")
    var contactId: Int

    /// The followed list, or -1 on an every-list widget.
    @Parameter(title: "List")
    var listId: Int

    init() {}

    init(contactId: Int64, listId: Int64?) {
        self.contactId = Int(contactId)
        self.listId = Int(listId ?? -1)
    }

    func perform() async throws -> some IntentResult {
        try WidgetFiles.appendLater(.init(
            contactId: Int64(contactId),
            listId: listId < 0 ? nil : Int64(listId),
            tappedAt: Date()
        ))
        WidgetCenter.shared.reloadAllTimelines()
        return .result()
    }
}

// MARK: Undo (WIDGET-18)

/// Undo on the widget: takes the Later back out of the queue before Orbit
/// applies it, so nothing was ever written and the person shows again at
/// once. The button names its own request, so a tap on an old picture
/// can't undo a newer Later, and a second tap finds nothing to do.
struct UndoLaterIntent: AppIntent {
    static var title: LocalizedStringResource = "Undo"
    static var isDiscoverable = false

    @Parameter(title: "Request")
    var requestId: String

    init() {}

    init(requestId: UUID) {
        self.requestId = requestId.uuidString
    }

    func perform() async throws -> some IntentResult {
        if let id = UUID(uuidString: requestId) {
            try WidgetFiles.removeLater(id)
        }
        WidgetCenter.shared.reloadAllTimelines()
        return .result()
    }
}

// MARK: Timeline

struct OrbitEntry: TimelineEntry {
    let date: Date
    /// Nil when the widget follows a list that is archived or deleted.
    let people: [WidgetPerson]?
    let followsList: Int64?
    let showNames: Bool
    /// The Later this widget may still take back (WIDGET-18), for ten
    /// seconds after the tap.
    var undo: UUID?
}

struct Provider: AppIntentTimelineProvider {
    static let sample = [
        WidgetPerson(contactId: 0, listId: 0, name: "Alex Rivera"),
        WidgetPerson(contactId: 0, listId: 0, name: "Sam Okafor"),
        WidgetPerson(contactId: 0, listId: 0, name: "Jo Lin"),
    ]

    func placeholder(in context: Context) -> OrbitEntry {
        OrbitEntry(date: Date(), people: Self.sample, followsList: nil, showNames: true)
    }

    func snapshot(for configuration: WidgetSettingsIntent, in context: Context) async -> OrbitEntry {
        // The picker's preview shows a sample person (WIDGET-09).
        if context.isPreview { return placeholder(in: context) }
        let now = Date()
        return entry(at: now, timeline: WidgetFiles.readTimeline(), laters: WidgetFiles.readLaters(), configuration: configuration)
    }

    /// The app ranked ahead of time, so each entry shows from its date; the
    /// past ones collapse into one shown now (WIDGET-05).
    func timeline(for configuration: WidgetSettingsIntent, in context: Context) async -> Timeline<OrbitEntry> {
        let now = Date()
        let timeline = WidgetFiles.readTimeline()
        let laters = WidgetFiles.readLaters()
        // Also when a pending Later stops hiding, so the person comes back
        // after a day even while Orbit stays closed.
        // And, while one is pending, when a stepped-up person's due time
        // passes, since that can turn the order with no entry of the app's.
        // And when an Undo button's ten seconds are up.
        let expiries = laters.expiries(after: now)
        let turns = expiries.last.map { timeline.turns(after: now, until: $0) } ?? []
        let undoEnds = laters.undoEnds(after: now)
        let dates = [now] + Set(timeline.entries.map(\.date) + expiries + turns + undoEnds).filter { $0 > now }.sorted()
        let entries = dates.map { entry(at: $0, timeline: timeline, laters: laters, configuration: configuration) }
        return Timeline(entries: entries, policy: .never)
    }

    private func entry(at date: Date, timeline: WidgetTimeline, laters: WidgetLaterQueue, configuration: WidgetSettingsIntent) -> OrbitEntry {
        let listId = configuration.list?.listId
        return OrbitEntry(
            date: date,
            people: timeline.people(at: date, listId: listId, laters: laters),
            followsList: listId,
            showNames: configuration.showNames,
            undo: laters.undoable(at: date, listId: listId)?.id
        )
    }
}

enum WidgetLinks {
    static func list(_ id: Int64) -> URL { URL(string: "orbit://list/\(id)")! }
    static func call(_ person: WidgetPerson) -> URL { URL(string: "orbit://call/\(person.contactId)?list=\(person.listId)")! }
}

/// The name a widget shows: "Contact" when its names and faces are off
/// (WIDGET-15).
extension OrbitEntry {
    func name(_ person: WidgetPerson) -> String { showNames ? person.name : "Contact" }
}

// MARK: Next call (WIDGET-01)

struct NextCallWidget: Widget {
    var body: some WidgetConfiguration {
        AppIntentConfiguration(kind: "NextCall", intent: WidgetSettingsIntent.self, provider: Provider()) { entry in
            NextCallView(entry: entry)
                .containerBackground(OrbitTheme.Colors.surface, for: .widget)
        }
        .configurationDisplayName("Next call")
        .description("The one person Orbit would suggest next.")
        .supportedFamilies([.systemSmall, .systemMedium])
    }
}

struct NextCallView: View {
    @Environment(\.widgetFamily) private var family
    let entry: OrbitEntry

    var body: some View {
        if let people = entry.people {
            if let lead = people.first {
                if family == .systemSmall {
                    // A small widget has no room for a second 48-point button
                    // (WIDGET-17), and only Call dials (WIDGET-08), so the
                    // whole widget opens the list's cards, one tap from Call.
                    VStack(alignment: .leading, spacing: OrbitTheme.Spacing.s2) {
                        WidgetAvatar(person: lead, showNames: entry.showNames, size: 40)
                        Spacer(minLength: 0)
                        UpNextLabel()
                        PersonName(name: entry.name(lead), lines: 2)
                    }
                    .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .leading)
                    .widgetURL(WidgetLinks.list(lead.listId))
                } else {
                    HStack(spacing: OrbitTheme.Spacing.s3) {
                        // For ten seconds after a Later, Undo takes the
                        // face's place, away from Later (WIDGET-18).
                        if let undo = entry.undo { UndoButton(requestId: undo) }
                        // The face and the name are one link to the list's
                        // cards (WIDGET-08); only Call dials.
                        Link(destination: WidgetLinks.list(lead.listId)) {
                            HStack(spacing: OrbitTheme.Spacing.s3) {
                                if entry.undo == nil {
                                    WidgetAvatar(person: lead, showNames: entry.showNames, size: 48)
                                }
                                VStack(alignment: .leading, spacing: OrbitTheme.Spacing.s2) {
                                    UpNextLabel()
                                    PersonName(name: entry.name(lead), lines: 2)
                                }
                            }
                            .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .leading)
                        }
                        LaterButton(person: lead, followsList: entry.followsList)
                        CallLink(person: lead, name: entry.name(lead))
                    }
                }
            } else {
                AllQuiet(followsList: entry.followsList, undo: entry.undo)
            }
        } else {
            ChooseAList()
        }
    }
}

// MARK: Call suggestions (WIDGET-02)

struct CallSuggestionsWidget: Widget {
    var body: some WidgetConfiguration {
        AppIntentConfiguration(kind: "CallSuggestions", intent: WidgetSettingsIntent.self, provider: Provider()) { entry in
            CallSuggestionsView(entry: entry)
                .containerBackground(OrbitTheme.Colors.surface, for: .widget)
        }
        .configurationDisplayName("Call suggestions")
        .description("Who's next, and up to two more.")
        .supportedFamilies([.systemMedium, .systemLarge])
    }
}

struct CallSuggestionsView: View {
    @Environment(\.widgetFamily) private var family
    let entry: OrbitEntry

    var body: some View {
        if let people = entry.people {
            if let lead = people.first {
                let others = Array(people.dropFirst().prefix(WidgetSnapshot.maxPeople - 1))
                if family == .systemMedium {
                    medium(lead, others)
                } else {
                    large(lead, others)
                }
            } else {
                AllQuiet(followsList: entry.followsList, undo: entry.undo)
            }
        } else {
            ChooseAList()
        }
    }

    /// A medium widget is about 158 points tall, too short for three
    /// stacked 48-point rows, so the lead sits on the left with Later and
    /// Call under the name and the others stack on the right (WIDGET-07).
    private func medium(_ lead: WidgetPerson, _ others: [WidgetPerson]) -> some View {
        HStack(alignment: .top, spacing: OrbitTheme.Spacing.s4) {
            VStack(alignment: .leading, spacing: OrbitTheme.Spacing.s2) {
                Link(destination: WidgetLinks.list(lead.listId)) {
                    VStack(alignment: .leading, spacing: OrbitTheme.Spacing.s1) {
                        UpNextLabel()
                        PersonName(name: entry.name(lead), lines: 2)
                    }
                    .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
                }
                HStack(spacing: OrbitTheme.Spacing.s2) {
                    LaterButton(person: lead, followsList: entry.followsList)
                    CallLink(person: lead, name: entry.name(lead))
                }
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            if !others.isEmpty {
                VStack(alignment: .leading, spacing: 0) {
                    rows(others)
                    Spacer(minLength: 0)
                }
                .frame(maxWidth: .infinity, alignment: .leading)
            }
        }
        // Undo in the top end corner, away from Later (WIDGET-18).
        .overlay(alignment: .topTrailing) {
            if let undo = entry.undo {
                UndoButton(requestId: undo).background(OrbitTheme.Colors.surface, in: Circle())
            }
        }
    }

    private func large(_ lead: WidgetPerson, _ others: [WidgetPerson]) -> some View {
        VStack(alignment: .leading, spacing: OrbitTheme.Spacing.s3) {
            HStack(spacing: OrbitTheme.Spacing.s3) {
                // The top end corner holds Call here, so Undo takes the
                // face's place, still away from Later (WIDGET-18).
                if let undo = entry.undo { UndoButton(requestId: undo) }
                Link(destination: WidgetLinks.list(lead.listId)) {
                    HStack(spacing: OrbitTheme.Spacing.s3) {
                        if entry.undo == nil {
                            WidgetAvatar(person: lead, showNames: entry.showNames, size: 48)
                        }
                        VStack(alignment: .leading, spacing: OrbitTheme.Spacing.s1) {
                            UpNextLabel()
                            PersonName(name: entry.name(lead), lines: 1)
                        }
                    }
                    .frame(maxWidth: .infinity, alignment: .leading)
                }
                LaterButton(person: lead, followsList: entry.followsList)
                CallLink(person: lead, name: entry.name(lead))
            }
            rows(others)
            Spacer(minLength: 0)
        }
    }

    /// The others open their list's cards, one tap from Call. One accent
    /// element per widget: the lead's Call (Design 5).
    private func rows(_ others: [WidgetPerson]) -> some View {
        ForEach(Array(others.enumerated()), id: \.offset) { _, person in
            Link(destination: WidgetLinks.list(person.listId)) {
                HStack(spacing: OrbitTheme.Spacing.s2) {
                    if family == .systemLarge {
                        WidgetAvatar(person: person, showNames: entry.showNames, size: 32)
                    }
                    Text(entry.name(person))
                        .font(OrbitTheme.Typography.body)
                        .foregroundStyle(OrbitTheme.Colors.foregroundSoft)
                        .lineLimit(1)
                        .privacySensitive()
                }
                .frame(maxWidth: .infinity, minHeight: OrbitTheme.tapMinimum, alignment: .leading)
            }
        }
    }
}

// MARK: Pieces

/// The app's avatar (WIDGET-11), or the plain circle when the widget's
/// names and faces are off (WIDGET-15). Its letters are as private as the
/// name, so iOS hides them on a locked phone too.
struct WidgetAvatar: View {
    let person: WidgetPerson
    let showNames: Bool
    let size: CGFloat

    var body: some View {
        if showNames {
            Avatar(name: person.name, size: size, photo: WidgetFiles.photo(person.contactId)).privacySensitive()
        } else {
            Circle().fill(OrbitTheme.Colors.surfaceAlt).frame(width: size, height: size).accessibilityHidden(true)
        }
    }
}

struct UpNextLabel: View {
    var body: some View {
        Text("Up next")
            .font(OrbitTheme.Typography.label)
            .foregroundStyle(OrbitTheme.Colors.foregroundMuted)
    }
}

/// A name is private: iOS hides it while the phone is locked (StandBy).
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

/// The card's Later, in the card's place left of Call, as a quiet arrow
/// (WIDGET-17). It moves the lead out and brings the next one up without
/// opening Orbit.
struct LaterButton: View {
    let person: WidgetPerson
    let followsList: Int64?

    var body: some View {
        Button(intent: LaterIntent(contactId: person.contactId, listId: followsList)) {
            Image(systemName: "arrow.forward")
                .font(OrbitTheme.Typography.bodyWeight(.semibold))
                .foregroundStyle(OrbitTheme.Colors.foregroundSoft)
                .frame(width: OrbitTheme.tapMinimum, height: OrbitTheme.tapMinimum)
                .background(OrbitTheme.Colors.surfaceAlt, in: Circle())
        }
        .buttonStyle(.plain)
        .accessibilityLabel("Later")
    }
}

/// Undo after a Later on this widget (WIDGET-18): a bare, muted arrow,
/// spoken without naming anyone.
struct UndoButton: View {
    let requestId: UUID

    var body: some View {
        Button(intent: UndoLaterIntent(requestId: requestId)) {
            Image(systemName: "arrow.uturn.backward")
                .font(OrbitTheme.Typography.bodyWeight(.semibold))
                .foregroundStyle(OrbitTheme.Colors.foregroundMuted)
                .frame(width: OrbitTheme.tapMinimum, height: OrbitTheme.tapMinimum)
        }
        .buttonStyle(.plain)
        .accessibilityLabel("Undo, and bring the last person back")
    }
}

/// The lead's labelled Call, the widget's one accent element. It opens
/// Orbit, which dials and remembers the call (CALL-08).
struct CallLink: View {
    let person: WidgetPerson
    let name: String

    var body: some View {
        Link(destination: WidgetLinks.call(person)) {
            Label("Call", systemImage: "phone.fill")
                .font(OrbitTheme.Typography.bodyWeight(.semibold))
                .foregroundStyle(OrbitTheme.Colors.onAccent)
                .padding(.horizontal, OrbitTheme.Spacing.s4)
                .frame(minWidth: OrbitTheme.tapMinimum, minHeight: OrbitTheme.tapMinimum)
                .background(OrbitTheme.Colors.accent, in: Capsule())
        }
        .accessibilityLabel("Call \(name)")
    }
}

/// WIDGET-10: a lull, not a finish line. A tap opens Orbit, or the followed
/// list's cards, since that is where the user pointed the widget.
struct AllQuiet: View {
    let followsList: Int64?
    /// A Later can leave no one to show (the list's last person); its Undo
    /// still has to be reachable for its ten seconds (WIDGET-18).
    var undo: UUID?

    var body: some View {
        VStack(spacing: OrbitTheme.Spacing.s2) {
            OrbitGlyph(size: 32)
            Text("All quiet for now.")
                .font(OrbitTheme.Typography.body)
                .foregroundStyle(OrbitTheme.Colors.foregroundMuted)
                .multilineTextAlignment(.center)
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .overlay(alignment: .topTrailing) {
            if let undo { UndoButton(requestId: undo) }
        }
        .widgetURL(followsList.map(WidgetLinks.list))
    }
}

/// The followed list was archived or deleted. The widget does not fall back
/// to every list, which would show people the user kept off it, and names
/// no list (WIDGET-13).
struct ChooseAList: View {
    var body: some View {
        VStack(spacing: OrbitTheme.Spacing.s2) {
            OrbitGlyph(size: 32)
            Text("Choose a list")
                .font(OrbitTheme.Typography.body)
                .foregroundStyle(OrbitTheme.Colors.foreground)
            Text("Touch and hold to edit this widget.")
                .font(OrbitTheme.Typography.meta)
                .foregroundStyle(OrbitTheme.Colors.foregroundMuted)
                .multilineTextAlignment(.center)
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .accessibilityElement(children: .ignore)
        .accessibilityLabel("This widget's list is archived or deleted. Choose a list")
    }
}
