import SwiftUI
import KhmerCore

struct SettingsView: View {
    @EnvironmentObject var model: AppModel
    @State private var confirmClear = false
    @State private var cleared = false

    var body: some View {
        Form {
            Section(header: Text(model.t("settings_rows"))) {
                Picker(model.t("settings_rows"), selection: model.string("rowMode")) {
                    Text(model.t("settings_rows4")).tag("4row")
                    Text(model.t("settings_rows5")).tag("5row")
                }
                .pickerStyle(.inline)
                .labelsHidden()
                Toggle(model.t("settings_two_finger"), isOn: model.bool("twoFingerRowSwitch"))
            }

            Section(header: Text(model.t("settings_keys"))) {
                let swipe = model.number("swipeThreshold")
                VStack(alignment: .leading) {
                    Text(model.t("settings_swipe", Int(swipe.wrappedValue)))
                    Slider(value: swipe, in: 12...48, step: 2)
                }
                let longPress = model.number("longPressMs")
                VStack(alignment: .leading) {
                    Text(model.t("settings_longpress", Int(longPress.wrappedValue)))
                    Slider(value: longPress, in: 200...1000, step: 50)
                }
                Toggle(model.t("settings_backspace_cluster"), isOn: model.choice("backspaceMode", on: "cluster", off: "codePoint"))
                Toggle(model.t("settings_arabic_digits"), isOn: model.choice("digits", on: "arabic", off: ""))
                Toggle(model.t("settings_shifter_after"), isOn: model.choice("shifterPosition", on: "afterSubscript", off: "beforeSubscript"))
                Toggle(model.t("settings_haptics"), isOn: model.bool("haptics"))
                Toggle(model.t("settings_sounds"), isOn: model.bool("sounds"))
                Toggle(model.t("settings_space_swipe"), isOn: model.bool("spacebarLanguageSwipe"))
                Toggle(model.t("settings_space_cursor"), isOn: model.bool("spacebarCursor"))
            }

            Section(header: Text(model.t("settings_suggestions")), footer: Text(model.t("settings_learn_words_hint"))) {
                Toggle(model.t("settings_suggest_emoji"), isOn: model.bool("suggestEmoji"))
                Toggle(model.t("settings_learn_words"), isOn: model.bool("learnWords"))
                NavigationLink(model.t("settings_show_words")) { LearnedWordsView() }
                Button(model.t("settings_clear_words"), role: .destructive) { confirmClear = true }
                if cleared { Text(model.t("settings_clear_words_done")).foregroundColor(.secondary) }
            }
        }
        .navigationTitle(model.t("tab_settings"))
        .alert(model.t("settings_clear_words"), isPresented: $confirmClear) {
            Button(model.t("settings_clear_words_yes"), role: .destructive) {
                SharedStore.appWriteHistory(nil)
                cleared = true
            }
            Button(model.t("cancel"), role: .cancel) {}
        } message: {
            Text(model.t("settings_clear_words_confirm"))
        }
    }
}

/// The words the keyboard learned, with a search box; each can be removed.
struct LearnedWordsView: View {
    @EnvironmentObject var model: AppModel
    @State private var text = ""
    @State private var words: [String] = []
    @State private var query = ""

    var body: some View {
        let shown = query.isEmpty ? words : words.filter { $0.localizedCaseInsensitiveContains(query) }
        List {
            if SharedStore.groupContainer == nil {
                // test build signed with a free Apple ID: no App Group, the keyboard keeps its words itself
                Text(model.t("words_no_app_group")).foregroundColor(.secondary)
            } else if !model.fullAccess && words.isEmpty {
                Text(model.t("words_need_full_access")).foregroundColor(.secondary)
            } else if words.isEmpty {
                Text(model.t("words_empty")).foregroundColor(.secondary)
            } else if shown.isEmpty {
                Text(model.t("words_no_match")).foregroundColor(.secondary)
            }
            ForEach(shown, id: \.self) { w in
                HStack {
                    Text(w).font(.title3)
                    Spacer()
                    Text(model.t("words_count", Int(LearnedWords.shared.count(text: text, word: w))))
                        .foregroundColor(.secondary)
                }
                .swipeActions {
                    Button(model.t("words_remove"), role: .destructive) { forget(w) }
                }
            }
        }
        .searchable(text: $query, prompt: model.t("words_search"))
        .navigationTitle(model.t("words_title", words.count))
        .onAppear(perform: load)
    }

    private func load() {
        text = SharedStore.readHistory() ?? ""
        words = LearnedWords.shared.words(text: text)
    }

    private func forget(_ word: String) {
        text = LearnedWords.shared.forget(text: text, word: word)
        SharedStore.appWriteHistory(text)
        words = LearnedWords.shared.words(text: text)
    }
}
