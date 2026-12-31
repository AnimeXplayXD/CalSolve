import AVFoundation
import CalSolveCore
import SwiftUI
import UIKit

struct HistorySidebarView: View {
    @ObservedObject var vm: CalSolveViewModel

    var body: some View {
        NavigationStack {
            List {
                if vm.history.isEmpty {
                    Text("No saved calculations yet.")
                        .foregroundColor(CalSolvePalette.textSecondary)
                        .listRowBackground(CalSolvePalette.elevatedSheet)
                } else {
                    ForEach(vm.history) { entry in
                        Button {
                            vm.openHistoryEntry(entry)
                        } label: {
                            HStack(spacing: 12) {
                                if let img = PrivateImageStore.loadImage(relativeName: entry.privateImageName) {
                                    Image(uiImage: img)
                                        .resizable()
                                        .scaledToFill()
                                        .frame(width: 44, height: 44)
                                        .clipShape(RoundedRectangle(cornerRadius: 8))
                                }
                                VStack(alignment: .leading, spacing: 3) {
                                    Text(entry.rawInputText)
                                        .font(.subheadline.weight(.medium))
                                        .foregroundColor(CalSolvePalette.textPrimary)
                                        .lineLimit(1)
                                    Text("= \(entry.finalAnswerPlain)")
                                        .font(.caption.weight(.semibold))
                                        .foregroundColor(CalSolvePalette.accent)
                                        .lineLimit(1)
                                }
                            }
                        }
                        .listRowBackground(CalSolvePalette.cardSurface)
                        .swipeActions {
                            Button(role: .destructive) {
                                vm.deleteHistoryEntry(entry)
                            } label: {
                                Label("Delete", systemImage: "trash")
                            }
                        }
                    }
                }
            }
            .scrollContentBackground(.hidden)
            .background(CalSolvePalette.elevatedSheet)
            .navigationTitle("History")
            .toolbar {
                ToolbarItem(placement: .topBarLeading) {
                    if !vm.history.isEmpty {
                        Button("Clear", role: .destructive) { vm.clearAllHistory() }
                            .foregroundColor(CalSolvePalette.danger)
                    }
                }
                ToolbarItem(placement: .topBarTrailing) {
                    Button("Done") { vm.historyOpen = false }
                        .foregroundColor(CalSolvePalette.accent)
                }
            }
        }
    }
}

struct ModeSwitcherSheetView: View {
    @ObservedObject var vm: CalSolveViewModel

    var body: some View {
        VStack(spacing: 14) {
            Text("Choose Workspace")
                .font(.headline)
                .foregroundColor(CalSolvePalette.textPrimary)
                .padding(.top, 16)

            ForEach(KeypadMode.allCases) { mode in
                Button {
                    vm.selectMode(mode)
                } label: {
                    HStack {
                        Image(systemName: mode == .classic ? "plus.forwardslash.minus" : (mode == .scientific ? "function" : "pencil.tip"))
                            .foregroundColor(vm.keypadMode == mode ? CalSolvePalette.accent : CalSolvePalette.textSecondary)
                            .frame(width: 26)
                        VStack(alignment: .leading, spacing: 2) {
                            Text(mode.rawValue)
                                .font(.body.weight(.semibold))
                                .foregroundColor(CalSolvePalette.textPrimary)
                            Text(mode == .classic ? "Clean everyday keypad" : (mode == .scientific ? "Trig, logs, powers, d/dx & ∫" : "Blank full-screen Apple Pencil & finger canvas"))
                                .font(.caption)
                                .foregroundColor(CalSolvePalette.textSecondary)
                        }
                        Spacer()
                        if vm.keypadMode == mode {
                            Image(systemName: "checkmark.circle.fill")
                                .foregroundColor(CalSolvePalette.accent)
                        }
                    }
                    .padding(14)
                    .background(CalSolvePalette.cardSurface)
                    .overlay(
                        RoundedRectangle(cornerRadius: 16)
                            .stroke(vm.keypadMode == mode ? CalSolvePalette.accent : CalSolvePalette.hairline, lineWidth: 1)
                    )
                    .clipShape(RoundedRectangle(cornerRadius: 16))
                }
            }
            Spacer(minLength: 10)
        }
        .padding(.horizontal, 20)
        .background(CalSolvePalette.elevatedSheet)
        .presentationDetents([.height(310)])
    }
}

