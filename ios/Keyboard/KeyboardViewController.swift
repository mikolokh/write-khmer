import UIKit
import KhmerCore

/// The Write Khmer keyboard extension (iPhone and iPad).
///
/// All typing rules (Khmer clusters, the two-step spacebar, backspace gestures, suggestions, word learning)
/// come from the shared engine's KeyboardSession, exactly as on Android. This class only connects it to iOS.
final class KeyboardViewController: UIInputViewController {
    private var host: ProxyTextHost!
    private var session: KeyboardSession!
    private var surface: KeyboardSurface!
    private var heightConstraint: NSLayoutConstraint?
    private var lastMetricsKey = ""
    private var wordsLoadedAt: Double = -1

    override func loadView() {
        // A UIInputView that adopts UIInputViewAudioFeedback, so key clicks follow the system setting.
        let v = ClickInputView(frame: .zero, inputViewStyle: .keyboard)
        v.allowsSelfSizing = true
        inputView = v
    }

    override func viewDidLoad() {
        super.viewDidLoad()
        host = ProxyTextHost(controller: self)
        session = KeyboardSession(host: host)
        session.uiLanguage = Locale.preferredLanguages.first ?? "en"

        surface = KeyboardSurface(session: session)
        surface.translatesAutoresizingMaskIntoConstraints = false
        surface.onChange = { [weak self] in self?.updateHeight() }
        view.addSubview(surface)
        NSLayoutConstraint.activate([
            surface.leadingAnchor.constraint(equalTo: view.leadingAnchor),
            surface.trailingAnchor.constraint(equalTo: view.trailingAnchor),
            surface.topAnchor.constraint(equalTo: view.topAnchor),
            surface.bottomAnchor.constraint(equalTo: view.bottomAnchor),
        ])
        let h = view.heightAnchor.constraint(equalToConstant: 260)
        h.priority = UILayoutPriority(999) // below the system's own constraints while it animates
        h.isActive = true
        heightConstraint = h

        reloadShared()
    }

    override func viewWillAppear(_ animated: Bool) {
        super.viewWillAppear(animated)
        reloadShared()
        startField()
    }

    override func viewWillDisappear(_ animated: Bool) {
        session.flushHistory()
        super.viewWillDisappear(animated)
    }

    override func viewDidLayoutSubviews() {
        super.viewDidLayoutSubviews()
        updateMetrics()
    }

    override func traitCollectionDidChange(_ previousTraitCollection: UITraitCollection?) {
        super.traitCollectionDidChange(previousTraitCollection)
        updateDarkMode()
        updateMetrics()
        surface.refresh()
    }

    override func textWillChange(_ textInput: UITextInput?) {
        super.textWillChange(textInput)
    }

    override func textDidChange(_ textInput: UITextInput?) {
        super.textDidChange(textInput)
        updateDarkMode()
        session.textChanged()
        surface.refresh()
    }

    override func selectionDidChange(_ textInput: UITextInput?) {
        super.selectionDidChange(textInput)
        session.textChanged()
        surface.refresh()
    }

    // MARK: - shared data

    /// Settings and learned words from the app (App Group). Learned words reload only when the app changed them.
    private func reloadShared() {
        session.loadSettings(json: SharedStore.loadSettings())
        let changed = SharedStore.wordsChangedAt
        if wordsLoadedAt < 0 || changed > wordsLoadedAt {
            session.loadHistory(text: SharedStore.readHistory() ?? "")
            wordsLoadedAt = max(changed, 0)
        }
        if hasFullAccess {
            SharedStore.group?.set(Date().timeIntervalSince1970, forKey: SharedStore.keyboardSeenKey)
        }
        updateDarkMode()
    }

    private func updateDarkMode() {
        let dark = textDocumentProxy.keyboardAppearance == .dark || traitCollection.userInterfaceStyle == .dark
        session.setDarkMode(isDark: dark)
    }

    // MARK: - field type

    private func startField() {
        session.start(info: fieldInfo())
        surface.refresh()
    }

    private func fieldInfo() -> FieldInfo {
        let p = textDocumentProxy
        let type = p.keyboardType ?? .default
        let content: UITextContentType? = p.textContentType ?? nil
        let secure = p.isSecureTextEntry ?? false
        let digitsOnly = [.numberPad, .phonePad, .decimalPad, .asciiCapableNumberPad].contains(type)
        let addressContent: [UITextContentType] = [.emailAddress, .URL, .username, .password, .oneTimeCode]
        // e-mail and web addresses: English only (search boxes still allow Khmer)
        let latinOnly = [.emailAddress, .URL].contains(type) || content.map(addressContent.contains) == true
        let privateContent: [UITextContentType] = [.creditCardNumber, .password, .oneTimeCode]
        let noLearning = secure || content.map(privateContent.contains) == true

        let ui = KeyboardUi.shared
        let caps: Int32
        switch p.autocapitalizationType ?? .sentences {
        case .none: caps = ui.CAPS_NONE
        case .words: caps = ui.CAPS_WORDS
        case .allCharacters: caps = ui.CAPS_ALL
        default: caps = ui.CAPS_SENTENCES
        }

        let enter: String?
        switch p.returnKeyType ?? .default {
        case .search, .google, .yahoo: enter = "🔍"
        case .send: enter = "➤"
        case .go, .route, .join: enter = "→"
        case .done: enter = "✓"
        case .next, .continue: enter = "⇥"
        default: enter = nil
        }
        return FieldInfo(secure: secure, digitsOnly: digitsOnly, latinOnly: latinOnly, noLearning: noLearning,
                         autoCaps: caps, enterLabel: enter)
    }

    // MARK: - size

    private func updateMetrics() {
        let w = view.bounds.width
        guard w > 0 else { return }
        let pad = traitCollection.userInterfaceIdiom == .pad
        // Landscape on iPhone: the keyboard is much wider than tall screens are.
        let landscape = !pad && w > 500
        let rowHeight: CGFloat = pad ? (w > 1000 ? 62 : 58) : (landscape ? 40 : 54)
        let key = "\(w)|\(pad)|\(rowHeight)"
        if key != lastMetricsKey {
            lastMetricsKey = key
            session.setMetrics(m: Metrics(
                width: Float(w),
                rowHeight: Float(rowHeight),
                stripHeight: pad ? 44 : 40,
                bottomPadding: 4,
                hGap: pad ? 8 : 5,
                vGap: pad ? 9 : 8,
                sideInset: pad ? 6 : 0,
                unit: 1,
                touchSlop: 8
            ))
            surface.refresh()
        }
        updateHeight()
    }

    private func updateHeight() {
        let h = CGFloat(session.keyboardHeight())
        guard h > 0, let c = heightConstraint, abs(c.constant - h) > 0.5 else { return }
        c.constant = h
    }
}

/// Lets `UIDevice.current.playInputClick()` work (the system plays it only if keyboard clicks are on).
final class ClickInputView: UIInputView, UIInputViewAudioFeedback {
    var enableInputClicksWhenVisible: Bool { true }
}
