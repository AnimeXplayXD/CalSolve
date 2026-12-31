import CalSolveCore
import SwiftUI

struct MainWorkspaceView: View {
    @ObservedObject var vm: CalSolveViewModel
    @State private var canvasHasStrokes = false
    @State private var snapshotProvider: (() -> UIImage?)? = nil
    @State private var shareItems: [Any]? = nil

    var body: some View {
        ZStack {
            CalSolvePalette.background.ignoresSafeArea()

            if vm.keypadMode == .canvas {
                ZStack {
                    canvasPaperBackground
                    CanvasPencilView(
                        activeBrush: vm.activeBrush,
                        activeColor: vm.activeInkColor,
                        clearSignal: vm.canvasClearCounter,
                        onHasStrokesChanged: { canvasHasStrokes = $0 },
                        onRegisterSnapshot: { snapshotProvider = $0 }
                    )
                    .ignoresSafeArea()

                    if vm.brushPickerVisible {
                        Color.clear
                            .contentShape(Rectangle())
                            .ignoresSafeArea()
                            .onTapGesture { vm.brushPickerVisible = false }
                        VStack {
                            Spacer()
                            brushToolbar
                                .padding(.bottom, 24)
                        }
                    }

                    if canvasHasStrokes {
                        VStack {
                            Spacer()
                            HStack {
                                Spacer()
                                Button {
                                    let img = snapshotProvider?()
                                    if let img { vm.onImageCaptured(img, source: .handwritingInk) }
                                } label: {
                                    HStack(spacing: 6) {
                                        Image(systemName: "sparkles")
                                        Text("Solve").fontWeight(.semibold)
                                    }
                                    .padding(.horizontal, 18)
                                    .padding(.vertical, 12)
                                }
                                .buttonStyle(TactileButtonStyle(tone: .operator, cornerRadius: 999))
                                .padding(.trailing, 20)
                                .padding(.bottom, vm.brushPickerVisible ? 96 : 24)
                            }
                        }
                    }

                    VStack {
                        topActionBar
                        Spacer()
                    }
                }
            } else {
                VStack(spacing: 0) {
                    topActionBar
                    GeometryReader { geo in
                        let isWide = geo.size.width >= 600
                        let showSteps = vm.stepByStepEnabled && vm.lastResult != nil
                        if isWide {
                            HStack(spacing: 18) {
                                VStack(spacing: 8) {
                                    if showSteps, let res = vm.lastResult {
                                        stepCard(res)
                                    } else {
                                        Spacer()
                                    }
                                    readoutPanel
                                }
                                .frame(maxWidth: .infinity)
                                keypadSection(compact: geo.size.height < 600)
                                    .frame(maxWidth: 440)
                            }
                            .padding(.horizontal, 14)
                            .padding(.bottom, 12)
                        } else {
                            VStack(spacing: 8) {
                                if showSteps, let res = vm.lastResult {
                                    stepCard(res)
                                } else {
                                    Spacer()
                                }
                                readoutPanel
                                keypadSection(compact: geo.size.height < 600)
                            }
                            .padding(.horizontal, 14)
                            .padding(.bottom, 12)
                        }
                    }
                }
            }
        }
        .sheet(isPresented: $vm.historyOpen) { HistorySidebarView(vm: vm) }
        .sheet(isPresented: $vm.modeSwitcherOpen) { ModeSwitcherSheetView(vm: vm) }
        .sheet(isPresented: $vm.converterOpen) { ConverterSheetView(vm: vm) }
        .sheet(isPresented: $vm.aiPackSheetOpen) { AiModelPackSheetView(manager: vm.modelManager) }
        .sheet(isPresented: $vm.voiceSheetOpen) { VoiceCaptureSheetView(vm: vm, recorder: vm.voiceRecorder) }
        .sheet(item: $vm.pendingCapture) { cap in ProblemConfirmationSheetView(vm: vm, capture: cap) }
        .fullScreenCover(isPresented: $vm.scannerOpen) {
            DocumentScannerView(
                onScanned: { vm.onImageCaptured($0, source: .cameraImage) },
                onDismiss: { vm.scannerOpen = false }
            )
        }
        .sheet(isPresented: $vm.photoPickerOpen) {
            PhotoPickerView(
                onPicked: { vm.onImageCaptured($0, source: .cameraImage) },
                onDismiss: { vm.photoPickerOpen = false }
            )
        }
        .sheet(isPresented: Binding(get: { shareItems != nil }, set: { if !$0 { shareItems = nil } })) {
            if let items = shareItems { ShareSheetView(items: items) }
        }
    }

