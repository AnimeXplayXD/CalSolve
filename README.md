<div align="center">

# CalSolve

**100% Offline, Privacy-First Calculator & Math Notes Solver for Android & iOS**

Modular keypads · Finger & stylus ink canvas · Camera scan & voice input · Instant answer-only default with one-tap full step-by-step derivations

[![Android CI](https://github.com/AnimeXplayXD/CalSolve/actions/workflows/android-ci.yml/badge.svg)](https://github.com/AnimeXplayXD/CalSolve/actions/workflows/android-ci.yml)
[![iOS KMP Core](https://github.com/AnimeXplayXD/CalSolve/actions/workflows/ios-kmp-check.yml/badge.svg)](https://github.com/AnimeXplayXD/CalSolve/actions/workflows/ios-kmp-check.yml)
[![iOS App Build](https://github.com/AnimeXplayXD/CalSolve/actions/workflows/ios-app-build.yml/badge.svg)](https://github.com/AnimeXplayXD/CalSolve/actions/workflows/ios-app-build.yml)
[![Release](https://img.shields.io/github/v/release/AnimeXplayXD/CalSolve?label=release)](https://github.com/AnimeXplayXD/CalSolve/releases)

</div>

---

## Why CalSolve?

Most math apps either require a cloud subscription, store your voice recordings on remote servers, or bury everyday arithmetic behind cluttered walls of buttons. **CalSolve** takes an Apple Math Notes-inspired approach while staying **100% offline, open, and deterministic**:

- **Clean by default, powerful on demand:** Opens on a minimal shaded tactile **Classic** keypad. Tap the custom geometric **Math Emblem** key to switch between **Classic**, **Scientific**, and a completely blank full-screen **Canvas**.
- **Answer-first Step-by-Step toggle:** Like Apple Math Notes, **only the answer** shows by default. Flip **Step-by-Step ON** once and both the **current answer** and **every future answer** immediately expand into a full one-go derivation (including full integration and differentiation breakdowns) rendered offline via bundled KaTeX `0.16.45`.
- **Zero LLM math hallucinations:** On-device AI (*Gemma 4 E2B*) only parses handwriting, photos, or speech into a structured, user-editable [`ProblemIR`](core/contracts/src/commonMain/kotlin/com/cal/solve/contracts/ProblemIr.kt). All actual calculations and verifications are executed deterministically by the shared Kotlin Multiplatform math engine.

---

## Features

| Capability | Details |
|---|---|
| **Modular Workspaces** | `Classic` everyday keypad, expanded `Scientific` pad (trig, logs, powers, `=`, `d/dx`, `∫`), and full-screen blank `Canvas` with top-left History button (+ left-edge swipe) and top-right Share · Brush Picker · `⋮` menu. |
| **Finger + Stylus Canvas** | Android uses **Jetpack Ink 1.0.0** (6 brushes incl. pen, pencil, marker, highlighter, dashed, eraser); iOS uses **PencilKit** (`drawingPolicy = .anyInput` for both Apple Pencil & finger). |
| **Exact Math & Calculus** | Arbitrary-precision `Rational` arithmetic (`0.1 + 0.2 = 0.3`), PEMDAS, percentages/GST/discounts, compound interest & EMI, linear & quadratic equations (real & complex roots + plug-back check), symbolic derivatives (power/product/quotient/chain/trig/exp/ln), indefinite & definite integrals (power, `1/x`, linear u-sub, integration by parts, FTC + Simpson fallback). |
| **Units & Zero-Key Currency** | Exact SI conversions (length/space, area, volume, time, mass, speed, temperature, data) + offline-first currency rates (Frankfurter API primary → `fawazahmed0/exchange-api` CDN fallback → bundled offline snapshot incl. `INR`). No API key required. |
| **Photo & Document Scan** | Android: live **CameraX 1.5.3** with EXIF-aware corner-drag crop + permissionless **Photo Picker**. iOS: **VisionKit** document camera + **`PHPickerViewController`**. |
| **RAM-Only Voice Word Problems** | No QWERTY keyboard on the calculator pad. Spoken word problems are captured strictly in RAM (`AudioRecord` / `AVAudioEngine`), **never written to disk**, and deterministically zeroed (`0x00`) on parse, cancel, dismiss, or app backgrounding. |
| **History & Private Storage** | Persistent searchable History sidebar with private thumbnails. Deleted entries remove their backing private images. |
| **Adaptive Large Screens** | Side-by-side two-pane layout on `sw600dp+` Android 17 tablets/foldables and iPads, plus height-safe compact landscape sizing. |

---

## Architecture

CalSolve shares **100% of its deterministic math engine, units, currency logic, and contracts** across Android and iOS via **Kotlin Multiplatform (KMP)**:

```mermaid
flowchart TB
    subgraph Shared["Shared Kotlin Multiplatform Core"]
        C[":core:contracts\nProblemIR · Toggles · EphemeralAudioBuffer"]
        M[":core:math-engine\nRational · Parser · Solvers · CasVerifier"]
        U[":core:units-currency\nSI Units · Offline-First Currency"]
        S[":core:shared\nCalSolveBridge → CalSolveCore.xcframework"]
        C --> M
        C --> U
        C --> S
        M --> S
        U --> S
    end

    subgraph Android["Android App (:app, API 33–37)"]
        A1["Jetpack Compose + Material 3"]
        A2["Jetpack Ink 1.0.0 · CameraX 1.5.3"]
        A3["Room · DataStore · KaTeX WebView"]
        A4["LiteRT-LM 0.16.1 + RAM AudioRecord"]
    end

    subgraph iOS["iOS App (iosApp/, iOS 17+)"]
        I1["Native SwiftUI + XcodeGen"]
        I2["PencilKit · VisionKit · PHPicker"]
        I3["App Support JSON · KaTeX WKWebView"]
        I4["CryptoKit HF Downloader · RAM AVAudioEngine"]
    end

    M --> Android
    U --> Android
    S --> iOS
```

---

## Downloads & Installation

Grab builds from the [**Releases page**](https://github.com/AnimeXplayXD/CalSolve/releases):

### Android (Android 13–17, `arm64-v8a`)
1. Download `CalSolve-vX.Y.Z-arm64-v8a.apk` (and optional `.sha256`).
2. Verify checksum if desired: `sha256sum -c CalSolve-vX.Y.Z-arm64-v8a.apk.sha256`.
3. Install the signed APK on your phone/tablet (16 KB page-size aligned, R8-shrunk ~29 MB).

### iOS (iOS 17+, `arm64`)
- Download `CalSolve-vX.Y.Z-ios-unsigned.ipa`.
- Because iOS requires Apple code signing for installation, sign and sideload it with **AltStore**, **Sideloadly**, or **Xcode** (free Apple IDs re-sign every 7 days; TestFlight/App Store distribution requires an Apple Developer Program membership).
- Developers can also grab `CalSolveCore-vX.Y.Z.xcframework.zip` directly.

### Optional Offline AI Pack (*Gemma 4 E2B*)
To stay slim and well below GitHub Releases' 2 GiB per-file asset cap, CalSolve downloads the multimodal **Gemma 4 E2B** model **once on demand directly from Hugging Face**:
- **Repo:** `litert-community/gemma-4-E2B-it-litert-lm` (`apache-2.0`, ungated)
- **File:** `gemma-4-E2B-it.litertlm` (`2,481,831,936` bytes ≈ **2.31 GiB**)
- **Verification:** Pinned commit revision + full streaming **SHA-256** verification + HTTP range resume.
- **Hardware note:** Recommended on devices with **7 GB+ RAM** for smooth GPU inference (automatic CPU fallback on Android if GPU driver declines).

---

## Tech Stack

| Layer | Android (`:app`) | iOS (`iosApp/`) |
|---|---|---|
| **Shared Logic** | Kotlin `2.2.21` Multiplatform + `ionspin/bignum 0.3.10` | Same code via `CalSolveCore.xcframework` |
| **UI Framework** | Jetpack Compose (Material 3) · `targetSdk 37` | SwiftUI · iOS 17+ |
| **Handwriting** | Jetpack Ink `1.0.0` (finger + stylus) | PencilKit (`PKCanvasView`, `.anyInput`) |
| **Camera / Photos** | CameraX `1.5.3` + Android Photo Picker | VisionKit + `PHPickerViewController` |
| **Math Rendering** | Offline KaTeX `0.16.45` in hardened `WebView` | Same shared `katex/` assets in `WKWebView` |
| **Storage** | Room `2.8.5` + DataStore + `filesDir` (`.nomedia`) | `Application Support` (excluded from iCloud backup) |
| **On-Device AI** | `LiteRT-LM 0.16.1` (OpenCL GPU / CPU) | HF downloader + `CryptoKit` *(LiteRT-LM Swift SPM linking next)* |
| **Voice Capture** | `AudioRecord` → RAM-only `EphemeralAudioBuffer` | `AVAudioEngine` → RAM-only `[UInt8]` zeroed in place |

---

## Privacy & Security Guarantees

- **Zero audio storage:** Audio bytes never touch app storage, caches, MediaStore, Photos, or cloud backups. Buffers are deterministically overwritten with zeroes after parsing, cancel, dismissal, or app backgrounding.
- **App-private images only:** Cropped scans and canvas snapshots live solely inside internal app storage (`filesDir/notebooks/` with `.nomedia` on Android; `Application Support/notebooks/` excluded from iCloud backup on iOS). Deleting a history entry deletes its image file.
- **No custom servers or tracking:** Zero analytics, zero telemetry, zero ads. Network is used strictly for optional free currency rate refreshes and optional one-time Hugging Face model download.
- **Hardened offline math rendering:** Both `WebView` (Android) and `WKWebView` (iOS) block external network loads and render strictly from bundled KaTeX `0.16.45` assets with strict CSP.
- **No secrets in git:** Android release signing uses encrypted GitHub Actions Secrets (`CALSOLVE_KEYSTORE_*`).

---

## Building from Source

### Android / Linux
```bash
# Run all KMP core + Android unit tests and build Debug + Release APKs
./gradlew \
  :core:contracts:jvmTest \
  :core:math-engine:jvmTest \
  :core:units-currency:jvmTest \
  :app:testDebugUnitTest \
  :app:testReleaseUnitTest \
  :app:assembleDebug \
  :app:assembleRelease

# Audit 16 KB ELF LOAD alignment on every bundled native .so
./scripts/check_16kb_alignment.sh app/build/outputs/apk/release/app-release-unsigned.apk
```

### iOS / macOS (Xcode + XcodeGen)
```bash
brew install xcodegen
./gradlew :core:shared:assembleCalSolveCoreReleaseXCFramework
mkdir -p iosApp/Frameworks
cp -R core/shared/build/XCFrameworks/release/CalSolveCore.xcframework iosApp/Frameworks/
cd iosApp && xcodegen generate && open CalSolve.xcodeproj
```

---

## Known Limitations & Next Steps

- **iOS `LiteRT-LM` inference linking:** `iosApp/` downloads, resumes, and SHA-256-verifies the Gemma 4 E2B `.litertlm` pack and captures RAM-only audio, but linking Google's `LiteRT-LM` Swift Package (Metal GPU speech/vision → `ProblemIR`) inside Xcode is the next step for full parity with Android.
- **Hardware testing:** Builds and unit tests run in CI (`ubuntu-latest` and `macos-latest`), while real camera, microphone, stylus, and 2.31 GiB model-inference performance still benefit from physical-device testing across Android 13–17 and iPhone 15 Pro+ hardware.

---

## Documentation

- [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) — Module boundaries, `ProblemIR` pipeline, and privacy architecture.
- [scripts/check_16kb_alignment.sh](scripts/check_16kb_alignment.sh) — Reusable 16 KB native library ELF alignment checker.
