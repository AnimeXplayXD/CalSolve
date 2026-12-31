import AVFoundation
import Foundation

/// Strict RAM-only microphone capture using `AVAudioEngine` (16 kHz mono 16-bit PCM).
///
/// Privacy invariants:
/// - Zero audio files written to disk, tmp, caches, or iCloud.
/// - Deterministic zeroing (`0x00`) of PCM and WAV byte buffers on stop, cancel, dismiss, or backgrounding.
@MainActor
final class RamOnlyVoiceRecorder: ObservableObject {
    @Published private(set) var isRecording = false
    @Published private(set) var amplitude: Float = 0
    @Published private(set) var elapsedSeconds = 0

    private let maxSeconds = 45
    private let targetSampleRate: Double = 16_000
    private var engine: AVAudioEngine?
    private var pcmBytes: [UInt8] = []
    private var startDate: Date?
    private var timer: Timer?

    func startRecording(onMaxDurationReached: @escaping () -> Void) -> Result<Void, Error> {
        guard !isRecording else { return .success(()) }
        let session = AVAudioSession.sharedInstance()
        do {
            try session.setCategory(.record, mode: .measurement, options: [])
            try session.setActive(true)

            let audioEngine = AVAudioEngine()
            let input = audioEngine.inputNode
            let inputFormat = input.outputFormat(forBus: 0)
            guard let targetFormat = AVAudioFormat(
                commonFormat: .pcmFormatInt16,
                sampleRate: targetSampleRate,
                channels: 1,
                interleaved: true
            ), let converter = AVAudioConverter(from: inputFormat, to: targetFormat) else {
                return .failure(NSError(domain: "CalSolveMic", code: -1, userInfo: [NSLocalizedDescriptionKey: "Microphone audio format unavailable."]))
            }

            pcmBytes = []
            elapsedSeconds = 0
            amplitude = 0
            startDate = Date()

            input.installTap(onBus: 0, bufferSize: 1024, format: inputFormat) { [weak self] buffer, _ in
                let ratio = targetFormat.sampleRate / inputFormat.sampleRate
                let frameCapacity = AVAudioFrameCount(Double(buffer.frameLength) * ratio + 16)
                guard let outBuf = AVAudioPCMBuffer(pcmFormat: targetFormat, frameCapacity: frameCapacity) else { return }
                var error: NSError?
                var supplied = false
                converter.convert(to: outBuf, error: &error) { _, outStatus in
                    if supplied {
                        outStatus.pointee = .noDataNow
                        return nil
                    }
                    supplied = true
                    outStatus.pointee = .haveData
                    return buffer
                }
                guard error == nil, let ch = outBuf.int16ChannelData?[0] else { return }
                let count = Int(outBuf.frameLength)
                var rmsSum: Double = 0
                var chunk = [UInt8](repeating: 0, count: count * 2)
                for i in 0..<count {
                    let s = ch[i]
                    let norm = Double(s) / 32768.0
                    rmsSum += norm * norm
                    let u = UInt16(bitPattern: s)
                    chunk[i * 2] = UInt8(u & 0xFF)
                    chunk[i * 2 + 1] = UInt8((u >> 8) & 0xFF)
                }
                let rms = Float(min(1.0, sqrt(rmsSum / Double(max(1, count))) * 3.5))
                Task { @MainActor [weak self] in
                    guard let self, self.isRecording else {
                        for idx in chunk.indices { chunk[idx] = 0 }
                        return
                    }
                    let maxBytes = Int(self.targetSampleRate) * 2 * self.maxSeconds
                    if self.pcmBytes.count + chunk.count <= maxBytes {
                        self.pcmBytes.append(contentsOf: chunk)
                        self.amplitude = rms
                    } else {
                        onMaxDurationReached()
                    }
                    for idx in chunk.indices { chunk[idx] = 0 }
                }
            }

            audioEngine.prepare()
            try audioEngine.start()
            engine = audioEngine
            isRecording = true

            timer = Timer.scheduledTimer(withTimeInterval: 0.5, repeats: true) { [weak self] _ in
                Task { @MainActor [weak self] in
                    guard let self, let start = self.startDate, self.isRecording else { return }
                    let secs = Int(Date().timeIntervalSince(start))
                    self.elapsedSeconds = secs
                    if secs >= self.maxSeconds {
                        onMaxDurationReached()
                    }
                }
            }
            return .success(())
        } catch {
            cancelAndWipe()
            return .failure(error)
        }
    }

    /// Stops capture, returns an in-memory RIFF/WAVE copy, and zeroes internal PCM storage immediately.
    func stopAndConsumeWav() -> [UInt8]? {
        stopHardware()
        guard !pcmBytes.isEmpty else {
            wipePcm()
            return nil
        }
        let wav = Self.wrapPcm16Mono(pcm: pcmBytes, sampleRate: UInt32(targetSampleRate))
        wipePcm()
        return wav
    }

    func cancelAndWipe() {
        stopHardware()
        wipePcm()
        elapsedSeconds = 0
        amplitude = 0
    }

    private func stopHardware() {
        isRecording = false
        timer?.invalidate()
        timer = nil
        if let eng = engine {
            eng.inputNode.removeTap(onBus: 0)
            eng.stop()
        }
        engine = nil
        try? AVAudioSession.sharedInstance().setActive(false, options: .notifyOthersOnDeactivation)
    }

    private func wipePcm() {
        for i in pcmBytes.indices { pcmBytes[i] = 0 }
        pcmBytes.removeAll(keepingCapacity: false)
    }

    static func wipe(_ bytes: inout [UInt8]) {
        for i in bytes.indices { bytes[i] = 0 }
        bytes.removeAll(keepingCapacity: false)
    }

    private static func wrapPcm16Mono(pcm: [UInt8], sampleRate: UInt32) -> [UInt8] {
        let dataSize = UInt32(pcm.count)
        let chunkSize = 36 + dataSize
        let byteRate = sampleRate * 2
        var out: [UInt8] = []
        out.reserveCapacity(44 + pcm.count)
        func appendLE(_ v: UInt32) {
            out.append(UInt8(v & 0xFF))
            out.append(UInt8((v >> 8) & 0xFF))
            out.append(UInt8((v >> 16) & 0xFF))
            out.append(UInt8((v >> 24) & 0xFF))
        }
        func appendLE16(_ v: UInt16) {
            out.append(UInt8(v & 0xFF))
            out.append(UInt8((v >> 8) & 0xFF))
        }
        out.append(contentsOf: "RIFF".utf8)
        appendLE(chunkSize)
        out.append(contentsOf: "WAVEfmt ".utf8)
        appendLE(16)
        appendLE16(1)
        appendLE16(1)
        appendLE(sampleRate)
        appendLE(byteRate)
        appendLE16(2)
        appendLE16(16)
        out.append(contentsOf: "data".utf8)
        appendLE(dataSize)
        out.append(contentsOf: pcm)
        return out
    }
}
