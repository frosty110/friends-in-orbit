import SwiftUI

/// The line at the bottom that says what just happened, or what failed.
struct NoticeBar: View {
    let text: String
    /// The words drawn, when the curtain masks a name in `text`; the timer
    /// keys on `text`, so the curtain doesn't restart it.
    var shown: String?
    /// "Undo", in place of OK, when the notice offers it (CARD-02).
    var undo: (() -> Void)?
    /// Which offer this is, so a second move with the same words (two
    /// people with one name) gets its own full ten seconds.
    var offerId: UUID?
    let dismiss: () -> Void

    var body: some View {
        HStack(spacing: OrbitTheme.Spacing.s3) {
            Text(shown ?? text)
                .font(OrbitTheme.Typography.body)
                .foregroundStyle(OrbitTheme.Colors.background)
                .frame(maxWidth: .infinity, alignment: .leading)
            Button(undo == nil ? "OK" : "Undo", action: undo ?? dismiss)
                .font(OrbitTheme.Typography.label)
                .foregroundStyle(OrbitTheme.Colors.background)
                .frame(minWidth: OrbitTheme.tapMinimum, minHeight: OrbitTheme.tapMinimum)
        }
        .padding(.horizontal, OrbitTheme.Spacing.s4)
        .background(OrbitTheme.Colors.foreground, in: RoundedRectangle(cornerRadius: OrbitTheme.Radius.medium))
        .padding(.horizontal, OrbitTheme.Spacing.s4)
        .padding(.bottom, OrbitTheme.Spacing.s2)
        .task(id: "\(text)|\(offerId?.uuidString ?? "")") {
            // A newer notice cancels this task; then it must not clear that one.
            // An Undo gets longer to reach: ten seconds, as on Android.
            do { try await Task.sleep(for: .seconds(undo == nil ? 4 : 10)) } catch { return }
            dismiss()
        }
    }
}

/// Shows the model's notice at the bottom of this view. Every sheet applies
/// it too, since a sheet covers the root's bar and a failure there must still
/// be seen (Code 3).
struct ShowsNotices: ViewModifier {
    @Environment(AppModel.self) private var model

    func body(content: Content) -> some View {
        content
            .safeAreaInset(edge: .bottom) {
                if let notice = model.notice {
                    let offer = model.currentUndo
                    NoticeBar(text: notice, shown: model.shownNotice, undo: offer.map { o -> () -> Void in { model.undo(o) } }, offerId: offer?.id) { model.notice = nil }
                        .transition(.move(edge: .bottom).combined(with: .opacity))
                }
            }
            .animation(OrbitTheme.Motion.base, value: model.notice)
    }
}

extension View {
    func showsNotices() -> some View { modifier(ShowsNotices()) }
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
