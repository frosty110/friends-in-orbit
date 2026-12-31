import OrbitCore
import SwiftUI

/// Your week (page-views/week.md, HOME-13): one list's calls as blocks on a
/// seven-day clock. It opens on this week, the same seven days as Home's
/// strip. No accent on this screen (Design 5).
struct WeekView: View {
    @Environment(AppModel.self) private var model
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    let listId: Int64
    @State private var weeksBack = 0
    @State private var openDay: RhythmDay?

    /// About 40 points an hour, as on Android.
    private static let hourHeight: CGFloat = 40
    private static let axisWidth: CGFloat = 44

    var body: some View {
        Group {
            if model.list(listId) == nil {
                MessageView(heading: "Orbit couldn't load this week", message: "This list isn't here anymore.",
                            actionTitle: "Go back", action: { if !model.path.isEmpty { model.path.removeLast() } })
            } else {
                // Re-read the clock each minute, so a screen left open past
                // midnight, or found again the next day, shows the new
                // seven days, as Home's strip does (page-views/week.md).
                TimelineView(.everyMinute) { context in
                    content(today: context.date)
                }
            }
        }
        .background(OrbitTheme.Colors.background.ignoresSafeArea())
        .navigationTitle(model.list(listId)?.name ?? "")
        .navigationBarTitleDisplayMode(.inline)
        .sheet(item: $openDay) { day in
            DaySheet(day: day) { contactId in
                openDay = nil
                model.path.append(.contact(contactId))
            }
            .presentationDetents([.medium, .large])
            .showsNotices()
        }
    }

    private func content(today: Date) -> some View {
        let calls = model.listCalls(listId: listId)
        let furthest = WeekLayout.furthestWeekBack(calls: calls, today: today)
        let shown = min(weeksBack, furthest)
        let days = WeekLayout.week(calls: calls, today: today, weeksBack: shown)
        let blocks = WeekLayout.blocks(days)
        return VStack(spacing: 0) {
            header(days: days, shown: shown, furthest: furthest)
            dayHeads(days, isThisWeek: shown == 0)
            Divider().overlay(OrbitTheme.Colors.line)
            ScrollViewReader { scroller in
                ScrollView(.vertical) {
                    chart(days: days, blocks: blocks)
                }
                .onAppear { scrollToStart(blocks, scroller) }
                .onChange(of: shown) { scrollToStart(blocks, scroller) }
            }
            .overlay {
                if blocks.isEmpty {
                    Text("No calls this week.")
                        .font(OrbitTheme.Typography.body)
                        .foregroundStyle(OrbitTheme.Colors.foregroundMuted)
                        .padding(OrbitTheme.Spacing.s3)
                        .background(OrbitTheme.Colors.background.opacity(0.9), in: RoundedRectangle(cornerRadius: OrbitTheme.Radius.small))
                }
            }
            // Swipe right for the week before, left for the week after.
            .simultaneousGesture(DragGesture(minimumDistance: 30).onEnded { value in
                guard abs(value.translation.width) > abs(value.translation.height) * 1.5 else { return }
                step(value.translation.width > 0 ? 1 : -1, furthest: furthest)
            })
        }
    }

    private func step(_ by: Int, furthest: Int) {
        let next = min(max(weeksBack + by, 0), furthest)
        withAnimation(reduceMotion ? nil : OrbitTheme.Motion.base) { weeksBack = next }
    }

    // MARK: Header

    private func header(days: [RhythmDay], shown: Int, furthest: Int) -> some View {
        VStack(spacing: OrbitTheme.Spacing.s2) {
            HStack {
                Button { step(1, furthest: furthest) } label: {
                    Image(systemName: "chevron.left").frame(width: OrbitTheme.tapMinimum, height: OrbitTheme.tapMinimum)
                }
                .disabled(shown >= furthest)
                .accessibilityLabel("Previous week")
                Spacer()
                Text(WeekLayout.heading(days, weeksBack: shown))
                    .font(OrbitTheme.Typography.listTile)
                    .foregroundStyle(OrbitTheme.Colors.foreground)
                    .accessibilityAddTraits(.isHeader)
                Spacer()
                Button { step(-1, furthest: furthest) } label: {
                    Image(systemName: "chevron.right").frame(width: OrbitTheme.tapMinimum, height: OrbitTheme.tapMinimum)
                }
                .disabled(shown == 0)
                .accessibilityLabel("Next week")
            }
            .foregroundStyle(OrbitTheme.Colors.foreground)
            HStack(spacing: OrbitTheme.Spacing.s3) {
                Key(label: "You", color: OrbitTheme.Colors.outgoing)
                Key(label: "Them", color: OrbitTheme.Colors.incoming)
                Spacer()
                if shown > 0 {
                    Button("This week") {
                        withAnimation(reduceMotion ? nil : OrbitTheme.Motion.base) { weeksBack = 0 }
                    }
                    .font(OrbitTheme.Typography.label)
                    .foregroundStyle(OrbitTheme.Colors.foregroundSoft)
                    .frame(minHeight: OrbitTheme.tapMinimum)
                }
            }
            .frame(minHeight: OrbitTheme.tapMinimum)
        }
        .padding(.horizontal, OrbitTheme.Spacing.s4)
    }