    private var topActionBar: some View {
        HStack {
            Button { vm.historyOpen = true } label: {
                Image(systemName: "line.3.horizontal")
                    .font(.body.weight(.semibold))
                    .frame(width: 42, height: 42)
            }
            .buttonStyle(TactileButtonStyle(tone: .glassIcon, isCircular: true))

            Spacer()

            HStack(spacing: 10) {
                Button {
                    if vm.keypadMode == .canvas, let img = snapshotProvider?() {
                        shareItems = [img]
                    } else {
                        shareItems = [vm.buildShareText()]
                    }
                } label: {
                    Image(systemName: "square.and.arrow.up")
                        .font(.body.weight(.medium))
                        .frame(width: 42, height: 42)
                }
                .buttonStyle(TactileButtonStyle(tone: .glassIcon, isCircular: true))

                if vm.keypadMode == .canvas {
                    Button { vm.brushPickerVisible.toggle() } label: {
                        Image(systemName: "pencil.tip.crop.circle")
                            .font(.title3)
                            .foregroundColor(CalSolvePalette.accent)
                            .frame(width: 42, height: 42)
                    }
                    .buttonStyle(TactileButtonStyle(tone: .glassIcon, isCircular: true))
                }

                Menu {
                    Button(vm.stepByStepEnabled ? "Step-by-Step: ON" : "Step-by-Step: OFF") {
                        vm.stepByStepEnabled.toggle()
                    }
                    Button("Units & Currency Converter") { vm.converterOpen = true }
                    Button("Scan Problem (Camera)") { vm.scannerOpen = true }
                    Button("Pick Problem Photo") { vm.photoPickerOpen = true }
                    Button("Speak Problem (Mic)") { vm.openVoiceSheet() }
                    Button("Offline AI Pack (Gemma 4)") { vm.aiPackSheetOpen = true }
                    Divider()
                    Button("Angle Mode: \(vm.angleModeDeg ? "DEG" : "RAD")") { vm.angleModeDeg.toggle() }
                    Button("Exact Fractions: \(vm.preferExactFractions ? "ON" : "OFF")") { vm.preferExactFractions.toggle() }
                    if vm.keypadMode == .canvas {
                        Divider()
                        Button("Paper: \(vm.canvasPaper.rawValue)") {
                            let all = CanvasPaper.allCases
                            let idx = all.firstIndex(of: vm.canvasPaper) ?? 0
                            vm.canvasPaper = all[(idx + 1) % all.count]
                        }
                        Button("Clear Canvas", role: .destructive) { vm.canvasClearCounter += 1 }
                        Button("Back to Classic Keypad") { vm.selectMode(.classic) }
                    }
                } label: {
                    Image(systemName: "ellipsis")
                        .rotationEffect(.degrees(90))
                        .font(.body.weight(.semibold))
                        .frame(width: 42, height: 42)
                        .foregroundColor(CalSolvePalette.textPrimary)
                        .background(Circle().fill(CalSolvePalette.cardSurface.opacity(0.9)))
                        .overlay(Circle().stroke(CalSolvePalette.hairline, lineWidth: 0.8))
                }
            }
        }
        .padding(.horizontal, 16)
        .padding(.vertical, 8)
    }

    private func stepCard(_ res: SolveResult) -> some View {
        StepSheetWebView(result: res)
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .padding(.horizontal, 4)
    }

