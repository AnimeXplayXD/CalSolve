# CalSolve (`com.cal.solve`)

100% offline Android calculator & Math Notes-style problem solver featuring modular toggles, instant answer-only defaults, and an optional dedicated **Step-by-Step** toggle that reveals complete one-go derivations (including full integration & differentiation breakdowns) for both the current answer and every answer after.

## Status — Android Complete + iOS Phase 1 (KMP Shared Core) Complete
- [x] **`:core:contracts` (KMP)** — `ProblemIR`, toggle preferences (`stepByStepEnabled = false` default), zero-audio-storage Notebook workspace schemas, RAM-only `EphemeralAudioBuffer` (`PlatformLock` `expect/actual` for JVM & iOS), pinned Hugging Face model-pack contracts.
- [x] **`:core:math-engine` (KMP)** — Pure Kotlin Multiplatform exact arithmetic (`com.ionspin.kotlin:bignum:0.3.10`), safe AST & recursive-descent parser (no `eval()`), PEMDAS arithmetic, percentages/GST/discount/compound interest/EMI, linear & quadratic equations, symbolic derivatives (power/product/quotient/chain/trig/exp/ln), indefinite & definite integrals (power/reciprocal/u-sub/integration by parts/FTC + Simpson fallback), and numeric/derivative verification.
- [x] **`:core:units-currency` (KMP)** — Exact SI conversions + zero-cost, no-key offline-first currency rates (Frankfurter API primary + `fawazahmed0/exchange-api` CDN fallback + bundled offline snapshot) with native `HttpURLConnection` (JVM/Android) and `NSURLSession` (iOS) `expect/actual`.
- [x] **`:core:shared` (iOS Phase 1)** — Umbrella KMP module exporting `CalSolveCore.xcframework` (`iosArm64` + `iosSimulatorArm64`) with macOS CI workflow (`.github/workflows/ios-kmp-check.yml`).
- [x] **`:app` (Milestones 2–5)** — Apple-inspired tactile Compose UI (`Classic` / `Scientific` / full-screen `Canvas`), Jetpack Ink `1.0.0`, offline KaTeX `0.16.45` WebView, CameraX `1.5.3` + Photo Picker + app-private `.webp` storage, resumable SHA-256 Gemma 4 E2B HF downloader + `LiteRT-LM 0.16.1`, RAM-only `AudioRecord` mic, **Android 17 (`compileSdk/targetSdk = 37`)**, adaptive `sw600dp+` two-pane layout, R8 shrink (`29 MB` slim `arm64-v8a` release APK), 16 KB ELF/zipalign verified, GitHub Actions CI & Release workflows.
- [ ] **iOS Phase 2** — SwiftUI app shell (`PencilKit`, `VisionKit`/`PHPickerViewController`, `WKWebView` KaTeX reuse, RAM-only `AVAudioEngine`, `LiteRT-LM` Swift/Metal).

## Running Tests, Alignment Check & Builds
```bash
# Linux / Android
./gradlew :core:contracts:jvmTest :core:math-engine:jvmTest :core:units-currency:jvmTest :app:testDebugUnitTest :app:assembleDebug :app:assembleRelease
./scripts/check_16kb_alignment.sh app/build/outputs/apk/release/app-release-unsigned.apk

# macOS / Xcode XCFramework
./gradlew :core:shared:assembleCalSolveCoreReleaseXCFramework
```

## GitHub Release Signing Secrets
Do **not** commit keystores or passwords into the public repo. Generate your `.jks` locally (and keep a secure offline backup — GitHub Secrets are write-only), then upload these encrypted Actions secrets before pushing a `v*` tag:
- `CALSOLVE_KEYSTORE_BASE64` — base64-encoded `.jks` keystore
- `CALSOLVE_KEYSTORE_PASSWORD`
- `CALSOLVE_KEY_ALIAS`
- `CALSOLVE_KEY_PASSWORD`

See [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) for full architecture and privacy guarantees.
