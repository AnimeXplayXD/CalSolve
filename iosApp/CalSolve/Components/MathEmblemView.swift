import SwiftUI

/// Custom geometric mathematical emblem matching Android's `MathEmblemIcon`
/// (integral S-curve + sigma bar + coordinate axes accent) for the 3-mode switcher button.
struct MathEmblemView: View {
    var tint: Color = CalSolvePalette.textPrimary
    var accent: Color = CalSolvePalette.accent
    var size: CGFloat = 28

    var body: some View {
        Canvas { context, canvasSize in
            let w = canvasSize.width
            let h = canvasSize.height

            // Outer rounded diamond frame
            var diamond = Path()
            diamond.move(to: CGPoint(x: w * 0.5, y: h * 0.08))
            diamond.addLine(to: CGPoint(x: w * 0.92, y: h * 0.5))
            diamond.addLine(to: CGPoint(x: w * 0.5, y: h * 0.92))
            diamond.addLine(to: CGPoint(x: w * 0.08, y: h * 0.5))
            diamond.closeSubpath()
            context.stroke(diamond, with: .color(accent.opacity(0.65)), lineWidth: max(1.3, w * 0.055))

            // Stylized integral curve
            var integral = Path()
            integral.move(to: CGPoint(x: w * 0.42, y: h * 0.25))
            integral.addCurve(
                to: CGPoint(x: w * 0.34, y: h * 0.50),
                control1: CGPoint(x: w * 0.34, y: h * 0.25),
                control2: CGPoint(x: w * 0.35, y: h * 0.40)
            )
            integral.addCurve(
                to: CGPoint(x: w * 0.26, y: h * 0.75),
                control1: CGPoint(x: w * 0.33, y: h * 0.60),
                control2: CGPoint(x: w * 0.34, y: h * 0.75)
            )
            context.stroke(
                integral,
                with: .color(tint),
                style: StrokeStyle(lineWidth: max(1.8, w * 0.075), lineCap: .round, lineJoin: .round)
            )

            // Cross / delta glyph on the right
            var plus = Path()
            plus.move(to: CGPoint(x: w * 0.55, y: h * 0.42))
            plus.addLine(to: CGPoint(x: w * 0.73, y: h * 0.42))
            plus.move(to: CGPoint(x: w * 0.64, y: h * 0.33))
            plus.addLine(to: CGPoint(x: w * 0.64, y: h * 0.51))
            context.stroke(plus, with: .color(accent), style: StrokeStyle(lineWidth: max(1.6, w * 0.07), lineCap: .round))

            // Equals bars below
            var eq = Path()
            eq.move(to: CGPoint(x: w * 0.55, y: h * 0.62))
            eq.addLine(to: CGPoint(x: w * 0.73, y: h * 0.62))
            eq.move(to: CGPoint(x: w * 0.55, y: h * 0.70))
            eq.addLine(to: CGPoint(x: w * 0.73, y: h * 0.70))
            context.stroke(eq, with: .color(tint.opacity(0.9)), style: StrokeStyle(lineWidth: max(1.5, w * 0.065), lineCap: .round))
        }
        .frame(width: size, height: size)
    }
}