    private var readoutPanel: some View {
        let showingInlineSteps = vm.stepByStepEnabled && vm.lastResult != nil
        return VStack(alignment: .trailing, spacing: 6) {
            if !showingInlineSteps {
                ScrollView(.horizontal, showsIndicators: false) {
                    Text(vm.expression.isEmpty ? "0" : vm.expression)
                        .font(.system(size: vm.expression.count > 18 ? 30 : 50, weight: .light))
                        .foregroundColor(vm.expression.isEmpty ? CalSolvePalette.textSecondary.opacity(0.5) : CalSolvePalette.textPrimary)
                        .lineLimit(1)
                }
                .frame(maxWidth: .infinity, alignment: .trailing)
            }

            HStack {
                Button { vm.stepByStepEnabled.toggle() } label: {
                    HStack(spacing: 5) {
                        Image(systemName: "sparkles").font(.caption)
                        Text(vm.stepByStepEnabled ? "Steps ON" : "Steps OFF").font(.caption.weight(.semibold))
                    }
                    .padding(.horizontal, 10)
                    .padding(.vertical, 5)
                    .background(vm.stepByStepEnabled ? CalSolvePalette.accentSoft : CalSolvePalette.cardSurface)
                    .foregroundColor(vm.stepByStepEnabled ? CalSolvePalette.accent : CalSolvePalette.textSecondary)
                    .clipShape(Capsule())
                }
                Spacer()
                if let err = vm.errorMessage {
                    Text(err).font(.caption).foregroundColor(CalSolvePalette.danger).lineLimit(1)
                } else if !showingInlineSteps, let prev = vm.previewResult {
                    Text("= \(prev)").font(.title3).foregroundColor(CalSolvePalette.textSecondary).lineLimit(1)
                }
            }
        }
        .padding(.horizontal, 6)
    }

    private func keypadSection(compact: Bool) -> some View {
        Group {
            if vm.keypadMode == .scientific {
                scientificPad(rowHeight: compact ? 38 : 48)
            } else {
                classicPad(rowHeight: compact ? 50 : 68)
            }
        }
    }

    private func classicPad(rowHeight: CGFloat) -> some View {
        let gap: CGFloat = 10
        return VStack(spacing: gap) {
            HStack(spacing: gap) {
                key("AC", .utility, rowHeight) { vm.clearExpression() }
                keyIcon("delete.left", .utility, rowHeight) { vm.backspace() }
                key("%", .utility, rowHeight) { vm.appendToken("%") }
                key("÷", .operator, rowHeight) { vm.appendToken("/") }
            }
            HStack(spacing: gap) {
                key("7", .digit, rowHeight) { vm.appendToken("7") }
                key("8", .digit, rowHeight) { vm.appendToken("8") }
                key("9", .digit, rowHeight) { vm.appendToken("9") }
                key("×", .operator, rowHeight) { vm.appendToken("*") }
            }
            HStack(spacing: gap) {
                key("4", .digit, rowHeight) { vm.appendToken("4") }
                key("5", .digit, rowHeight) { vm.appendToken("5") }
                key("6", .digit, rowHeight) { vm.appendToken("6") }
                key("−", .operator, rowHeight) { vm.appendToken("-") }
            }
            HStack(spacing: gap) {
                key("1", .digit, rowHeight) { vm.appendToken("1") }
                key("2", .digit, rowHeight) { vm.appendToken("2") }
                key("3", .digit, rowHeight) { vm.appendToken("3") }
                key("+", .operator, rowHeight) { vm.appendToken("+") }
            }
            HStack(spacing: gap) {
                modeKey(rowHeight)
                key("0", .digit, rowHeight) { vm.appendToken("0") }
                key(".", .digit, rowHeight) { vm.appendToken(".") }
                key("=", .operator, rowHeight) { vm.evaluate() }
            }
        }
    }

