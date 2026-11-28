import UIKit
import KhmerCore

/// Connects the shared engine (KeyboardSession) to the app's text field through UITextDocumentProxy.
final class ProxyTextHost: NSObject, TextHost {
    weak var controller: KeyboardViewController?
    private lazy var tapHaptic = UIImpactFeedbackGenerator(style: .light)
    private lazy var rejectHaptic = UINotificationFeedbackGenerator()

    init(controller: KeyboardViewController) {
        self.controller = controller
        super.init()
    }

    private var proxy: UITextDocumentProxy? { controller?.textDocumentProxy }

    func textBeforeCursor() -> String { proxy?.documentContextBeforeInput ?? "" }

    func hasSelection() -> Bool { !(proxy?.selectedText ?? "").isEmpty }

    func deleteSelection() { proxy?.deleteBackward() }

    func replace(deleteCount: Int32, text: String) {
        guard let p = proxy else { return }
        if deleteCount > 0 { delete(utf16Count: Int(deleteCount), in: p) }
        if !text.isEmpty { p.insertText(text) }
    }

    /// Deletes exactly `n` UTF-16 units. `deleteBackward()` removes a whole user-perceived character, which in
    /// Khmer can be a full cluster (ស្ត្រី); whatever it removed beyond `n` is typed back, so backspace
    /// removes only the last typed mark, like on Android.
    private func delete(utf16Count n: Int, in p: UITextDocumentProxy) {
        let before = p.documentContextBeforeInput ?? ""
        let units = Array(before.utf16)
        var removed = 0
        var presses = 0
        while removed < n && presses < n + 2 {
            presses += 1
            p.deleteBackward()
            let now = Array((p.documentContextBeforeInput ?? "").utf16)
            let measured = units.count - now.count
            if measured > removed, measured <= units.count, units.starts(with: now) {
                removed = measured // the context shows what went
            } else {
                // Context not updated (some apps update it late): assume one character went.
                let rest = units.count - removed
                if rest <= 0 { break }
                let remaining = String(decoding: units[0..<rest], as: UTF16.self)
                removed += remaining.last.map { String($0).utf16.count } ?? 1
            }
        }
        if removed > n, removed <= units.count {
            let keep = units[(units.count - removed)..<(units.count - n)]
            if !keep.isEmpty { p.insertText(String(decoding: keep, as: UTF16.self)) }
        }
    }

    func deleteBackward() { proxy?.deleteBackward() }

    func moveCursor(offset: Int32) { proxy?.adjustTextPosition(byCharacterOffset: Int(offset)) }

    func enter() { proxy?.insertText("\n") } // the app runs its own return action (send, search …)

    func advanceToNextKeyboard() { controller?.advanceToNextInputMode() }

    func feedback(kind: Int32, haptic: Bool, sound: Bool) {
        if sound { UIDevice.current.playInputClick() }
        // iOS only allows keyboard vibration with Full Access.
        guard haptic, controller?.hasFullAccess == true else { return }
        if kind == KeyboardUi.shared.FEEDBACK_REJECT {
            rejectHaptic.notificationOccurred(.warning)
        } else {
            tapHaptic.impactOccurred()
        }
    }

    func saveSettings(json: String) { SharedStore.saveSettings(json) }

    func saveHistory(text: String) { SharedStore.writeHistory(text) }
}
