import PencilKit
import SwiftUI

/// Native PencilKit full-screen canvas accepting BOTH Apple Pencil and finger (`.anyInput`).
struct CanvasPencilView: UIViewRepresentable {
    let activeBrush: InkBrushChoice
    let activeColor: UIColor
    let clearSignal: Int
    let onHasStrokesChanged: (Bool) -> Void
    let onRegisterSnapshot: (@escaping () -> UIImage?) -> Void

    func makeCoordinator() -> Coordinator { Coordinator(onHasStrokesChanged: onHasStrokesChanged) }

    func makeUIView(context: Context) -> PKCanvasView {
        let canvas = PKCanvasView()
        canvas.drawingPolicy = .anyInput
        canvas.backgroundColor = .clear
        canvas.isOpaque = false
        canvas.overrideUserInterfaceStyle = .dark
        canvas.delegate = context.coordinator
        context.coordinator.lastClearSignal = clearSignal
        applyTool(to: canvas)
        onRegisterSnapshot { [weak canvas] in
            guard let canvas, !canvas.drawing.bounds.isEmpty else { return nil }
            let bounds = canvas.drawing.bounds.insetBy(dx: -24, dy: -24)
            return canvas.drawing.image(from: bounds, scale: UIScreen.main.scale)
        }
        return canvas
    }

    func updateUIView(_ canvas: PKCanvasView, context: Context) {
        if context.coordinator.lastClearSignal != clearSignal {
            context.coordinator.lastClearSignal = clearSignal
            canvas.drawing = PKDrawing()
            onHasStrokesChanged(false)
        }
        applyTool(to: canvas)
    }

    private func applyTool(to canvas: PKCanvasView) {
        switch activeBrush {
        case .pen:
            canvas.tool = PKInkingTool(.pen, color: activeColor, width: 5)
        case .pencil:
            canvas.tool = PKInkingTool(.pencil, color: activeColor, width: 3.5)
        case .marker:
            canvas.tool = PKInkingTool(.marker, color: activeColor, width: 14)
        case .highlighter:
            canvas.tool = PKInkingTool(.marker, color: activeColor.withAlphaComponent(0.35), width: 24)
        case .eraser:
            canvas.tool = PKEraserTool(.vector)
        }
    }

    final class Coordinator: NSObject, PKCanvasViewDelegate {
        var lastClearSignal = 0
        let onHasStrokesChanged: (Bool) -> Void

        init(onHasStrokesChanged: @escaping (Bool) -> Void) {
            self.onHasStrokesChanged = onHasStrokesChanged
        }

        func canvasViewDrawingDidChange(_ canvasView: PKCanvasView) {
            onHasStrokesChanged(!canvasView.drawing.strokes.isEmpty)
        }
    }
}