    private func scientificPad(rowHeight: CGFloat) -> some View {
        let gap: CGFloat = 7
        return VStack(spacing: gap) {
            HStack(spacing: gap) {
                sciKey(vm.secondFnActive ? "2nd*" : "2nd", rowHeight, active: vm.secondFnActive) { vm.secondFnActive.toggle() }
                sciKey(vm.angleModeDeg ? "DEG" : "RAD", rowHeight) { vm.angleModeDeg.toggle() }
                sciKey("(", rowHeight) { vm.appendToken("(") }
                sciKey(")", rowHeight) { vm.appendToken(")") }
                sciKey("x", rowHeight) { vm.appendToken("x") }
            }
            HStack(spacing: gap) {
                sciKey(vm.secondFnActive ? "asin" : "sin", rowHeight) { vm.appendToken(vm.secondFnActive ? "asin(" : "sin(") }
                sciKey(vm.secondFnActive ? "acos" : "cos", rowHeight) { vm.appendToken(vm.secondFnActive ? "acos(" : "cos(") }
                sciKey(vm.secondFnActive ? "atan" : "tan", rowHeight) { vm.appendToken(vm.secondFnActive ? "atan(" : "tan(") }
                sciKey(vm.secondFnActive ? "e^x" : "ln", rowHeight) { vm.appendToken(vm.secondFnActive ? "exp(" : "ln(") }
                sciKey(vm.secondFnActive ? "10^x" : "log", rowHeight) { vm.appendToken(vm.secondFnActive ? "10^(" : "log(") }
            }
            HStack(spacing: gap) {
                sciKey(vm.secondFnActive ? "x²" : "√", rowHeight) { vm.appendToken(vm.secondFnActive ? "^2" : "sqrt(") }
                sciKey("xʸ", rowHeight) { vm.appendToken("^") }
                sciKey("π", rowHeight) { vm.appendToken("pi") }
                sciKey("d/dx", rowHeight) { vm.appendToken("d/dx(") }
                sciKey("∫", rowHeight) { vm.appendToken("int(") }
            }
            HStack(spacing: gap) {
                key("AC", .utility, rowHeight, fontSize: 15) { vm.clearExpression() }
                keyIcon("delete.left", .utility, rowHeight) { vm.backspace() }
                key("±", .utility, rowHeight, fontSize: 18) { vm.toggleSign() }
                key("%", .utility, rowHeight, fontSize: 18) { vm.appendToken("%") }
                key("÷", .operator, rowHeight, fontSize: 22) { vm.appendToken("/") }
            }
            HStack(spacing: gap) {
                key("x!", .scientific, rowHeight, fontSize: 15) { vm.appendToken("!") }
                key("7", .digit, rowHeight, fontSize: 20) { vm.appendToken("7") }
                key("8", .digit, rowHeight, fontSize: 20) { vm.appendToken("8") }
                key("9", .digit, rowHeight, fontSize: 20) { vm.appendToken("9") }
                key("×", .operator, rowHeight, fontSize: 22) { vm.appendToken("*") }
            }
            HStack(spacing: gap) {
                key("e", .scientific, rowHeight, fontSize: 16) { vm.appendToken("e") }
                key("4", .digit, rowHeight, fontSize: 20) { vm.appendToken("4") }
                key("5", .digit, rowHeight, fontSize: 20) { vm.appendToken("5") }
                key("6", .digit, rowHeight, fontSize: 20) { vm.appendToken("6") }
                key("−", .operator, rowHeight, fontSize: 22) { vm.appendToken("-") }
            }
            HStack(spacing: gap) {
                key("=", .scientific, rowHeight, fontSize: 18) { vm.appendToken("=") }
                key("1", .digit, rowHeight, fontSize: 20) { vm.appendToken("1") }
                key("2", .digit, rowHeight, fontSize: 20) { vm.appendToken("2") }
                key("3", .digit, rowHeight, fontSize: 20) { vm.appendToken("3") }
                key("+", .operator, rowHeight, fontSize: 22) { vm.appendToken("+") }
            }
            HStack(spacing: gap) {
                modeKey(rowHeight)
                key(",", .scientific, rowHeight, fontSize: 18) { vm.appendToken(", ") }
                key("0", .digit, rowHeight, fontSize: 20) { vm.appendToken("0") }
                key(".", .digit, rowHeight, fontSize: 20) { vm.appendToken(".") }
                key("=", .operator, rowHeight, fontSize: 22) { vm.evaluate() }
            }
        }
    }

