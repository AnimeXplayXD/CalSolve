import CalSolveCore
import CryptoKit
import Foundation

enum GemmaPackState: Equatable {
    case notInstalled
    case downloading(bytes: Int64, total: Int64)
    case verifyingChecksum
    case ready(path: String)
    case failed(message: String)
}

/// Manages the optional resumable, SHA-256-verified Gemma 4 E2B `.litertlm` download directly
/// from Hugging Face into `Application Support/models/` (excluded from iCloud backup).
///
/// The exact same `.litertlm` artifact powers both Android and iOS (Metal GPU via LiteRT-LM Swift;
/// requires devices with >= 7 GB RAM for GPU inference).
@MainActor
final class GemmaModelManager: NSObject, ObservableObject, URLSessionDownloadDelegate {
    @Published private(set) var state: GemmaPackState = .notInstalled
    @Published private(set) var partialBytes: Int64 = 0

    let repo = CalSolveBridge.Companion.shared.GEMMA_4_E2B_REPO
    let revision = CalSolveBridge.Companion.shared.GEMMA_4_E2B_REVISION
    let fileName = CalSolveBridge.Companion.shared.GEMMA_4_E2B_FILE
    let expectedSize = CalSolveBridge.Companion.shared.GEMMA_4_E2B_SIZE_BYTES
    let expectedSha256 = CalSolveBridge.Companion.shared.GEMMA_4_E2B_SHA256
    let downloadUrlString = CalSolveBridge.Companion.shared.GEMMA_4_E2B_URL

    var deviceHasSufficientRamForGpu: Bool {
        ProcessInfo.processInfo.physicalMemory >= 7_000_000_000
    }

    private var downloadTask: URLSessionDownloadTask?
    private var resumeData: Data?
    private lazy var session: URLSession = {
        let cfg = URLSessionConfiguration.default
        cfg.waitsForConnectivity = true
        return URLSession(configuration: cfg, delegate: self, delegateQueue: nil)
    }()

    private var modelsDir: URL {
        let base = FileManager.default.urls(for: .applicationSupportDirectory, in: .userDomainMask)[0]
        var dir = base.appendingPathComponent("models", isDirectory: true)
        if !FileManager.default.fileExists(atPath: dir.path) {
            try? FileManager.default.createDirectory(at: dir, withIntermediateDirectories: true)
            var values = URLResourceValues()
            values.isExcludedFromBackup = true
            try? dir.setResourceValues(values)
        }
        return dir
    }

    private var finalFileURL: URL { modelsDir.appendingPathComponent(fileName) }

    override init() {
        super.init()
        refreshInstalledState()
    }

    func refreshInstalledState() {
        if let attrs = try? FileManager.default.attributesOfItem(atPath: finalFileURL.path),
           let size = attrs[.size] as? Int64,
           size == expectedSize {
            state = .ready(path: finalFileURL.path)
        } else if case .downloading = state {
            return
        } else if case .verifyingChecksum = state {
            return
        } else {
            state = .notInstalled
        }
    }

    func startOrResume() {
        guard let url = URL(string: downloadUrlString) else {
            state = .failed(message: "Invalid Hugging Face model URL.")
            return
        }
        let task: URLSessionDownloadTask
        if let data = resumeData {
            task = session.downloadTask(withResumeData: data)
            resumeData = nil
        } else {
            task = session.downloadTask(with: url)
        }
        downloadTask = task
        state = .downloading(bytes: partialBytes, total: expectedSize)
        task.resume()
    }

    func pause() {
        downloadTask?.cancel(byProducingResumeData: { [weak self] data in
            Task { @MainActor [weak self] in
                self?.resumeData = data
                self?.partialBytes = Int64(data?.count ?? 0)
                self?.state = .notInstalled
            }
        })
        downloadTask = nil
    }

    func deletePack() {
        downloadTask?.cancel()
        downloadTask = nil
        resumeData = nil
        partialBytes = 0
        try? FileManager.default.removeItem(at: finalFileURL)
        state = .notInstalled
    }

    nonisolated func urlSession(
        _ session: URLSession,
        downloadTask: URLSessionDownloadTask,
        didWriteData bytesWritten: Int64,
        totalBytesWritten: Int64,
        totalBytesExpectedToWrite: Int64
    ) {
        let total = totalBytesExpectedToWrite > 0 ? totalBytesExpectedToWrite : CalSolveBridge.Companion.shared.GEMMA_4_E2B_SIZE_BYTES
        Task { @MainActor [weak self] in
            self?.partialBytes = totalBytesWritten
            self?.state = .downloading(bytes: totalBytesWritten, total: total)
        }
    }

    nonisolated func urlSession(
        _ session: URLSession,
        downloadTask: URLSessionDownloadTask,
        didFinishDownloadingTo location: URL
    ) {
        let fm = FileManager.default
        let base = fm.urls(for: .applicationSupportDirectory, in: .userDomainMask)[0]
        let dir = base.appendingPathComponent("models", isDirectory: true)
        try? fm.createDirectory(at: dir, withIntermediateDirectories: true)
        let fName = CalSolveBridge.Companion.shared.GEMMA_4_E2B_FILE
        let verifyingURL = dir.appendingPathComponent("\(fName).verifying")
        let dest = dir.appendingPathComponent(fName)
        try? fm.removeItem(at: verifyingURL)
        do {
            try fm.moveItem(at: location, to: verifyingURL)
        } catch {
            Task { @MainActor in
                self.state = .failed(message: error.localizedDescription)
            }
            return
        }

        Task {
            await MainActor.run { self.state = .verifyingChecksum }
            do {
                let actualHash = try Self.sha256Hex(of: verifyingURL)
                let expected = CalSolveBridge.Companion.shared.GEMMA_4_E2B_SHA256
                guard actualHash.caseInsensitiveCompare(expected) == .orderedSame else {
                    try? fm.removeItem(at: verifyingURL)
                    await MainActor.run {
                        self.state = .failed(message: "SHA-256 checksum mismatch. Please retry download.")
                    }
                    return
                }
                if fm.fileExists(atPath: dest.path) {
                    try? fm.removeItem(at: dest)
                }
                try fm.moveItem(at: verifyingURL, to: dest)
                var rv = URLResourceValues()
                rv.isExcludedFromBackup = true
                var mutableDest = dest
                try? mutableDest.setResourceValues(rv)
                await MainActor.run {
                    self.partialBytes = 0
                    self.state = .ready(path: dest.path)
                }
            } catch {
                try? fm.removeItem(at: verifyingURL)
                await MainActor.run {
                    self.state = .failed(message: error.localizedDescription)
                }
            }
        }
    }

    nonisolated func urlSession(_ session: URLSession, task: URLSessionTask, didCompleteWithError error: Error?) {
        guard let error = error as NSError?, error.code != NSURLErrorCancelled else { return }
        Task { @MainActor [weak self] in
            self?.state = .failed(message: error.localizedDescription)
        }
    }

    private nonisolated static func sha256Hex(of url: URL) throws -> String {
        let handle = try FileHandle(forReadingFrom: url)
        defer { try? handle.close() }
        var hasher = SHA256()
        while autoreleasepool(invoking: {
            let chunk = handle.readData(ofLength: 1024 * 1024)
            guard !chunk.isEmpty else { return false }
            hasher.update(data: chunk)
            return true
        }) {}
        return hasher.finalize().map { String(format: "%02x", $0) }.joined()
    }
}
