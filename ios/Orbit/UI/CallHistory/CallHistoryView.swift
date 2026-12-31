import OrbitCore
import SwiftUI

/// Call history: every call Orbit knows about, newest first, by day
/// (call-history README). On iPhone that means the calls started from Orbit
/// and confirmed, plus connections logged by hand (CALL-08, CALL-12).
struct CallHistoryView: View {
    @Environment(AppModel.self) private var model

    var body: some View {
        let calls = model.allCalls
        Group {
            if calls.isEmpty {
                MessageView(
                    heading: "No calls yet",
                    message: "Calls you start from Orbit, and connections you log, show up here."
                )
            } else {
                List {
                    ForEach(CallDays.group(calls), id: \.start) { day in
                        Section(CallDays.title(day.start)) {
                            ForEach(day.calls) { call in
                                NavigationLink(value: Route.contact(call.contactId)) {
                                    CallRow(call: call, name: model.contact(call.contactId).map { model.name($0) })
                                }
                            }
                        }
                    }
                }
                .listStyle(.insetGrouped)
                .scrollContentBackground(.hidden)
            }
        }
        .background(OrbitTheme.Colors.background.ignoresSafeArea())
        .navigationTitle("Call history")
        .navigationBarTitleDisplayMode(.inline)
    }
}

/// One call: who (when the screen isn't already about them), what happened,
/// how long, and the time.
struct CallRow: View {
    let call: CallEvent
    /// nil on a screen that is about one person already.
    let name: String?

    var body: some View {
        HStack(alignment: .firstTextBaseline) {
            VStack(alignment: .leading, spacing: OrbitTheme.Spacing.s1) {
                if let name {
                    Text(name)
                        .font(OrbitTheme.Typography.body)
                        .foregroundStyle(OrbitTheme.Colors.foreground)
                }
                Text(CallWords.what(call, name: name))
                    .font(name == nil ? OrbitTheme.Typography.body : OrbitTheme.Typography.meta)
                    .foregroundStyle(name == nil ? OrbitTheme.Colors.foreground : OrbitTheme.Colors.foregroundMuted)
            }
            Spacer()
            Text(call.occurredAt.formatted(timeStyle))
                .font(OrbitTheme.Typography.meta)
                .foregroundStyle(OrbitTheme.Colors.foregroundMuted)
        }
        .frame(minHeight: OrbitTheme.tapMinimum)
        .accessibilityElement(children: .combine)
    }

    /// The call log groups by day, so a time is enough there; one person's
    /// calls aren't grouped, so they carry the date too.
    private var timeStyle: Date.FormatStyle {
        name == nil
            ? Date.FormatStyle.dateTime.day().month().hour().minute()
            : Date.FormatStyle.dateTime.hour().minute()
    }
}

/// Android's call-log words (strings_calllog.xml), so the two apps agree.
enum CallWords {
    static func what(_ call: CallEvent, name: String?) -> String {
        switch call.source {
        case .manual:
            return "You logged a connection"
        case .attempt:
            return "Tried, didn't connect"
        case .callLog:
            let who = call.direction == .outgoing ? "You called" : "\(name ?? "They") called"
            let minutes = call.durationSec / 60
            return minutes > 0 ? "\(who) · \(minutes) min" : who
        }
    }
}

/// Calls grouped by calendar day, newest day first.
enum CallDays {
    struct Day {
        let start: Date
        let calls: [CallEvent]
    }

    static func group(_ calls: [CallEvent], calendar: Calendar = .current) -> [Day] {
        let byDay = Dictionary(grouping: calls) { calendar.startOfDay(for: $0.occurredAt) }
        return byDay.keys.sorted(by: >).map { Day(start: $0, calls: byDay[$0] ?? []) }
    }

    static func title(_ day: Date, calendar: Calendar = .current) -> String {
        if calendar.isDateInToday(day) { return "Today" }
        if calendar.isDateInYesterday(day) { return "Yesterday" }
        return day.formatted(.dateTime.weekday(.wide).day().month(.wide))
    }
}
