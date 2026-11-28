import SwiftUI
import UIKit

struct AboutView: View {
    @EnvironmentObject var model: AppModel
    @State private var sharing = false
    private let qr = UIImage(named: "DonateQR")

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
            Section(header: Text(model.t("about_purpose_title"))) {
                Text(model.t("about_purpose"))
            }
            Section(header: Text(model.t("about_goals_title"))) {
                ForEach(["about_goal_1", "about_goal_2", "about_goal_3"], id: \.self) { key in
                    Label(model.t(key), systemImage: "checkmark.circle")
                }
            }
            if AppModel.showDonation, let qr = qr {
                Section(header: Text(model.t("support_title"))) {
                    Text(model.t("support_body"))
                    Image(uiImage: qr)
                        .resizable()
                        .interpolation(.high)
                        .scaledToFit()
                        .frame(maxWidth: 340)
                        .frame(maxWidth: .infinity)
                        .accessibilityLabel(model.t("support_qr_description"))
                    Text(model.t("support_same_phone")).font(.footnote).foregroundColor(.secondary)
                    Button {
                        sharing = true
                    } label: {
                        Label(model.t("support_share"), systemImage: "square.and.arrow.up")
                    }
                }
            }
            Section {
                Text(model.t("setup_privacy"))
                Text(model.t("about_dictionary")).font(.footnote).foregroundColor(.secondary)
                HStack {
                    Text(model.t("version"))
                    Spacer()
                    Text(Bundle.main.object(forInfoDictionaryKey: "CFBundleShortVersionString") as? String ?? "")
                        .foregroundColor(.secondary)
                }
            }
        }
        .navigationTitle(model.t("tab_about"))
        .sheet(isPresented: $sharing) {
            if let qr = qr { ShareSheet(items: [qr]) }
        }
    }
}

/// The system share sheet (save to Photos, send to a banking app …).
struct ShareSheet: UIViewControllerRepresentable {
    let items: [Any]

    func makeUIViewController(context: Context) -> UIActivityViewController {
        UIActivityViewController(activityItems: items, applicationActivities: nil)
    }

    func updateUIViewController(_ controller: UIActivityViewController, context: Context) {}
}

/// A text box for trying the keyboard.
struct TryView: View {
    @EnvironmentObject var model: AppModel
    @State private var text = ""
    @FocusState private var focused: Bool

    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            ZStack(alignment: .topLeading) {
                if text.isEmpty {
                    Text(model.t("test_hint"))
                        .foregroundColor(.secondary)
                        .padding(.horizontal, 5)
                        .padding(.vertical, 8)
                }
                TextEditor(text: $text)
                    .focused($focused)
                    .font(.title3)
                    .opacity(text.isEmpty ? 0.85 : 1)
            }
            .frame(minHeight: 160)
            .padding(8)
            .overlay(RoundedRectangle(cornerRadius: 10).stroke(Color.secondary.opacity(0.4)))
            Text(model.t("test_switch")).font(.footnote).foregroundColor(.secondary)
            Spacer()
        }
        .padding()
        .navigationTitle(model.t("tab_test"))
        .onAppear { focused = true }
    }
}
