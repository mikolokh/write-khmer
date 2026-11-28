import Foundation

/// Settings and learned words shared by the app and the keyboard extension through the App Group.
///
/// iOS only lets a keyboard use the App Group when the user turns on "Allow Full Access". Without it the
/// keyboard still works: it keeps its own copy of the settings and learned words inside the extension, and
/// the app's changes reach it once Full Access is on.
enum SharedStore {
    static let groupID = "group.com.writekhmer.keyboard"

    static let settingsKey = "settings"
    /// Set by the app when it changed the learned-words file, so the keyboard reloads it.
    static let wordsChangedKey = "wordsChangedAt"
    /// Written by the keyboard whenever it can reach the App Group (i.e. Full Access is on).
    static let keyboardSeenKey = "keyboardFullAccessSeenAt"
    static let historyFileName = "words.tsv"

    static var group: UserDefaults? { UserDefaults(suiteName: groupID) }

    static var groupContainer: URL? {
        FileManager.default.containerURL(forSecurityApplicationGroupIdentifier: groupID)
    }

    // MARK: settings

    /// The app's settings JSON (or nil before anything was saved).
    static func loadSettings() -> String? {
        group?.string(forKey: settingsKey) ?? UserDefaults.standard.string(forKey: settingsKey)
    }

    static func saveSettings(_ json: String) {
        group?.set(json, forKey: settingsKey)
        UserDefaults.standard.set(json, forKey: settingsKey) // the keyboard's own copy (works without Full Access)
    }

    // MARK: learned words

    static var groupHistoryURL: URL? { groupContainer?.appendingPathComponent(historyFileName) }

    /// The extension's private copy, used when the App Group is not reachable.
    static var localHistoryURL: URL? {
        FileManager.default.urls(for: .libraryDirectory, in: .userDomainMask).first?.appendingPathComponent(historyFileName)
    }

    static func readHistory() -> String? {
        for url in [groupHistoryURL, localHistoryURL].compactMap({ $0 }) {
            if let text = try? String(contentsOf: url, encoding: .utf8) { return text }
        }
        return nil
    }

    /// Writes to the App Group when possible (so the app can show the words), otherwise to the local copy.
    static func writeHistory(_ text: String) {
        if let url = groupHistoryURL, (try? text.write(to: url, atomically: true, encoding: .utf8)) != nil {
            if let local = localHistoryURL { try? FileManager.default.removeItem(at: local) }
            return
        }
        if let url = localHistoryURL { try? text.write(to: url, atomically: true, encoding: .utf8) }
    }

    /// App side: replace the learned words and tell the keyboard to reload them.
    static func appWriteHistory(_ text: String?) {
        if let url = groupHistoryURL {
            if let text = text { try? text.write(to: url, atomically: true, encoding: .utf8) }
            else { try? FileManager.default.removeItem(at: url) }
        }
        group?.set(Date().timeIntervalSince1970, forKey: wordsChangedKey)
    }

    static var wordsChangedAt: Double { group?.double(forKey: wordsChangedKey) ?? 0 }
}
