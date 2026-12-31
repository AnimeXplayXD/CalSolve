import CalSolveCore
import Foundation
import UIKit

enum KeypadMode: String, CaseIterable, Identifiable {
    case classic = "Classic"
    case scientific = "Scientific"
    case canvas = "Canvas"
    var id: String { rawValue }
}

enum CanvasPaper: String, CaseIterable {
    case blank = "Blank"
    case dots = "Dots"
    case grid = "Grid"
}

enum InkBrushChoice: String, CaseIterable, Identifiable {
    case pen = "Smooth Pen"
    case pencil = "Fine Pencil"
    case marker = "Bold Marker"
    case highlighter = "Highlighter"
    case eraser = "Eraser"
    var id: String { rawValue }
}

struct StoredHistoryEntry: Codable, Identifiable, Equatable {
    let id: String
    let modeName: String
    let rawInputText: String
    let finalAnswerPlain: String
    let privateImageName: String?
    let createdAtEpochMs: Int64
}

struct PendingCapture: Identifiable {
    let id = UUID().uuidString
    let source: InputSource
    let previewImage: UIImage?
    var expressionText: String = ""
    var problemKind: ProblemKind = .unknown
}

@MainActor
final class CalSolveViewModel: ObservableObject {
    let bridge = CalSolveBridge()
    let modelManager = GemmaModelManager()
    let voiceRecorder = RamOnlyVoiceRecorder()

    @Published var keypadMode: KeypadMode = .classic
    @Published var expression: String = ""
    @Published var previewResult: String? = nil
    @Published var lastResult: SolveResult? = nil
    @Published var errorMessage: String? = nil
    @Published var secondFnActive = false

    // Apple Math Notes-style default: answer-only (`stepByStepEnabled = false`).
    @Published var stepByStepEnabled: Bool = UserDefaults.standard.bool(forKey: "stepByStepEnabled") {
        didSet { UserDefaults.standard.set(stepByStepEnabled, forKey: "stepByStepEnabled") }
    }
    @Published var angleModeDeg: Bool = UserDefaults.standard.object(forKey: "angleModeDeg") as? Bool ?? true {
        didSet {
            UserDefaults.standard.set(angleModeDeg, forKey: "angleModeDeg")
            recomputePreview()
        }
    }
    @Published var preferExactFractions: Bool = UserDefaults.standard.object(forKey: "preferExactFractions") as? Bool ?? true {
        didSet {
            UserDefaults.standard.set(preferExactFractions, forKey: "preferExactFractions")
            recomputePreview()
        }
    }

    // History (app-private JSON — zero audio paths)
    @Published var history: [StoredHistoryEntry] = []
    @Published var historyOpen = false

    // Sheets
    @Published var modeSwitcherOpen = false
    @Published var converterOpen = false
    @Published var scannerOpen = false
    @Published var photoPickerOpen = false
    @Published var aiPackSheetOpen = false
    @Published var voiceSheetOpen = false
    @Published var pendingCapture: PendingCapture? = nil
    @Published var confirmationError: String? = nil
    @Published var voiceError: String? = nil
    @Published var sharePayload: String? = nil

    // Canvas
    @Published var activeBrush: InkBrushChoice = .pen
    @Published var activeInkColor: UIColor = .white
    @Published var brushPickerVisible = false
    @Published var canvasPaper: CanvasPaper = .blank
    @Published var canvasClearCounter = 0

    // Converter
    @Published var converterCategory: UnitCategory = .length
    @Published var converterFrom: String = "km"
    @Published var converterTo: String = "m"
    @Published var converterInput: String = "1"
    @Published var converterOutput: ConversionResult? = nil
    @Published var currencyStatus: String? = nil
    @Published var currencyRefreshing = false

    private var historyURL: URL {
        let base = FileManager.default.urls(for: .applicationSupportDirectory, in: .userDomainMask)[0]
        try? FileManager.default.createDirectory(at: base, withIntermediateDirectories: true)
        return base.appendingPathComponent("history.json")
    }

    init() {
        loadHistory()
        recomputeConversion()
    }

    var currentPreferences: TogglePreferences {
        TogglePreferences(
            scientificEnabled: keypadMode == .scientific,
            converterEnabled: false,
            mathNotesEnabled: true,
            stepByStepEnabled: stepByStepEnabled,
            angleMode: angleModeDeg ? .deg : .rad,
            preferExactFractions: preferExactFractions,
            decimalPlaces: 6
        )
    }

    func appendToken(_ token: String) {
        expression += token
        errorMessage = nil
        recomputePreview()
    }

    func backspace() {
        if !expression.isEmpty { expression.removeLast() }
        errorMessage = nil
        recomputePreview()
    }