    /// The day heads stay in view while the chart scrolls. Each is the day's
    /// one VoiceOver item, and a day with calls opens its sheet.
    private func dayHeads(_ days: [RhythmDay], isThisWeek: Bool) -> some View {
        HStack(spacing: 0) {
            Color.clear.frame(width: Self.axisWidth, height: 1)
            ForEach(Array(days.enumerated()), id: \.element.id) { index, day in
                let isToday = isThisWeek && index == days.count - 1
                Button {
                    if !day.calls.isEmpty { openDay = day }
                } label: {
                    VStack(spacing: 2) {
                        Text(day.start.formatted(.dateTime.weekday(.narrow)))
                        Text(day.start.formatted(.dateTime.day()))
                    }
                    .font(OrbitTheme.Typography.labelWeight(isToday ? .bold : .medium))
                    .foregroundStyle(isToday ? OrbitTheme.Colors.foreground : OrbitTheme.Colors.foregroundMuted)
                    .frame(maxWidth: .infinity, minHeight: OrbitTheme.tapMinimum)
                }
                .buttonStyle(.plain)
                .disabled(day.calls.isEmpty)
                .accessibilityLabel(WeekLayout.spokenDay(day, name: name))
                .accessibilityHint(day.calls.isEmpty ? "" : "See this day")
            }
        }
    }

    // MARK: Chart

    private func chart(days: [RhythmDay], blocks: [WeekBlock]) -> some View {
        let height = Self.hourHeight * 24
        return HStack(alignment: .top, spacing: 0) {
            axis.frame(width: Self.axisWidth, height: height)
            GeometryReader { geo in
                let column = geo.size.width / 7
                ZStack(alignment: .topLeading) {
                    // Hour lines, and the day columns' taps behind the blocks.
                    ForEach(1 ..< 24, id: \.self) { hour in
                        Rectangle().fill(OrbitTheme.Colors.line)
                            .frame(height: 1)
                            .offset(y: CGFloat(hour) * Self.hourHeight)
                    }
                    ForEach(Array(days.enumerated()), id: \.element.id) { index, day in
                        Rectangle().fill(Color.clear)
                            .contentShape(Rectangle())
                            .frame(width: column, height: height)
                            .offset(x: CGFloat(index) * column)
                            .onTapGesture { if !day.calls.isEmpty { openDay = day } }
                            .accessibilityHidden(true)
                    }
                    ForEach(blocks) { block in
                        BlockView(block: block, name: name(block.call.contactId), hourHeight: Self.hourHeight) {
                            model.path.append(.contact(block.call.contactId))
                        }
                        .frame(width: column / CGFloat(block.lanes) - 2)
                        .offset(x: CGFloat(block.day) * column + CGFloat(block.lane) * column / CGFloat(block.lanes) + 1,
                                y: CGFloat(block.startMinute / 60) * Self.hourHeight)
                    }
                }
            }
            .frame(height: height)
        }
        .padding(.trailing, OrbitTheme.Spacing.s2)
    }

    /// Labels every three hours in the phone's clock style, on their lines,
    /// with invisible anchors for scrolling.
    private var axis: some View {
        // One slot per hour, laid out (not offset), so scrollTo can find them.
        VStack(spacing: 0) {
            ForEach(0 ..< 24, id: \.self) { hour in
                Color.clear
                    .frame(height: Self.hourHeight)
                    .overlay(alignment: .topLeading) {
                        if hour % 3 == 0, hour > 0 {
                            Text(Self.clock(hour))
                                .font(OrbitTheme.Typography.micro)
                                .foregroundStyle(OrbitTheme.Colors.foregroundSubtle)
                                .fixedSize()
                                .offset(x: OrbitTheme.Spacing.s1, y: -8)
                        }
                    }
                    .id(hour)
            }
        }
        .accessibilityHidden(true)
    }