    private func key(_ title: String, _ tone: TactileTone, _ height: CGFloat, fontSize: CGFloat = 26, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            Text(title)
                .font(.system(size: fontSize, weight: tone == .operator ? .medium : .regular))
                .frame(maxWidth: .infinity, minHeight: height)
        }
        .buttonStyle(TactileButtonStyle(tone: tone, cornerRadius: height / 2))
    }

    private func keyIcon(_ name: String, _ tone: TactileTone, _ height: CGFloat, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            Image(systemName: name)
                .font(.system(size: 19, weight: .medium))
                .frame(maxWidth: .infinity, minHeight: height)
        }
        .buttonStyle(TactileButtonStyle(tone: tone, cornerRadius: height / 2))
    }

    private func sciKey(_ title: String, _ height: CGFloat, active: Bool = false, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            Text(title)
                .font(.system(size: 13, weight: .medium))
                .frame(maxWidth: .infinity, minHeight: height)
        }
        .buttonStyle(TactileButtonStyle(tone: active ? .operatorActive : .scientific, cornerRadius: height / 2))
    }

    private func modeKey(_ height: CGFloat) -> some View {
        Button { vm.modeSwitcherOpen = true } label: {
            MathEmblemView(size: height < 52 ? 22 : 28)
                .frame(maxWidth: .infinity, minHeight: height)
        }
        .buttonStyle(TactileButtonStyle(tone: .modeSwitcher, cornerRadius: height / 2))
    }

    private var brushToolbar: some View {
        HStack(spacing: 10) {
            ForEach(InkBrushChoice.allCases) { brush in
                let active = brush == vm.activeBrush
                Button { vm.activeBrush = brush } label: {
                    Text(brush == .eraser ? "Eraser" : brush.rawValue.components(separatedBy: " ").last ?? brush.rawValue)
                        .font(.caption.weight(.semibold))
                        .padding(.horizontal, 10)
                        .padding(.vertical, 8)
                        .background(active ? CalSolvePalette.accentSoft : CalSolvePalette.cardSurface)
                        .foregroundColor(active ? CalSolvePalette.accent : CalSolvePalette.textSecondary)
                        .clipShape(Capsule())
                }
            }
        }
        .padding(8)
        .background(CalSolvePalette.elevatedSheet.opacity(0.95))
        .overlay(Capsule().stroke(CalSolvePalette.hairline, lineWidth: 0.8))
        .clipShape(Capsule())
    }

    private var canvasPaperBackground: some View {
        Canvas { context, size in
            switch vm.canvasPaper {
            case .blank:
                break
            case .dots:
                let step: CGFloat = 28
                for x in stride(from: step, to: size.width, by: step) {
                    for y in stride(from: step, to: size.height, by: step) {
                        context.fill(Path(ellipseIn: CGRect(x: x - 1, y: y - 1, width: 2, height: 2)), with: .color(.white.opacity(0.14)))
                    }
                }
            case .grid:
                let step: CGFloat = 32
                var path = Path()
                for x in stride(from: step, to: size.width, by: step) {
                    path.move(to: CGPoint(x: x, y: 0)); path.addLine(to: CGPoint(x: x, y: size.height))
                }
                for y in stride(from: step, to: size.height, by: step) {
                    path.move(to: CGPoint(x: 0, y: y)); path.addLine(to: CGPoint(x: size.width, y: y))
                }
                context.stroke(path, with: .color(.white.opacity(0.08)), lineWidth: 0.6)
            }
        }
        .ignoresSafeArea()
    }
}
