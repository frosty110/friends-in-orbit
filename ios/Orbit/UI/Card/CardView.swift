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
                    // A new person is a new card: its drag starts at rest.
                    PersonCard(person: head)
                        .id(head.contact.id)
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
///
/// Swipe left for Later, right for Sooner (card-view README). The Later and
/// Sooner buttons fly the card off the same way, then make the same one
/// move (CARD-08), so they show that the card can be swiped. With Reduce
/// Motion on, the move lands at once and nothing flies (Design 8).
private struct PersonCard: View {
    @Environment(AppModel.self) private var model
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    let person: SequencedContact
    @State private var offset: CGFloat = 0
    @State private var flying = false
    @State private var moves = 0

    private enum Move { case later, sooner }
    /// How far a drag must go to count, in points.
    private static let threshold: CGFloat = 110

    var body: some View {
        VStack(alignment: .leading, spacing: OrbitTheme.Spacing.s5) {
            Spacer(minLength: OrbitTheme.Spacing.s4)
            VStack(alignment: .leading, spacing: OrbitTheme.Spacing.s2) {
                Avatar(name: person.contact.displayName, size: 88)
                    .padding(.bottom, OrbitTheme.Spacing.s2)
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
            .offset(x: offset)
            .rotationEffect(.degrees(Double(offset) / 30), anchor: .bottom)
            .gesture(drag)
            .accessibilityElement(children: .contain)
            .accessibilityAction(named: "Later") { fly(.later) }
            .accessibilityAction(named: "Sooner") { fly(.sooner) }
            .accessibilityAction(named: "Call") { model.call(person.contact) }
            .sensoryFeedback(.impact(weight: .light), trigger: moves)

            Spacer()

            Button("Call \(person.contact.displayName)") { model.call(person.contact) }
                .buttonStyle(AccentButtonStyle())
            HStack(spacing: OrbitTheme.Spacing.s3) {
                Button("Later") { fly(.later) }
                    .buttonStyle(QuietButtonStyle())
                Button("Sooner") { fly(.sooner) }
                    .buttonStyle(QuietButtonStyle())
            }
            Button("Log a connection") { model.logManualCall(person.contact) }
                .font(OrbitTheme.Typography.body)
                .foregroundStyle(OrbitTheme.Colors.foregroundSoft)
                .frame(maxWidth: .infinity, minHeight: OrbitTheme.tapMinimum)
        }
        .padding(OrbitTheme.Spacing.s5)
    }

    private var drag: some Gesture {
        DragGesture(minimumDistance: 20)
            .onChanged { value in
                guard !flying else { return }
                offset = value.translation.width
            }
            .onEnded { value in
                guard !flying else { return }
                // A flick counts as well as a long drag.
                let reach = abs(value.translation.width) > abs(value.predictedEndTranslation.width) / 2
                    ? value.translation.width : value.predictedEndTranslation.width / 2
                if reach <= -Self.threshold {
                    fly(.later)
                } else if reach >= Self.threshold {
                    fly(.sooner)
                } else {
                    withAnimation(reduceMotion ? nil : OrbitTheme.Motion.base) { offset = 0 }
                }
            }
    }

    /// Flies the card off, then makes the move once.
    private func fly(_ move: Move) {
        guard !flying else { return }
        flying = true
        moves += 1
        let commit = {
            var settle = Transaction()
            settle.disablesAnimations = true
            withTransaction(settle) {
                switch move {
                case .later: model.later(person)
                case .sooner: model.sooner(person)
                }
                offset = 0
                flying = false
            }
        }
        if reduceMotion {
            commit()
            return
        }
        withAnimation(.easeIn(duration: 0.22)) {
            offset = move == .later ? -700 : 700
        } completion: {
            commit()
        }
    }

    private var lastLine: String {
        // An attempt is not a conversation (HOME-3's lastSpokeAt).
        guard let last = model.lastSpokeAt(contactId: person.contact.id) else { return "No calls yet." }
        return DueWording.spoke(last, now: Date())
    }
}
