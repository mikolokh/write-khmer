import UIKit
import KhmerCore

/// Draws the keyboard from `KeyboardSession` (keys, bubbles, suggestion strip) with Core Graphics in one view,
/// and forwards touches to the session. All keyboard rules live in the shared engine.
final class KeyboardSurface: UIView {
    let session: KeyboardSession
    /// Called after every change so the controller can update the keyboard height.
    var onChange: (() -> Void)?

    private var drawnVersion: Int32 = -1
    private var touchIDs: [ObjectIdentifier: Int64] = [:]
    private var nextTouchID: Int64 = 1
    private var timer: Timer?
    private var isPad: Bool { traitCollection.userInterfaceIdiom == .pad }

    init(session: KeyboardSession) {
        self.session = session
        super.init(frame: .zero)
        isMultipleTouchEnabled = true
        isOpaque = true
        contentMode = .redraw
        isAccessibilityElement = false
    }

    required init?(coder: NSCoder) { fatalError("not used") }

    /// Redraws if the session changed.
    func refresh() {
        if session.version != drawnVersion { setNeedsDisplay() }
        onChange?()
        scheduleTimer()
        accessibilityCache = nil
    }

    // MARK: - drawing

    override func draw(_ rect: CGRect) {
        drawnVersion = session.version
        guard let ctx = UIGraphicsGetCurrentContext() else { return }
        let p = session.palette
        drawBackground(ctx, p)
        drawStrip(p)
        for cell in session.cells() { drawKey(ctx, cell, p) }
        for o in session.overlays() { drawOverlay(ctx, o, p) }
    }

    private func drawBackground(_ ctx: CGContext, _ p: KeyPalette) {
        UIColor(argb: p.background).setFill()
        ctx.fill(bounds)
        let stops = p.gradient.map { UIColor(argb: $0.int32Value).cgColor }
        guard stops.count >= 2,
              let g = CGGradient(colorsSpace: CGColorSpaceCreateDeviceRGB(), colors: stops as CFArray, locations: nil)
        else { return }
        let a = CGFloat(p.gradientAngle) * .pi / 180
        let dx = cos(a) * bounds.width / 2
        let dy = sin(a) * bounds.height / 2
        ctx.drawLinearGradient(
            g,
            start: CGPoint(x: bounds.midX - dx, y: bounds.midY - dy),
            end: CGPoint(x: bounds.midX + dx, y: bounds.midY + dy),
            options: [.drawsBeforeStartLocation, .drawsAfterEndLocation]
        )
    }

    private var stripHeight: CGFloat { isPad ? 44 : 40 }

    private func drawStrip(_ p: KeyPalette) {
        UIColor(argb: p.stripBackground).setFill()
        UIRectFill(CGRect(x: 0, y: 0, width: bounds.width, height: stripHeight))
        let labels = session.stripLabels()
        let best = Int(session.stripBest())
        let slot = bounds.width / 3
        for (i, label) in labels.enumerated() where !label.isEmpty {
            let isBest = i == best
            let font = UIFont.systemFont(ofSize: 17, weight: isBest ? .semibold : .regular)
            let color = UIColor(argb: isBest ? p.stripHighlight : p.stripText)
            drawText(label, center: CGPoint(x: slot * CGFloat(i) + slot / 2, y: stripHeight / 2),
                     font: font, color: color, maxWidth: slot - 12, truncate: true)
        }
    }