    func clearExpression() {
        expression = ""
        previewResult = nil
        lastResult = nil
        errorMessage = nil
    }

    func toggleSign() {
        let trimmed = expression.trimmingCharacters(in: .whitespaces)
        if trimmed.isEmpty {
            expression = "-"
        } else if trimmed.hasPrefix("-(") && trimmed.hasSuffix(")") {
            expression = String(trimmed.dropFirst(2).dropLast())
        } else if trimmed.hasPrefix("-") {
            expression = String(trimmed.dropFirst())
        } else {
            expression = "-(\(trimmed))"
        }
        errorMessage = nil
        recomputePreview()
    }

    func evaluate() {
        let raw = expression.trimmingCharacters(in: .whitespaces)
        guard !raw.isEmpty else { return }
        let mode: CalculatorMode = keypadMode == .scientific ? .scientific : .simple
        let prefs = TogglePreferences(
            scientificEnabled: keypadMode == .scientific,
            converterEnabled: false,
            mathNotesEnabled: true,
            stepByStepEnabled: stepByStepEnabled,
            angleMode: angleModeDeg ? .deg : .rad,
            preferExactFractions: preferExactFractions,
            decimalPlaces: 6
        )
        let outcome = bridge.solveExpression(input: raw, preferences: prefs, mode: mode, inputSource: .keypad)
        if let res = outcome.result {
            lastResult = res
            previewResult = res.finalAnswerPlain
            errorMessage = nil
            saveHistoryEntry(input: raw, answer: res.finalAnswerPlain, mode: keypadMode.rawValue, image: nil)
        } else {
            errorMessage = outcome.errorMessage ?? "Unable to evaluate expression."
        }
    }

    func selectMode(_ mode: KeypadMode) {
        keypadMode = mode
        modeSwitcherOpen = false
        brushPickerVisible = false
        errorMessage = nil
    }

    func recomputePreview() {
        let raw = expression.trimmingCharacters(in: .whitespaces)
        guard !raw.isEmpty else {
            previewResult = nil
            return
        }
        let mode: CalculatorMode = keypadMode == .scientific ? .scientific : .simple
        let outcome = bridge.solveExpression(input: raw, preferences: currentPreferences, mode: mode, inputSource: .keypad)
        previewResult = outcome.result?.finalAnswerPlain
    }

    // MARK: - Converter

    func selectConverterCategory(_ cat: UnitCategory) {
        converterCategory = cat
        currencyStatus = nil
        switch cat {
        case .length: converterFrom = "km"; converterTo = "m"
        case .area: converterFrom = "m2"; converterTo = "ft2"
        case .volume: converterFrom = "L"; converterTo = "mL"
        case .time: converterFrom = "h"; converterTo = "min"
        case .mass: converterFrom = "kg"; converterTo = "lb"
        case .speed: converterFrom = "km/h"; converterTo = "m/s"
        case .temperature: converterFrom = "C"; converterTo = "F"
        case .data: converterFrom = "GiB"; converterTo = "MiB"
        case .currency: converterFrom = "USD"; converterTo = "INR"
        default: converterFrom = "km"; converterTo = "m"
        }
        recomputeConversion()
    }

    func availableUnits() -> [UnitDef] {
        bridge.unitsFor(category: converterCategory)
    }

    func swapConverterUnits() {
        swap(&converterFrom, &converterTo)
        recomputeConversion()
    }

    func recomputeConversion() {
        let raw = converterInput.trimmingCharacters(in: .whitespaces)
        guard !raw.isEmpty else {
            converterOutput = nil
            return
        }
        let outcome = converterCategory == .currency
            ? bridge.convertCurrency(amount: raw, fromCurrency: converterFrom, toCurrency: converterTo, displayScale: 2)
            : bridge.convertUnit(value: raw, fromCode: converterFrom, toCode: converterTo, displayScale: 6)
        converterOutput = outcome.result
    }

    func refreshCurrencyRates() {
        currencyRefreshing = true
        currencyStatus = "Updating rates…"
        Task {
            do {
                if let table = try await bridge.refreshCurrencyRates() {
                    currencyStatus = "Updated (\(table.source), \(table.asOfDate))"
                } else {
                    currencyStatus = "Offline — using cached rates"
                }
            } catch {
                currencyStatus = "Offline — using cached rates"
            }
            currencyRefreshing = false
            recomputeConversion()
        }
    }

    // MARK: - Capture & Confirmation

    func onImageCaptured(_ image: UIImage, source: InputSource) {
        scannerOpen = false
        photoPickerOpen = false
        confirmationError = nil
        pendingCapture = PendingCapture(source: source, previewImage: image)
    }

