import OrbitCore
import SwiftUI

/// Home, first step. Lists, people and calls arrive with the storage and
/// contacts steps (ios/README.md). Until then Home says so plainly instead
/// of showing made-up people, and lists the three rhythms the rule engine in
/// OrbitCore runs, which is also what proves the app links against it.
struct HomeView: View {
    private struct Template: Identifiable {
        let name: String
        let params: RuleParams
        var id: String { name }
    }

    private let templates: [Template] = [
        Template(name: "Keep in touch", params: .keepInTouch(.defaults)),
        Template(name: "Late night", params: .lateNight(.defaults)),
        Template(name: "Energize", params: .energize(.defaults)),
    ]

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: OrbitTheme.Spacing.s4) {
                Text("Orbit")
                    .font(OrbitTheme.Typography.title)
                    .foregroundStyle(OrbitTheme.Colors.foreground)
                    .accessibilityAddTraits(.isHeader)

                Text("Your lists will live here. The iPhone app is still being built, one screen at a time.")
                    .font(OrbitTheme.Typography.body)
                    .foregroundStyle(OrbitTheme.Colors.foregroundMuted)
                    .fixedSize(horizontal: false, vertical: true)

                VStack(spacing: 0) {
                    ForEach(templates) { template in
                        RhythmRow(name: template.name, everyHours: template.params.baseIntervalHours)
                        if template.name != templates.last?.name {
                            Divider().overlay(OrbitTheme.Colors.line)
                        }
                    }
                }
                .background(OrbitTheme.Colors.surface, in: RoundedRectangle(cornerRadius: OrbitTheme.Radius.large))
            }
            .padding(OrbitTheme.Spacing.s5)
        }
        .background(OrbitTheme.Colors.background.ignoresSafeArea())
    }
}

/// One rhythm: its name and how often it brings someone back.
private struct RhythmRow: View {
    let name: String
    let everyHours: Int

    var body: some View {
        HStack {
            Text(name)
                .font(OrbitTheme.Typography.listTile)
                .foregroundStyle(OrbitTheme.Colors.foreground)
            Spacer()
            Text(EveryLabel.text(hours: everyHours))
                .font(OrbitTheme.Typography.meta)
                .foregroundStyle(OrbitTheme.Colors.foregroundMuted)
        }
        .padding(.horizontal, OrbitTheme.Spacing.s5)
        .frame(minHeight: OrbitTheme.tapMinimum)
        .accessibilityElement(children: .combine)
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

#Preview {
    HomeView()
}