    private func drawKey(_ ctx: CGContext, _ c: KeyCell, _ p: KeyPalette) {
        var r = CGRect(x: CGFloat(c.left), y: CGFloat(c.top), width: CGFloat(c.right - c.left), height: CGFloat(c.bottom - c.top))
        let anim = p.pressAnimation
        if c.pressed && anim == KeyboardUi.shared.PRESS_SCALE { r = r.insetBy(dx: r.width * 0.03, dy: r.height * 0.03) }
        let radius = CGFloat(p.cornerRadius)
        let isFunction = c.style == KeyboardUi.shared.STYLE_FUNCTION
        let isSpace = c.style == KeyboardUi.shared.STYLE_SPACE

        if UInt32(bitPattern: p.shadow) >> 24 != 0 && p.shadowOffsetY != 0 {
            UIColor(argb: p.shadow).setFill()
            UIBezierPath(roundedRect: r.offsetBy(dx: 0, dy: CGFloat(p.shadowOffsetY)), cornerRadius: radius).fill()
        }
        let fill: Int32
        if isSpace { fill = c.pressed ? p.spaceKeyPressed : p.spaceKey }
        else if c.pressed || c.active { fill = isFunction ? p.functionKeyPressed : p.keyPressed }
        else { fill = isFunction ? p.functionKey : p.key }
        UIColor(argb: fill).setFill()
        let shape = UIBezierPath(roundedRect: r, cornerRadius: radius)
        shape.fill()

        if c.pressed && anim == KeyboardUi.shared.PRESS_RIPPLE {
            UIColor(argb: p.main).withAlphaComponent(0.13).setFill()
            let d = min(r.width, r.height) * 0.9
            UIBezierPath(ovalIn: CGRect(x: r.midX - d / 2, y: r.midY - d / 2, width: d, height: d)).fill()
        }
        let glow = c.pressed && anim == KeyboardUi.shared.PRESS_GLOW
        if p.borderWidth > 0 || glow {
            UIColor(argb: glow ? p.main : p.border).setStroke()
            shape.lineWidth = CGFloat(glow ? max(2, p.borderWidth) : p.borderWidth)
            shape.stroke()
        }

        // Main letter in the middle (a little higher when a sub letter sits below it).
        let h = r.height
        let mainMax = min(CGFloat(p.mainSize) * (isPad ? 1.15 : 1), h * 0.5) * CGFloat(c.labelScale)
        let mainColor = UIColor(argb: isSpace ? p.spaceLabel : p.main)
        let lift = c.sub != nil ? h * 0.08 : 0
        drawText(c.label, center: CGPoint(x: r.midX, y: r.midY - lift),
                 font: .systemFont(ofSize: mainMax), color: mainColor, maxWidth: r.width * 0.86)
        if let sub = c.sub {
            let size = min(CGFloat(p.subSize), h * 0.26)
            drawText(sub, center: CGPoint(x: r.midX, y: r.maxY - h * 0.18),
                     font: .systemFont(ofSize: size), color: UIColor(argb: p.sub), maxWidth: r.width * 0.7)
        }
    }

    private func drawOverlay(_ ctx: CGContext, _ o: Overlay, _ p: KeyPalette) {
        let r = CGRect(x: CGFloat(o.left), y: CGFloat(o.top), width: CGFloat(o.right - o.left), height: CGFloat(o.bottom - o.top))
        switch o.kind {
        case KeyboardUi.shared.OVERLAY_BUBBLE:
            let shape = UIBezierPath(roundedRect: r, cornerRadius: 10)
            UIColor(argb: p.popupBackground).setFill()
            ctx.saveGState()
            ctx.setShadow(offset: CGSize(width: 0, height: 1), blur: 4, color: UIColor.black.withAlphaComponent(0.3).cgColor)
            shape.fill()
            ctx.restoreGState()
            if o.highlighted {
                UIColor(argb: p.popupText).setStroke()
                shape.lineWidth = 2
                shape.stroke()
            }
            drawText(o.labels.first ?? "", center: CGPoint(x: r.midX, y: r.midY),
                     font: .systemFont(ofSize: r.height * 0.5), color: UIColor(argb: p.popupText), maxWidth: r.width * 0.9)
        case KeyboardUi.shared.OVERLAY_VARIANTS:
            UIColor(argb: p.popupBackground).setFill()
            ctx.saveGState()
            ctx.setShadow(offset: CGSize(width: 0, height: 1), blur: 4, color: UIColor.black.withAlphaComponent(0.3).cgColor)
            UIBezierPath(roundedRect: r, cornerRadius: 10).fill()
            ctx.restoreGState()
            let n = max(1, o.labels.count)
            let cellW = r.width / CGFloat(n)
            for (i, label) in o.labels.enumerated() {
                let cell = CGRect(x: r.minX + CGFloat(i) * cellW, y: r.minY, width: cellW, height: r.height)
                let selected = i == Int(o.selected)
                if selected {
                    UIColor(argb: p.popupText).setFill()
                    UIBezierPath(roundedRect: cell, cornerRadius: 8).fill()
                }
                drawText(label, center: CGPoint(x: cell.midX, y: cell.midY),
                         font: .systemFont(ofSize: min(CGFloat(p.mainSize), cell.height * 0.5)),
                         color: UIColor(argb: selected ? p.popupBackground : p.popupText), maxWidth: cellW * 0.9)
            }
        case KeyboardUi.shared.OVERLAY_CURSOR:
            drawText(o.labels.first ?? "", center: CGPoint(x: r.midX, y: r.midY),
                     font: .systemFont(ofSize: 16), color: UIColor(argb: p.spaceLabel), maxWidth: r.width)
        default:
            break
        }
    }

