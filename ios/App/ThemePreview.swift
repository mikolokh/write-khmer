import SwiftUI
import KhmerCore

/// A small keyboard drawn with the theme's colours: letters with their swipe-down letters and ⌫, then ?, the
/// tinted spacebar and ⏎ (like the Android preview). Both rows are 5.5 key units wide.
struct ThemePreview: View {
    let palette: KeyPalette

    private let gap: CGFloat = 5
    private let keyHeight: CGFloat = 40
    private let pad: CGFloat = 8

    private func c(_ v: Int32) -> Color { Color(UIColor(argb: v)) }

    var body: some View {
        GeometryReader { geo in
            let inner = geo.size.width - 2 * pad
            let unit1 = (inner - 4 * gap) / 5.5 // ក ខ ស ម ⌫(1.5)
            let unit2 = (inner - 2 * gap) / 5.5 // ? space(3) ⏎(1.5)
            VStack(spacing: 6) {
                HStack(spacing: gap) {
                    letter("ក", "គ", unit1)
                    letter("ខ", "ឃ", unit1)
                    letter("ស", "ៃ", unit1)
                    letter("ម", "◌ំ", unit1)
                    function("⌫", unit1 * 1.5)
                }
                HStack(spacing: gap) {
                    function("?", unit2)
                    key(fill: c(palette.spaceKey), width: unit2 * 3) {
                        Text("ដកឃ្លា").font(.system(size: 13)).foregroundColor(c(palette.spaceLabel))
                    }
                    function("⏎", unit2 * 1.5)
                }
            }
            .padding(pad)
            .frame(width: geo.size.width, height: geo.size.height)
            .background(background)
        }
        .frame(height: 2 * keyHeight + 6 + 2 * pad)
    }

    @ViewBuilder private var background: some View {
        let stops = palette.gradient.map { c($0.int32Value) }
        if stops.count >= 2 {
            let a = Double(palette.gradientAngle) * .pi / 180
            LinearGradient(gradient: Gradient(colors: stops),
                           startPoint: UnitPoint(x: 0.5 - cos(a) / 2, y: 0.5 - sin(a) / 2),
                           endPoint: UnitPoint(x: 0.5 + cos(a) / 2, y: 0.5 + sin(a) / 2))
        } else {
            c(palette.background)
        }
    }

    private func letter(_ main: String, _ sub: String, _ width: CGFloat) -> some View {
        key(fill: c(palette.key), width: width) {
            VStack(spacing: 0) {
                Text(main).font(.system(size: 18)).foregroundColor(c(palette.main))
                Text(sub).font(.system(size: 10)).foregroundColor(c(palette.sub))
            }
        }
    }

    private func function(_ label: String, _ width: CGFloat) -> some View {
        key(fill: c(palette.functionKey), width: width) {
            Text(label).font(.system(size: 15)).foregroundColor(c(palette.main))
        }
    }

    private func key<Content: View>(fill: Color, width: CGFloat, @ViewBuilder content: () -> Content) -> some View {
        let radius = CGFloat(palette.cornerRadius)
        let hasShadow = UInt32(bitPattern: palette.shadow) >> 24 != 0 && palette.shadowOffsetY != 0
        return ZStack {
            if hasShadow {
                RoundedRectangle(cornerRadius: radius).fill(c(palette.shadow)).offset(y: CGFloat(palette.shadowOffsetY))
            }
            RoundedRectangle(cornerRadius: radius).fill(fill)
            if palette.borderWidth > 0 {
                RoundedRectangle(cornerRadius: radius).stroke(c(palette.border), lineWidth: CGFloat(palette.borderWidth))
            }
            content()
        }
        .frame(width: max(0, width), height: keyHeight)
    }
}
