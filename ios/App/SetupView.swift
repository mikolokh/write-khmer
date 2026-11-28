import SwiftUI

struct SetupView: View {
    @EnvironmentObject var model: AppModel
    @Environment(\.scenePhase) private var phase
    @State private var enabled = false
    @State private var fullAccess = false

    var body: some View {
        List {
            Section {
                Image("Wordmark")
                    .resizable()
                    .scaledToFit()
                    .frame(maxWidth: 320, maxHeight: 96)
                    .frame(maxWidth: .infinity)
                    .accessibilityLabel(model.t("app_name"))
                    .listRowBackground(Color.clear)
            }
            Section(header: Text(model.t("setup_title"))) {
                Text(model.t("setup_step1"))
                Button(model.t("setup_step1_button")) {
                    if let url = URL(string: UIApplication.openSettingsURLString) { UIApplication.shared.open(url) }
                }
                if enabled { Text(model.t("setup_enabled")).foregroundColor(.green) }
                Text(model.t("setup_step2"))
                if fullAccess { Text(model.t("setup_full_access")).foregroundColor(.green) }
                Text(model.t("setup_step3"))
            }
            Section {
                Text(model.t("setup_tips"))
                Text(model.t("setup_privacy")).foregroundColor(.secondary)
            }
            Section(header: Text(model.t("app_language"))) {
                Picker(model.t("app_language"), selection: $model.language) {
                    Text("ខ្មែរ").tag("km")
                    Text("English").tag("en")
                }
                .pickerStyle(.segmented)
            }
        }
        .navigationTitle(model.t("app_name"))
        .onAppear(perform: refresh)
        .onChange(of: phase) { p in if p == .active { refresh() } }
    }

    private func refresh() {
        enabled = model.keyboardEnabled
        fullAccess = model.fullAccess
    }
}
