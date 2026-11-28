import UIKit

extension UIColor {
    /// From the engine's 0xAARRGGBB colour ints.
    convenience init(argb: Int32) {
        let v = UInt32(bitPattern: argb)
        self.init(
            red: CGFloat((v >> 16) & 0xFF) / 255,
            green: CGFloat((v >> 8) & 0xFF) / 255,
            blue: CGFloat(v & 0xFF) / 255,
            alpha: CGFloat((v >> 24) & 0xFF) / 255
        )
    }
}
