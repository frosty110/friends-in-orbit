import SwiftUI

/// The line at the bottom that says what just happened, or what failed.
struct NoticeBar: View {
    let text: String
    let dismiss: () -> Void

    var body: some View {
        HStack(spacing: OrbitTheme.Spacing.s3) {
            Text(text)
                .font(OrbitTheme.Typography.body)
                .foregroundStyle(OrbitTheme.Colors.background)
                .frame(maxWidth: .infinity, alignment: .leading)
            Button("OK", action: dismiss)
                .font(OrbitTheme.Typography.label)
                .foregroundStyle(OrbitTheme.Colors.background)
                .frame(minWidth: OrbitTheme.tapMinimum, minHeight: OrbitTheme.tapMinimum)
        }
        .padding(.horizontal, OrbitTheme.Spacing.s4)
        .background(OrbitTheme.Colors.foreground, in: RoundedRectangle(cornerRadius: OrbitTheme.Radius.medium))
        .padding(.horizontal, OrbitTheme.Spacing.s4)
        .padding(.bottom, OrbitTheme.Spacing.s2)
        .task(id: text) {
            // A newer notice cancels this task; then it must not clear that one.
            do { try await Task.sleep(for: .seconds(4)) } catch { return }
            dismiss()
        }
    }
}

/// A heading and a sentence, for empty and error states.
struct MessageView: View {
    let heading: String
    let message: String
    var actionTitle: String?
    var action: (() -> Void)?

    var body: some View {
        VStack(alignment: .leading, spacing: OrbitTheme.Spacing.s2) {
            Text(heading)
                .font(OrbitTheme.Typography.title)
                .foregroundStyle(OrbitTheme.Colors.foreground)
                .accessibilityAddTraits(.isHeader)
            Text(message)
                .font(OrbitTheme.Typography.body)
                .foregroundStyle(OrbitTheme.Colors.foregroundMuted)
                .fixedSize(horizontal: false, vertical: true)
            if let actionTitle, let action {
                Button(actionTitle, action: action)
                    .buttonStyle(AccentButtonStyle())
                    .padding(.top, OrbitTheme.Spacing.s4)
            }
        }
        .padding(OrbitTheme.Spacing.s5)
        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
        .background(OrbitTheme.Colors.background.ignoresSafeArea())
    }
}

/// The screen's one accent action (rules.md Design 5 and 6).
struct AccentButtonStyle: ButtonStyle {
    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .font(OrbitTheme.Typography.listTile)
            .foregroundStyle(OrbitTheme.Colors.onAccent)
            .frame(maxWidth: .infinity, minHeight: OrbitTheme.tapMinimum + OrbitTheme.Spacing.s2)
            .background(
                configuration.isPressed ? OrbitTheme.Colors.accentPressed : OrbitTheme.Colors.accent,
                in: RoundedRectangle(cornerRadius: OrbitTheme.Radius.medium)
            )
    }
}

/// Every other action: quiet, outlined.
struct QuietButtonStyle: ButtonStyle {
    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .font(OrbitTheme.Typography.listTile)
            .foregroundStyle(OrbitTheme.Colors.foreground)
            .frame(maxWidth: .infinity, minHeight: OrbitTheme.tapMinimum)
            .background(
                configuration.isPressed ? OrbitTheme.Colors.surfaceAlt : OrbitTheme.Colors.surface,
                in: RoundedRectangle(cornerRadius: OrbitTheme.Radius.medium)
            )
            .overlay(RoundedRectangle(cornerRadius: OrbitTheme.Radius.medium).stroke(OrbitTheme.Colors.line))
    }
}