    /// Draws `text` centred on `center`, shrunk to fit `maxWidth` (or cut with … when `truncate`).
    private func drawText(_ text: String, center: CGPoint, font: UIFont, color: UIColor, maxWidth: CGFloat, truncate: Bool = false) {
        guard !text.isEmpty else { return }
        var f = font
        var attrs: [NSAttributedString.Key: Any] = [.font: f, .foregroundColor: color]
        var size = (text as NSString).size(withAttributes: attrs)
        var shown = text
        if size.width > maxWidth {
            if truncate {
                while shown.count > 1 && ((shown + "…") as NSString).size(withAttributes: attrs).width > maxWidth { shown.removeLast() }
                shown += "…"
            } else {
                f = f.withSize(max(8, f.pointSize * maxWidth / size.width))
                attrs[.font] = f
            }
            size = (shown as NSString).size(withAttributes: attrs)
        }
        (shown as NSString).draw(at: CGPoint(x: center.x - size.width / 2, y: center.y - size.height / 2), withAttributes: attrs)
    }

    // MARK: - touch

    private func now() -> Int64 { Int64(ProcessInfo.processInfo.systemUptime * 1000) }

    private func id(for t: UITouch, create: Bool) -> Int64? {
        let key = ObjectIdentifier(t)
        if let id = touchIDs[key] { return id }
        guard create else { return nil }
        let id = nextTouchID
        nextTouchID += 1
        touchIDs[key] = id
        return id
    }

    override func touchesBegan(_ touches: Set<UITouch>, with event: UIEvent?) {
        for t in touches.sorted(by: { $0.timestamp < $1.timestamp }) {
            guard let id = id(for: t, create: true) else { continue }
            let pt = t.location(in: self)
            session.touchDown(id: id, x: Float(pt.x), y: Float(pt.y), time: Int64(t.timestamp * 1000))
        }
        refresh()
    }

    override func touchesMoved(_ touches: Set<UITouch>, with event: UIEvent?) {
        for t in touches {
            guard let id = id(for: t, create: false) else { continue }
            let pt = t.location(in: self)
            session.touchMove(id: id, x: Float(pt.x), y: Float(pt.y), time: Int64(t.timestamp * 1000))
        }
        refresh()
    }

    override func touchesEnded(_ touches: Set<UITouch>, with event: UIEvent?) {
        for t in touches.sorted(by: { $0.timestamp < $1.timestamp }) {
            guard let id = id(for: t, create: false) else { continue }
            let pt = t.location(in: self)
            session.touchUp(id: id, x: Float(pt.x), y: Float(pt.y), time: Int64(t.timestamp * 1000))
            touchIDs[ObjectIdentifier(t)] = nil
        }
        refresh()
    }

    override func touchesCancelled(_ touches: Set<UITouch>, with event: UIEvent?) {
        for t in touches { touchIDs[ObjectIdentifier(t)] = nil }
        session.touchCancel()
        refresh()
    }

    /// Long-presses and the backspace repeat run on the session's clock (system uptime in ms, like touch times).
    private func scheduleTimer() {
        timer?.invalidate()
        timer = nil
        let at = session.nextTimerAt()
        guard at >= 0 else { return }
        let delay = max(0, Double(at - now()) / 1000)
        timer = Timer.scheduledTimer(withTimeInterval: delay, repeats: false) { [weak self] _ in
            guard let self = self else { return }
            self.session.tick(time: self.now())
            self.refresh()
        }
    }

    // MARK: - VoiceOver

    private var accessibilityCache: [UIAccessibilityElement]?

    override var accessibilityElements: [Any]? {
        get {
            if let cached = accessibilityCache { return cached }
            let elements: [UIAccessibilityElement] = session.cells().map { c in
                let e = KeyElement(accessibilityContainer: self)
                e.session = session
                e.index = c.index
                e.accessibilityLabel = c.accessibilityLabel
                e.accessibilityTraits = .keyboardKey
                e.accessibilityFrameInContainerSpace = CGRect(
                    x: CGFloat(c.left), y: CGFloat(c.top), width: CGFloat(c.right - c.left), height: CGFloat(c.bottom - c.top))
                e.surface = self
                return e
            }
            accessibilityCache = elements
            return elements
        }
        set { }
    }

    private final class KeyElement: UIAccessibilityElement {
        weak var session: KeyboardSession?
        weak var surface: KeyboardSurface?
        var index: Int32 = 0

        override func accessibilityActivate() -> Bool {
            session?.activateKey(index: index)
            surface?.refresh()
            return true
        }
    }
}
