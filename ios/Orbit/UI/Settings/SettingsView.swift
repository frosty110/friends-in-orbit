import OrbitCore
import SwiftUI
import UIKit

/// Settings: kept small (settings README). Contacts access with a row that
/// matches its state (SET-07), how calls are logged on iPhone, and About
/// with the privacy promise (SET-13).
struct SettingsView: View {
    @Environment(AppModel.self) private var model
    @State private var reading = false

    var body: some View {
        Form {
            Section("Contacts") {
                HStack {
                    Text("Read contacts")
                        .font(OrbitTheme.Typography.body)
                    Spacer()
                    contactsAction
                }
                .frame(minHeight: OrbitTheme.tapMinimum)
            }
            Section {
                Text("iPhone doesn't let apps read call history. Orbit logs the calls you start from Orbit, asking \"Did you reach them?\" when you come back. For a call made anywhere else, use Log a connection.")
                    .font(OrbitTheme.Typography.body)
                    .foregroundStyle(OrbitTheme.Colors.foregroundSoft)
                    .fixedSize(horizontal: false, vertical: true)
            } header: {
                Text("Calls")
            }
            Section("Appearance") {
                Text("Orbit follows your iPhone's light or dark setting.")
                    .font(OrbitTheme.Typography.body)
                    .foregroundStyle(OrbitTheme.Colors.foregroundSoft)
            }
            Section("About") {
                Text("Everything stays on your phone: no cloud, no tracking.")
                    .font(OrbitTheme.Typography.body)
                    .foregroundStyle(OrbitTheme.Colors.foreground)
                LabeledContent("Version", value: Self.version)
                    .font(OrbitTheme.Typography.body)
            }
        }
        .scrollContentBackground(.hidden)
        .background(OrbitTheme.Colors.background.ignoresSafeArea())
        .navigationTitle("Settings")
        .navigationBarTitleDisplayMode(.inline)
    }

    @ViewBuilder
    private var contactsAction: some View {
        switch model.contactsAccess {
        case .granted:
            Button(reading ? "Reading…" : "Read again") {
                reading = true
                Task {
                    await model.readContacts()
                    reading = false
                }
            }
            .disabled(reading)
            .frame(minHeight: OrbitTheme.tapMinimum)
        case .notDetermined:
            Button("Allow") { Task { await model.readContacts() } }
                .frame(minHeight: OrbitTheme.tapMinimum)
        case .denied:
            Button("Open phone settings") {
                if let url = URL(string: UIApplication.openSettingsURLString) { UIApplication.shared.open(url) }
            }
            .frame(minHeight: OrbitTheme.tapMinimum)
        }
    }

    private static var version: String {
        let info = Bundle.main.infoDictionary
        let short = info?["CFBundleShortVersionString"] as? String ?? "?"
        let build = info?["CFBundleVersion"] as? String ?? "?"
        return "\(short) (\(build))"
    }
}