struct ConverterSheetView: View {
    @ObservedObject var vm: CalSolveViewModel
    private let categories: [UnitCategory] = [.length, .area, .volume, .time, .mass, .speed, .temperature, .data, .currency]

    var body: some View {
        NavigationStack {
            VStack(spacing: 14) {
                ScrollView(.horizontal, showsIndicators: false) {
                    HStack(spacing: 8) {
                        ForEach(categories, id: \.self) { cat in
                            let active = cat == vm.converterCategory
                            Button {
                                vm.selectConverterCategory(cat)
                            } label: {
                                Text(cat.displayName)
                                    .font(.caption.weight(.semibold))
                                    .padding(.horizontal, 12)
                                    .padding(.vertical, 7)
                                    .background(active ? CalSolvePalette.accentSoft : CalSolvePalette.cardSurface)
                                    .foregroundColor(active ? CalSolvePalette.accent : CalSolvePalette.textSecondary)
                                    .clipShape(Capsule())
                            }
                        }
                    }
                }

                TextField("Amount", text: $vm.converterInput)
                    .keyboardType(.decimalPad)
                    .onChange(of: vm.converterInput) { _, _ in vm.recomputeConversion() }
                    .padding(12)
                    .background(CalSolvePalette.cardSurface)
                    .foregroundColor(CalSolvePalette.textPrimary)
                    .clipShape(RoundedRectangle(cornerRadius: 14))

                HStack(spacing: 10) {
                    Picker("From", selection: $vm.converterFrom) {
                        ForEach(vm.availableUnits(), id: \.code) { u in
                            Text(u.symbol).tag(u.code)
                        }
                    }
                    .onChange(of: vm.converterFrom) { _, _ in vm.recomputeConversion() }
                    .frame(maxWidth: .infinity)
                    .background(CalSolvePalette.cardSurface)
                    .clipShape(RoundedRectangle(cornerRadius: 12))

                    Button { vm.swapConverterUnits() } label: {
                        Image(systemName: "arrow.left.arrow.right")
                            .padding(10)
                            .background(CalSolvePalette.cardSurface)
                            .foregroundColor(CalSolvePalette.accent)
                            .clipShape(Circle())
                    }

                    Picker("To", selection: $vm.converterTo) {
                        ForEach(vm.availableUnits(), id: \.code) { u in
                            Text(u.symbol).tag(u.code)
                        }
                    }
                    .onChange(of: vm.converterTo) { _, _ in vm.recomputeConversion() }
                    .frame(maxWidth: .infinity)
                    .background(CalSolvePalette.cardSurface)
                    .clipShape(RoundedRectangle(cornerRadius: 12))
                }

                if let out = vm.converterOutput {
                    VStack(alignment: .leading, spacing: 6) {
                        Text("\(out.formattedOutput) \(out.toCode)")
                            .font(.title2.weight(.semibold))
                            .foregroundColor(CalSolvePalette.accent)
                        if vm.stepByStepEnabled {
                            ForEach(out.steps, id: \.index) { s in
                                Text("\(s.index). \(s.title): \(s.expressionPlain)")
                                    .font(.caption)
                                    .foregroundColor(CalSolvePalette.textSecondary)
                            }
                        }
                    }
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .padding(14)
                    .background(CalSolvePalette.cardSurface)
                    .clipShape(RoundedRectangle(cornerRadius: 16))
                }

                if vm.converterCategory == .currency {
                    Button { vm.refreshCurrencyRates() } label: {
                        HStack {
                            if vm.currencyRefreshing { ProgressView().tint(.black) }
                            Text("Refresh Rates (No API Key)")
                                .font(.subheadline.weight(.semibold))
                        }
                        .frame(maxWidth: .infinity, minHeight: 44)
                    }
                    .buttonStyle(TactileButtonStyle(tone: .operator, cornerRadius: 14))
                    if let status = vm.currencyStatus {
                        Text(status)
                            .font(.caption)
                            .foregroundColor(CalSolvePalette.textSecondary)
                    }
                }
                Spacer()
            }
            .padding(16)
            .background(CalSolvePalette.elevatedSheet)
            .navigationTitle("Units & Currency")
            .toolbar {
                ToolbarItem(placement: .topBarTrailing) {
                    Button("Done") { vm.converterOpen = false }
                        .foregroundColor(CalSolvePalette.accent)
                }
            }
        }
    }
}