    private static func clock(_ hour: Int) -> String {
        let date = Calendar.current.date(bySettingHour: hour, minute: 0, second: 0, of: Date()) ?? Date()
        return date.formatted(.dateTime.hour())
    }

    /// Opens a little above the week's earliest call, or at 8am.
    private func scrollToStart(_ blocks: [WeekBlock], _ scroller: ScrollViewProxy) {
        let first = blocks.map(\.startMinute).min().map { max(0, Int($0 / 60) - 1) } ?? 8
        scroller.scrollTo(first, anchor: .top)
    }

    private func name(_ contactId: Int64) -> String {
        model.contact(contactId)?.displayName ?? "Someone"
    }
}

/// One call: the person's colour, a pink rim for a call you made and teal
/// for theirs, and the first name only when it fits. Its tap opens them.
private struct BlockView: View {
    let block: WeekBlock
    let name: String
    let hourHeight: CGFloat
    let open: () -> Void

    var body: some View {
        let height = CGFloat((block.endMinute - block.startMinute) / 60) * hourHeight
        let tone = Avatar.palette[AvatarFace.paletteIndex(name, count: Avatar.palette.count)]
        Button(action: open) {
            RoundedRectangle(cornerRadius: 4)
                .fill(tone.background)
                .overlay(
                    RoundedRectangle(cornerRadius: 4)
                        .strokeBorder(block.call.direction == .outgoing ? OrbitTheme.Colors.outgoing : OrbitTheme.Colors.incoming, lineWidth: 2)
                )
                .overlay(alignment: .topLeading) {
                    // Shown only when the whole label fits inside the block.
                    ViewThatFits(in: .horizontal) {
                        Text(name.split(separator: " ").first.map(String.init) ?? name)
                            .font(OrbitTheme.Typography.micro)
                            .foregroundStyle(tone.letters)
                            .lineLimit(1)
                            .fixedSize()
                            .padding(3)
                        Color.clear.frame(width: 0, height: 0)
                    }
                    .opacity(height >= 28 ? 1 : 0)
                }
                .frame(height: height)
        }
        .buttonStyle(.plain)
        // The 48-point target can reach past a short block (layout keeps
        // close blocks side by side so targets never overlap).
        .frame(minHeight: OrbitTheme.tapMinimum, alignment: .top)
        .contentShape(Rectangle())
        .accessibilityHidden(true)
    }
}

/// A day's calls, each opening the person (the strip's day sheet).
private struct DaySheet: View {
    @Environment(AppModel.self) private var model
    let day: RhythmDay
    let open: (Int64) -> Void

    var body: some View {
        NavigationStack {
            List {
                Section {
                    ForEach(day.calls) { call in
                        Button { open(call.contactId) } label: {
                            CallRow(call: call, name: model.contact(call.contactId)?.displayName ?? "Someone")
                        }
                        .buttonStyle(.plain)
                    }
                } header: {
                    Text(summary)
                }
            }
            .navigationTitle(title)
            .navigationBarTitleDisplayMode(.inline)
        }
    }

    private var title: String {
        let calendar = Calendar.current
        if calendar.isDateInToday(day.start) { return "Today" }
        if calendar.isDateInYesterday(day.start) { return "Yesterday" }
        return day.start.formatted(.dateTime.weekday(.wide).day().month(.wide))
    }

    private var summary: String {
        let you = day.calls.filter { $0.direction == .outgoing }.count
        let them = day.calls.count - you
        var sides: [String] = []
        if you > 0 { sides.append("You called \(you)") }
        if them > 0 { sides.append("They called \(them)") }
        return sides.joined(separator: " · ")
    }
}

private struct Key: View {
    let label: String
    let color: Color

    var body: some View {
        HStack(spacing: OrbitTheme.Spacing.s1) {
            RoundedRectangle(cornerRadius: 2).strokeBorder(color, lineWidth: 2).frame(width: 14, height: 10)
            Text(label)
                .font(OrbitTheme.Typography.label)
                .foregroundStyle(OrbitTheme.Colors.foregroundMuted)
        }
        .accessibilityHidden(true)
    }
}
