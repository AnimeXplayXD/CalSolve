import Foundation
import UIKit

/// Stores scanned problems and ink snapshots strictly inside the app-private Application Support
/// directory with iCloud backup disabled — never touching Photos / Camera Roll.
enum PrivateImageStore {
    private static var notebooksDir: URL {
        let base = FileManager.default.urls(for: .applicationSupportDirectory, in: .userDomainMask)[0]
        var dir = base.appendingPathComponent("notebooks", isDirectory: true)
        if !FileManager.default.fileExists(atPath: dir.path) {
            try? FileManager.default.createDirectory(at: dir, withIntermediateDirectories: true)
            var values = URLResourceValues()
            values.isExcludedFromBackup = true
            try? dir.setResourceValues(values)
        }
        return dir
    }

    static func savePrivateImage(entryId: String, image: UIImage) -> String? {
        guard let data = image.jpegData(compressionQuality: 0.85) else { return nil }
        let fileName = "\(entryId).jpg"
        let url = notebooksDir.appendingPathComponent(fileName)
        do {
            try data.write(to: url, options: [.atomic, .completeFileProtection])
            return fileName
        } catch {
            return nil
        }
    }

    static func loadImage(relativeName: String?) -> UIImage? {
        guard let name = relativeName else { return nil }
        let url = notebooksDir.appendingPathComponent(name)
        return UIImage(contentsOfFile: url.path)
    }

    static func deleteImage(relativeName: String?) {
        guard let name = relativeName else { return }
        let url = notebooksDir.appendingPathComponent(name)
        try? FileManager.default.removeItem(at: url)
    }

    static func clearAllImages() {
        let dir = notebooksDir
        try? FileManager.default.removeItem(at: dir)
    }
}