struct AiModelPackSheetView: View {
    @ObservedObject var manager: GemmaModelManager
    @Environment(\.dismiss) private var dismiss

    var body: some View {
        VStack(alignment: .leading, spacing: 14) {
            HStack {
                Image(systemName: "sparkles")
                    .foregroundColor(CalSolvePalette.accent)
                Text("Offline AI Pack")
                    .font(.title3.weight(.semibold))
                    .foregroundColor(CalSolvePalette.textPrimary)
                Spacer()
                Button("Done") { dismiss() }.foregroundColor(CalSolvePalette.accent)
            }

            VStack(alignment: .leading, spacing: 4) {
                Text("Gemma 4 E2B (Multimodal .litertlm)")
                    .font(.subheadline.weight(.semibold))
                    .foregroundColor(CalSolvePalette.textPrimary)
                Text("Repo: \(manager.repo)\nSize: \(formatGb(manager.expectedSize)) · SHA-256: \(String(manager.expectedSha256.prefix(12)))…")
                    .font(.caption)
                    .foregroundColor(CalSolvePalette.textSecondary)
                if !manager.deviceHasSufficientRamForGpu {
                    Text("Note: This device reports < 7 GB RAM — GPU inference requires >= 7 GB RAM (CPU fallback may be slower).")
                        .font(.caption2)
                        .foregroundColor(CalSolvePalette.accent)
                }
            }
            .padding(14)
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(CalSolvePalette.cardSurface)
            .clipShape(RoundedRectangle(cornerRadius: 16))

            switch manager.state {
            case .notInstalled:
                Button { manager.startOrResume() } label: {
                    Text("Download Pack (\(formatGb(manager.expectedSize)))")
                        .font(.subheadline.weight(.semibold))
                        .frame(maxWidth: .infinity, minHeight: 48)
                }
                .buttonStyle(TactileButtonStyle(tone: .operator, cornerRadius: 14))
            case .downloading(let bytes, let total):
                let frac = Double(bytes) / Double(max(1, total))
                ProgressView(value: min(1.0, max(0.0, frac)))
                    .tint(CalSolvePalette.accent)
                HStack {
                    Text("\(formatGb(bytes)) / \(formatGb(total))")
                    Spacer()
                    Text("\(Int(frac * 100))%")
                }
                .font(.caption)
                .foregroundColor(CalSolvePalette.textSecondary)
                Button { manager.pause() } label: {
                    Text("Pause")
                        .frame(maxWidth: .infinity, minHeight: 44)
                }
                .buttonStyle(TactileButtonStyle(tone: .utility, cornerRadius: 14))
            case .verifyingChecksum:
                HStack(spacing: 10) {
                    ProgressView().tint(CalSolvePalette.accent)
                    Text("Verifying SHA-256 checksum…")
                        .foregroundColor(CalSolvePalette.accent)
                }
            case .ready:
                HStack {
                    Image(systemName: "checkmark.circle.fill").foregroundColor(CalSolvePalette.success)
                    Text("Verified & saved in app-private storage").foregroundColor(CalSolvePalette.success)
                }
                .font(.subheadline.weight(.medium))
                Button { manager.deletePack() } label: {
                    Text("Delete Pack")
                        .foregroundColor(CalSolvePalette.danger)
                        .frame(maxWidth: .infinity, minHeight: 44)
                }
                .buttonStyle(TactileButtonStyle(tone: .utility, cornerRadius: 14))
            case .failed(let msg):
                Text(msg).font(.caption).foregroundColor(CalSolvePalette.danger)
                Button { manager.startOrResume() } label: {
                    Text("Retry / Resume")
                        .frame(maxWidth: .infinity, minHeight: 46)
                }
                .buttonStyle(TactileButtonStyle(tone: .operator, cornerRadius: 14))
            }

            Text("Downloaded once directly from Hugging Face and excluded from iCloud backup. Final math is always solved deterministically by CalSolveCore.")
                .font(.caption2)
                .foregroundColor(CalSolvePalette.textSecondary)
            Spacer()
        }
        .padding(20)
        .background(CalSolvePalette.elevatedSheet)
        .presentationDetents([.medium])
    }

