import OrbitCore
import SwiftUI

/// Browse: one list's people in the order the card brings them up, each with
/// when (BROWSE-07), searchable by name (BROWSE-02). A row opens the person;
/// a swipe takes them off the list.
struct BrowseView: View {
    @Environment(AppModel.self) private var model
    let listId: Int64
    @State private var query = ""

    var body: some View {
        TimelineView(.periodic(from: .now, by: 60)) { context in
            let now = context.date
            let sequence = model.sequence(listId: listId, at: now)
            // Number before filtering, so a search keeps each person's place
            // in the queue (BROWSE-07).
            let numbered = Array(zip(1..., sequence))
            let shown = query.isEmpty ? numbered : numbered.filter {
                $0.1.contact.displayName.localizedCaseInsensitiveContains(query)
            }
            Group {
                if sequence.isEmpty {
                    MessageView(heading: "No one is in this list yet.", message: "Add a few people from the list's card.")
                } else if shown.isEmpty {
                    MessageView(heading: "Nothing matches.", message: "Try another name.", actionTitle: "Clear search") { query = "" }
                } else {
                    List {
                        ForEach(shown, id: \.1.contact.id) { number, person in
                            NavigationLink(value: Route.contact(person.contact.id)) {
                                BrowseRow(number: number, person: person, now: now)
                            }
                            .swipeActions {
                                Button("Remove", role: .destructive) {
                                    model.remove(contactId: person.contact.id, from: listId)
                                }
                                .tint(OrbitTheme.Colors.danger)
                            }
                        }
                    }
                    .listStyle(.plain)
                }
            }
        }
        .searchable(text: model.masked($query), prompt: "Search this list")
        .background(OrbitTheme.Colors.background.ignoresSafeArea())
        .navigationTitle(model.name(model.list(listId)))
        .navigationBarTitleDisplayMode(.inline)
    }
}

private struct BrowseRow: View {
    @Environment(AppModel.self) private var model
    let number: Int
    let person: SequencedContact
    let now: Date

    var body: some View {
        HStack(alignment: .center, spacing: OrbitTheme.Spacing.s3) {
            Text("\(number)")
                .font(OrbitTheme.Typography.meta)
                .foregroundStyle(OrbitTheme.Colors.foregroundSubtle)
                .monospacedDigit()
                .accessibilityHidden(true)
            PersonAvatar(contact: person.contact, size: 40)
            VStack(alignment: .leading, spacing: OrbitTheme.Spacing.s1) {
                Text(model.name(person.contact))
                    .font(OrbitTheme.Typography.body)
                    .foregroundStyle(OrbitTheme.Colors.foreground)
                Text(person.isDue(at: now) ? "Up now" : DueWording.when(person.nextDueAt, now: now).capitalizedFirst)
                    .font(OrbitTheme.Typography.meta)
                    .foregroundStyle(OrbitTheme.Colors.foregroundMuted)
            }
        }
        .frame(minHeight: OrbitTheme.tapMinimum)
        .accessibilityElement(children: .combine)
    }
}
