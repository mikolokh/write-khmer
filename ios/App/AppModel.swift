import SwiftUI
import KhmerCore

/// App-wide state: the keyboard settings (saved to the App Group for the keyboard) and the app's language.
final class AppModel: ObservableObject {
    /// The keyboard settings JSON; every change is saved at once.
    @Published private(set) var settings: String
    @Published var language: String {
        didSet { UserDefaults.standard.set(language, forKey: Self.languageKey) }
    }

    /// Show the donation QR on the About tab. Apple's App Review may not accept donations to a developer
    /// outside in-app purchase (guideline 3.1.1); set this to false if the review asks for it.
    static let showDonation = true

    private static let languageKey = "appLanguage"
    private let editor = SettingsEditor.shared

    init() {
        settings = SettingsEditor.shared.normalize(text: SharedStore.loadSettings())
        let saved = UserDefaults.standard.string(forKey: Self.languageKey)
        let prefersKhmer = Locale.preferredLanguages.contains { $0.hasPrefix("km") }
        language = saved ?? (prefersKhmer ? "km" : "en")
    }

    /// Text in the app's language.
    func t(_ key: String) -> String { Strings.get(key, language) }

    /// Text with its "%d" replaced by `number`.
    func t(_ key: String, _ number: Int) -> String { t(key).replacingOccurrences(of: "%d", with: String(number)) }

    /// Picks up changes the keyboard made (two-finger row switch).
    func reload() {
        let fresh = editor.normalize(text: SharedStore.loadSettings())
        if fresh != settings { settings = fresh }
    }

    private func save(_ json: String) {
        settings = json
        SharedStore.saveSettings(json)
    }

    // MARK: single settings

    func bool(_ key: String) -> Binding<Bool> {
        Binding(
            get: { self.editor.getBool(text: self.settings, key: key) },
            set: { self.save(self.editor.setBool(text: self.settings, key: key, value: $0)) }
        )
    }

    /// A setting with JSON enum values, shown as a switch: on = `onValue`, off = `offValue` ("" = not set).
    func choice(_ key: String, on onValue: String, off offValue: String) -> Binding<Bool> {
        Binding(
            get: { self.editor.getString(text: self.settings, key: key) == onValue },
            set: { self.save(self.editor.setString(text: self.settings, key: key, value: $0 ? onValue : offValue)) }
        )
    }

    func string(_ key: String) -> Binding<String> {
        Binding(
            get: { self.editor.getString(text: self.settings, key: key) },
            set: { self.save(self.editor.setString(text: self.settings, key: key, value: $0)) }
        )
    }

    func number(_ key: String) -> Binding<Double> {
        Binding(
            get: { Double(self.editor.getFloat(text: self.settings, key: key)) },
            set: { self.save(self.editor.setFloat(text: self.settings, key: key, value: Float($0.rounded()))) }
        )
    }

    // MARK: theme

    var themeMode: String { editor.themeValue(text: settings, key: "mode") }

    func setThemeMode(_ mode: String) { save(editor.setThemeValue(text: settings, key: "mode", value: mode)) }

    func themeId(_ slot: String) -> String { editor.themeValue(text: settings, key: slot) }

    /// Uses `theme` where the current mode shows it.
    func choose(_ theme: Theme) {
        let isDark = ThemeCatalog.shared.palette(theme: theme).isDark
        let slot: String
        switch themeMode {
        case "fixed": slot = "themeId"
        case "light": slot = "lightThemeId"
        case "dark": slot = "darkThemeId"
        default: slot = isDark ? "darkThemeId" : "lightThemeId"
        }
        save(editor.setThemeValue(text: settings, key: slot, value: theme.id))
    }

    func isInUse(_ theme: Theme) -> Bool {
        switch themeMode {
        case "fixed": return themeId("themeId") == theme.id
        case "light": return themeId("lightThemeId") == theme.id
        case "dark": return themeId("darkThemeId") == theme.id
        default: return themeId("lightThemeId") == theme.id || themeId("darkThemeId") == theme.id
        }
    }

    // MARK: keyboard status

    /// Best effort: iOS lists enabled keyboards in the app's defaults.
    var keyboardEnabled: Bool {
        let list = UserDefaults.standard.object(forKey: "AppleKeyboards") as? [String] ?? []
        return list.contains { $0.hasPrefix("com.writekhmer.keyboard.") }
    }

    /// The keyboard leaves a mark in the App Group, which it can only reach with Full Access.
    var fullAccess: Bool { (SharedStore.group?.double(forKey: SharedStore.keyboardSeenKey) ?? 0) > 0 }
}