    private func formatGb(_ bytes: Int64) -> String {
        String(format: "%.2f GB", Double(bytes) / (1024.0 * 1024.0 * 1024.0))
    }
}

struct VoiceCaptureSheetView: View {
    @ObservedObject var vm: CalSolveViewModel
    @ObservedObject var recorder: RamOnlyVoiceRecorder

    var body: some View {
        VStack(spacing: 16) {
            HStack {
                Text("Speak Math Problem")
                    .font(.headline)
                    .foregroundColor(CalSolvePalette.textPrimary)
                Spacer()
                Text("RAM-Only")
                    .font(.caption2.weight(.semibold))
                    .foregroundColor(CalSolvePalette.accent)
                    .padding(.horizontal, 8)
                    .padding(.vertical, 4)
                    .background(CalSolvePalette.accentSoft)
                    .clipShape(Capsule())
            }

            ZStack {
                Circle()
                    .fill(recorder.isRecording ? CalSolvePalette.accent.opacity(0.24) : CalSolvePalette.cardSurface)
                    .frame(width: 96, height: 96)
                    .scaleEffect(recorder.isRecording ? CGFloat(1.0 + recorder.amplitude * 0.4) : 1.0)
                    .animation(.easeOut(duration: 0.12), value: recorder.amplitude)

                Button {
                    if recorder.isRecording {
                        vm.stopVoiceAndWipeWithNotice()
                    } else {
                        AVAudioApplication.requestRecordPermission { granted in
                            Task { @MainActor in
                                if granted { vm.startVoice() }
                                else { vm.voiceError = "Microphone permission is required for voice problems." }
                            }
                        }
                    }
                } label: {
                    Image(systemName: recorder.isRecording ? "stop.fill" : "mic.fill")
                        .font(.title)
                        .frame(width: 72, height: 72)
                }
                .buttonStyle(TactileButtonStyle(tone: recorder.isRecording ? .operator : .utility, isCircular: true))
            }

            Text(recorder.isRecording ? "Listening… 0:\(String(format: "%02d", recorder.elapsedSeconds)) / 0:45" : "Tap the mic and speak your problem")
                .font(.subheadline)
                .foregroundColor(CalSolvePalette.textPrimary)

            if let err = vm.voiceError {
                Text(err)
                    .font(.caption)
                    .foregroundColor(CalSolvePalette.danger)
                    .multilineTextAlignment(.center)
            }

            Text("Audio stays strictly in memory and is zeroed immediately after stop, cancel, or backgrounding.")
                .font(.caption2)
                .foregroundColor(CalSolvePalette.textSecondary)
                .multilineTextAlignment(.center)

            Button { vm.cancelVoiceAndWipe() } label: {
                Text("Cancel & Clear")
                    .frame(maxWidth: .infinity, minHeight: 44)
            }
            .buttonStyle(TactileButtonStyle(tone: .utility, cornerRadius: 14))
        }
        .padding(20)
        .background(CalSolvePalette.elevatedSheet)
        .presentationDetents([.height(360)])
        .onDisappear { vm.voiceRecorder.cancelAndWipe() }
    }
}