    func confirmAndSolvePending(expressionText: String, kind: ProblemKind) {
        guard let capture = pendingCapture else { return }
        let trimmed = expressionText.trimmingCharacters(in: .whitespaces)
        guard !trimmed.isEmpty else { return }
        let prefs = TogglePreferences(
            scientificEnabled: true,
            converterEnabled: false,
            mathNotesEnabled: true,
            stepByStepEnabled: stepByStepEnabled,
            angleMode: angleModeDeg ? .deg : .rad,
            preferExactFractions: preferExactFractions,
            decimalPlaces: 6
        )
        let outcome = bridge.solveFromIr(
            source: capture.source,
            problemType: kind,
            normalizedExpression: trimmed,
            rawTranscriptOrText: trimmed,
            targetVariable: nil,
            givenQuantities: [],
            assumptions: [],
            confidence: nil,
            preferences: prefs
        )
        if let res = outcome.result {
            pendingCapture = nil
            confirmationError = nil
            keypadMode = res.requiresScientificToggle ? .scientific : .classic
            expression = res.inputText
            lastResult = res
            previewResult = res.finalAnswerPlain
            saveHistoryEntry(input: res.inputText, answer: res.finalAnswerPlain, mode: keypadMode.rawValue, image: capture.previewImage)
        } else {
            confirmationError = outcome.errorMessage ?? "Unable to solve expression."
        }
    }

    // MARK: - History

    func openHistoryEntry(_ entry: StoredHistoryEntry) {
        expression = entry.rawInputText
        previewResult = entry.finalAnswerPlain
        keypadMode = KeypadMode(rawValue: entry.modeName) ?? .classic
        historyOpen = false
        if keypadMode != .canvas { evaluate() }
    }

    func deleteHistoryEntry(_ entry: StoredHistoryEntry) {
        PrivateImageStore.deleteImage(relativeName: entry.privateImageName)
        history.removeAll { $0.id == entry.id }
        persistHistory()
    }

    func clearAllHistory() {
        PrivateImageStore.clearAllImages()
        history.removeAll()
        persistHistory()
    }

    // MARK: - RAM-only Voice & Privacy Lifecycle

    func openVoiceSheet() {
        voiceError = nil
        voiceSheetOpen = true
    }

    func startVoice() {
        voiceError = nil
        let res = voiceRecorder.startRecording { [weak self] in
            self?.stopVoiceAndWipeWithNotice()
        }
        if case .failure(let err) = res {
            voiceError = err.localizedDescription
        }
    }

    func stopVoiceAndWipeWithNotice() {
        if var wav = voiceRecorder.stopAndConsumeWav() {
            // Zero WAV buffer immediately until LiteRT-LM Swift package is linked on device.
            RamOnlyVoiceRecorder.wipe(&wav)
        }
        if case .ready = modelManager.state {
            voiceError = "Audio captured in RAM and wiped immediately. Link Google's LiteRT-LM Swift package in Xcode to enable on-device speech-to-ProblemIR parsing."
        } else {
            voiceError = "Audio wiped from RAM. Download Gemma 4 E2B from Offline AI Pack first."
        }
    }

    func cancelVoiceAndWipe() {
        voiceRecorder.cancelAndWipe()
        voiceError = nil
        voiceSheetOpen = false
    }

    func onAppBackgrounded() {
        voiceRecorder.cancelAndWipe()
    }

    func buildShareText() -> String {
        guard let res = lastResult else {
            return expression.isEmpty ? "CalSolve workspace" : expression
        }
        var lines = ["Problem: \(res.inputText)", "Answer: \(res.finalAnswerPlain)"]
        if stepByStepEnabled && !res.steps.isEmpty {
            lines.append("")
            lines.append("Step-by-step:")
            for step in res.steps {
                lines.append("\(step.index). \(step.title): \(step.expressionPlain)")
            }
        }
        return lines.joined(separator: "\n")
    }

    private func saveHistoryEntry(input: String, answer: String, mode: String, image: UIImage?) {
        let id = UUID().uuidString
        let relImg = image.flatMap { PrivateImageStore.savePrivateImage(entryId: id, image: $0) }
        let entry = StoredHistoryEntry(
            id: id,
            modeName: mode,
            rawInputText: input,
            finalAnswerPlain: answer,
            privateImageName: relImg,
            createdAtEpochMs: Int64(Date().timeIntervalSince1970 * 1000)
        )
        history.insert(entry, at: 0)
        persistHistory()
    }

    private func loadHistory() {
        guard let data = try? Data(contentsOf: historyURL),
              let decoded = try? JSONDecoder().decode([StoredHistoryEntry].self, from: data) else { return }
        history = decoded
    }

    private func persistHistory() {
        if let data = try? JSONEncoder().encode(history) {
            try? data.write(to: historyURL, options: [.atomic, .completeFileProtection])
        }
    }
}
