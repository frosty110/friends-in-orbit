import OrbitCore
import SwiftUI

/// Card View: one person at a time from one list (card-view README). Call is
/// the screen's one accent (rules.md Design 6); Later and Sooner move the
/// person and say that they moved, never when (CARD-02).
struct CardView: View {
    @Environment(AppModel.self) private var model
    let listId: Int64
    @State private var addingPeople = false

    var body: some View {
        // Re-read the clock each minute, so a quiet deck turns into the next
        // person's card when they come due without leaving the screen.
        TimelineView(.periodic(from: .now, by: 60)) { context in
            deck(now: context.date)
        }
        .background(OrbitTheme.Colors.background.ignoresSafeArea())
        .navigationTitle(model.list(listId)?.name ?? "")
        .navigationBarTitleDisplayMode(.inline)
        .toolbar {
            ToolbarItem(placement: .primaryAction) {
                Menu {
                    Button("Add people") { addingPeople = true }
                    NavigationLink("Browse people", value: Route.browse(listId))
                    NavigationLink("List settings", value: Route.listSettings(listId))
                } label: {
                    Label("List", systemImage: "ellipsis.circle")
                }
            }
        }
        .sheet(isPresented: $addingPeople) {
            ContactPickerView(title: "Add people", excludingListId: listId) { ids in
                model.add(contactIds: ids, to: listId)
            }
            .showsNotices()
        }
    }

    @ViewBuilder
    private func deck(now: Date) -> some View {
        let sequence = model.sequence(listId: listId, at: now)
        Group {
            if model.list(listId)?.isArchived == true {
                // Archived from this deck's settings: it is out of your orbit
                // (LIST-24), so it surfaces no one until restored.
                MessageView(
                    heading: "This list is archived.",
                    message: "It brings no one up while it's archived. Everyone is still on it.",
                    actionTitle: "Restore list",
                    action: { model.restore(listId: listId) }
                )
            } else if model.memberCount(listId: listId) == 0 {
                emptyList
            } else if let head = sequence.first {
                if head.isDue(at: now) {
                    PersonCard(person: head)
                } else {
                    quiet(upNext: head, now: now)
                }
            } else {
                quiet(upNext: nil, now: now)
            }
        }
    }

    private var emptyList: some View {
        MessageView(
            heading: "No one is in this list yet.",
            message: "Add a few people to start surfacing names.",
            actionTitle: "Add people",
            action: { addingPeople = true }
        )
    }

    private func quiet(upNext: SequencedContact?, now: Date) -> some View {
        let message = upNext.map { "\($0.contact.displayName) comes up \(DueWording.when($0.nextDueAt, now: now))." }
            ?? "No one needs a call right now."
        return MessageView(heading: "All quiet for now.", message: message)
    }
}

/// The face of the card: who, when you last spoke, and the three actions.
private struct PersonCard: View {
    @Environment(AppModel.self) private var model
    let person: SequencedContact

    var body: some View {
        VStack(alignment: .leading, spacing: OrbitTheme.Spacing.s5) {
            Spacer(minLength: OrbitTheme.Spacing.s4)
            VStack(alignment: .leading, spacing: OrbitTheme.Spacing.s2) {
                // The face opens details and never dials (card-view README).
                NavigationLink(value: Route.contact(person.contact.id)) {
                    Text(person.contact.displayName)
                        .font(OrbitTheme.Typography.contactName)
                        .foregroundStyle(OrbitTheme.Colors.foreground)
                        .multilineTextAlignment(.leading)
                }
                .buttonStyle(.plain)
                .accessibilityAddTraits(.isHeader)
                .accessibilityHint("Opens details")
                Text(lastLine)
                    .font(OrbitTheme.Typography.body)
                    .foregroundStyle(OrbitTheme.Colors.foregroundMuted)
            }
            .padding(OrbitTheme.Spacing.s6)
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(OrbitTheme.Colors.surface, in: RoundedRectangle(cornerRadius: OrbitTheme.Radius.extraLarge))

            Spacer()

            Button("Call \(person.contact.displayName)") { model.call(person.contact) }
                .buttonStyle(AccentButtonStyle())
            HStack(spacing: OrbitTheme.Spacing.s3) {
                Button("Later") { model.later(person) }
                    .buttonStyle(QuietButtonStyle())
                Button("Sooner") { model.sooner(person) }
                    .buttonStyle(QuietButtonStyle())
            }
            Button("Log a connection") { model.logManualCall(person.contact) }
                .font(OrbitTheme.Typography.body)
                .foregroundStyle(OrbitTheme.Colors.foregroundSoft)
                .frame(maxWidth: .infinity, minHeight: OrbitTheme.tapMinimum)
        }
        .padding(OrbitTheme.Spacing.s5)
    }

    private var lastLine: String {
        // An attempt is not a conversation (HOME-3's lastSpokeAt).
        guard let last = model.lastSpokeAt(contactId: person.contact.id) else { return "No calls yet." }
        return DueWording.spoke(last, now: Date())
    }
}