struct ProblemConfirmationSheetView: View {
    @ObservedObject var vm: CalSolveViewModel
    let capture: PendingCapture
    @State private var exprText = ""
    @State private var selectedKind: ProblemKind = .unknown

    private let kinds: [(ProblemKind, String)] = [
        (.unknown, "Auto"),
        (.arithmetic, "Arithmetic"),
        (.percentage, "Percent"),
        (.linearEquation, "Linear"),
        (.quadraticEquation, "Quadratic"),
        (.derivative, "Derivative"),
        (.indefiniteIntegral, "Integral"),
        (.definiteIntegral, "Def. ∫"),
    ]

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 12) {
                Text("Confirm Problem")
                    .font(.headline)
                    .foregroundColor(CalSolvePalette.textPrimary)

                if let img = capture.previewImage {
                    Image(uiImage: img)
                        .resizable()
                        .scaledToFit()
                        .frame(maxHeight: 150)
                        .frame(maxWidth: .infinity)
                        .padding(6)
                        .background(CalSolvePalette.cardSurface)
                        .clipShape(RoundedRectangle(cornerRadius: 14))
                }

                TextField("e.g. int(x^2 + 3x, x) or 2x + 5 = 15", text: $exprText)
                    .padding(12)
                    .background(CalSolvePalette.cardSurface)
                    .foregroundColor(CalSolvePalette.textPrimary)
                    .clipShape(RoundedRectangle(cornerRadius: 14))

                ScrollView(.horizontal, showsIndicators: false) {
                    HStack(spacing: 6) {
                        ForEach(kinds, id: \.0) { kind, label in
                            Button { selectedKind = kind } label: {
                                Text(label)
                                    .font(.caption.weight(.medium))
                                    .padding(.horizontal, 10)
                                    .padding(.vertical, 6)
                                    .background(selectedKind == kind ? CalSolvePalette.accentSoft : CalSolvePalette.cardSurface)
                                    .foregroundColor(selectedKind == kind ? CalSolvePalette.accent : CalSolvePalette.textSecondary)
                                    .clipShape(Capsule())
                            }
                        }
                    }
                }

                if let err = vm.confirmationError {
                    Text(err).font(.caption).foregroundColor(CalSolvePalette.danger)
                }

                HStack(spacing: 10) {
                    Button { vm.pendingCapture = nil } label: {
                        Text("Cancel").frame(maxWidth: .infinity, minHeight: 46)
                    }
                    .buttonStyle(TactileButtonStyle(tone: .utility, cornerRadius: 14))

                    Button {
                        vm.confirmAndSolvePending(expressionText: exprText, kind: selectedKind)
                    } label: {
                        Text("Save & Solve").fontWeight(.semibold).frame(maxWidth: .infinity, minHeight: 46)
                    }
                    .buttonStyle(TactileButtonStyle(tone: .operator, cornerRadius: 14))
                    .disabled(exprText.trimmingCharacters(in: .whitespaces).isEmpty)
                }
            }
            .padding(20)
        }
        .background(CalSolvePalette.elevatedSheet)
        .onAppear {
            exprText = capture.expressionText
            selectedKind = capture.problemKind
        }
    }
}

struct ShareSheetView: UIViewControllerRepresentable {
    let items: [Any]
    func makeUIViewController(context: Context) -> UIActivityViewController {
        UIActivityViewController(activityItems: items, applicationActivities: nil)
    }
    func updateUIViewController(_ uiViewController: UIActivityViewController, context: Context) {}
}
