import UIKit

// Native extensions use system fonts for Dynamic Type and the same ink and paper as the shared screens.
struct LakeColors {
    let dark: Bool

    init(_ preference: String? = nil, systemDark: Bool) {
        switch preference {
        case "DARK": dark = true
        case "LIGHT": dark = false
        default: dark = systemDark
        }
    }

    var paper: UIColor { dark ? rgb(0x0C2121) : rgb(0xFCF7ED) }
    var ink: UIColor { dark ? rgb(0xF7F3E9) : rgb(0x152F2B) }
    var secondary: UIColor { dark ? rgb(0xABC2BC) : rgb(0x576961) }
    var accent: UIColor { dark ? rgb(0x9CE3C8) : rgb(0x0D5849) }
    var forest: UIColor { rgb(0x0D302D) }
    var amber: UIColor { rgb(0xFFD698) }
    var cream: UIColor { rgb(0xFFFAEF) }

    static let adaptiveAccent = UIColor { traits in
        LakeColors(systemDark: traits.userInterfaceStyle == .dark).accent
    }

    private func rgb(_ hex: Int) -> UIColor {
        UIColor(red: CGFloat((hex >> 16) & 255) / 255, green: CGFloat((hex >> 8) & 255) / 255,
                blue: CGFloat(hex & 255) / 255, alpha: 1)
    }
}
