import SwiftUI
import UIKit

enum CalSolvePalette {
    static let background = Color(red: 0.047, green: 0.047, blue: 0.055)
    static let elevatedSheet = Color(red: 0.11, green: 0.11, blue: 0.125)
    static let cardSurface = Color(red: 0.145, green: 0.145, blue: 0.165)
    static let hairline = Color.white.opacity(0.09)
    static let textPrimary = Color(red: 0.96, green: 0.96, blue: 0.97)
    static let textSecondary = Color(red: 0.60, green: 0.60, blue: 0.64)
    static let accent = Color(red: 1.0, green: 0.624, blue: 0.039)
    static let accentSoft = Color(red: 1.0, green: 0.624, blue: 0.039).opacity(0.16)
    static let success = Color(red: 0.188, green: 0.820, blue: 0.345)
    static let danger = Color(red: 1.0, green: 0.271, blue: 0.227)
}

enum TactileTone {
    case digit
    case utility
    case scientific
    case `operator`
    case operatorActive
    case modeSwitcher
    case glassIcon

    var topColor: Color {
        switch self {
        case .digit: return Color(red: 0.22, green: 0.22, blue: 0.24)
        case .utility: return Color(red: 0.39, green: 0.39, blue: 0.42)
        case .scientific: return Color(red: 0.17, green: 0.17, blue: 0.195)
        case .operator: return Color(red: 1.0, green: 0.66, blue: 0.10)
        case .operatorActive: return Color(red: 0.98, green: 0.98, blue: 0.99)
        case .modeSwitcher: return Color(red: 0.24, green: 0.25, blue: 0.29)
        case .glassIcon: return Color(red: 0.18, green: 0.18, blue: 0.20).opacity(0.88)
        }
    }

    var bottomColor: Color {
        switch self {
        case .digit: return Color(red: 0.15, green: 0.15, blue: 0.165)
        case .utility: return Color(red: 0.29, green: 0.29, blue: 0.32)
        case .scientific: return Color(red: 0.115, green: 0.115, blue: 0.135)
        case .operator: return Color(red: 0.88, green: 0.50, blue: 0.0)
        case .operatorActive: return Color(red: 0.88, green: 0.88, blue: 0.91)
        case .modeSwitcher: return Color(red: 0.16, green: 0.17, blue: 0.20)
        case .glassIcon: return Color(red: 0.12, green: 0.12, blue: 0.14).opacity(0.88)
        }
    }

    var foreground: Color {
        switch self {
        case .operatorActive: return CalSolvePalette.accent
        case .utility: return Color(red: 0.06, green: 0.06, blue: 0.07)
        default: return CalSolvePalette.textPrimary
        }
    }
}

struct TactileButtonStyle: ButtonStyle {
    let tone: TactileTone
    var cornerRadius: CGFloat = 999
    var isCircular: Bool = false

    func makeBody(configuration: Configuration) -> some View {
        let shape = RoundedRectangle(cornerRadius: isCircular ? 999 : cornerRadius, style: .continuous)
        configuration.label
            .foregroundColor(tone.foreground)
            .background(
                ZStack {
                    shape.fill(
                        LinearGradient(
                            colors: [tone.topColor, tone.bottomColor],
                            startPoint: .top,
                            endPoint: .bottom
                        )
                    )
                    shape.strokeBorder(
                        LinearGradient(
                            colors: [Color.white.opacity(0.24), Color.white.opacity(0.03)],
                            startPoint: .top,
                            endPoint: .bottom
                        ),
                        lineWidth: 0.8
                    )
                }
            )
            .shadow(color: Color.black.opacity(configuration.isPressed ? 0.18 : 0.42), radius: configuration.isPressed ? 2 : 7, x: 0, y: configuration.isPressed ? 1 : 4)
            .scaleEffect(configuration.isPressed ? 0.94 : 1.0)
            .animation(.spring(response: 0.22, dampingFraction: 0.65), value: configuration.isPressed)
            .onChange(of: configuration.isPressed) { _, pressed in
                if pressed {
                    UIImpactFeedbackGenerator(style: .light).impactOccurred()
                }
            }
    }
}
