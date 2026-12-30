# CalSolve Architecture

**Package ID:** `com.cal.solve`  
**Platform:** Android mobile-first (`minSdk = 33` / Android 13, `targetSdk = 37` / Android 17)  
**Distribution:** Slim `arm64-v8a` APK via GitHub Releases + one-time pinned SHA-256-verified **Gemma 4 E2B** (`.litertlm`, Apache-2.0) download directly from Hugging Face (staying well under GitHub Releases' 2 GiB per-file limit).

## UX Model (Apple Math Notes-Inspired)

- **Separate Modes / Toggles:**
  - `SIMPLE` — fast default calculator (basic arithmetic & percentages).
  - `SCIENTIFIC` — toggleable functions panel (trig, logs, powers, equations, calculus).
  - `CONVERTER` — toggleable physical unit converter (length/space, area, volume, time, mass, speed, temperature, data) + zero-key currency converter.
  - `MATH_NOTES` — dedicated free-form Q&A workspace (stylus/finger ink, camera/photo scan, RAM-only voice word problems).
- **Dedicated Step-by-Step Toggle (`stepByStepEnabled`, default `false`):**
  - Default shows **just the answer**, like Apple Math Notes.
  - Turning Step-by-Step **ON** immediately expands the **full one-go derivation** for the *current answer on screen* **and** for *every subsequent answer*.
  - Every `SolveResult` already retains its complete `steps` list so flipping the toggle is instantaneous with zero re-computation.

## Module Layout

| Module | Status | Responsibility |
| :--- | :--- | :--- |
| `:core:contracts` | Milestone 1 | `TogglePreferences`, `ProblemIR`, `Notebook` / `NotebookEntry` schemas (no audio path field), `EphemeralAudioBuffer` (RAM-only zero-wipe), `ModelPackSpec` & `OnDeviceProblemParser`. |
| `:core:math-engine` | Milestone 1 | Pure Kotlin exact `Rational`, safe recursive-descent `MathParser` (no `eval()`), AST, simplifier, `ArithmeticSolver`, `PercentageSolver`, `EquationSolver`, `DerivativeSolver`, `IntegralSolver`, pluggable `CasVerifier`, `CalSolveEngine`. |
| `:core:units-currency` | Milestone 1 | Exact SI `UnitRegistry` & `UnitConverter`, `CurrencyRepository` (offline baseline + Frankfurter API primary + `fawazahmed0/exchange-api` CDN fallback). |
| `:app` | Milestone 2+ | Jetpack Compose Material 3 adaptive UI (`sw600dp+`), Room workspace DB, app-private scan image storage, **single hardened offline KaTeX WebView** (`StepSheetRenderer`), `androidx.ink` 1.0.0 pad, CameraX + Photo Picker, `LiteRT-LM` runtime, RAM-only `AudioRecord`. |

## Privacy & Security Invariants

1. **Zero-retention voice audio:** Microphone PCM streams strictly into `EphemeralAudioBuffer` in RAM (never disk/cache/MediaStore), passes bytes directly into `LiteRT-LM` (`Content.AudioBytes`), and zeroes the array inside `finally` / `close()`.
2. **Private saved images:** Scanned photos live exclusively inside app-private `context.filesDir/notebooks/<notebookId>/<entryId>.webp` (never exported to Gallery/MediaStore).
3. **Hardened offline KaTeX WebView:** One pooled WebView renders the entire step sheet with local bundled assets via `WebViewAssetLoader`, `allowFileAccess = false`, and `blockNetworkLoads = true`.
4. **No LLM arithmetic:** The on-device LLM only parses ink bitmaps, photos, and spoken word problems into `ProblemIR`, shown in an editable confirmation preview before `:core:math-engine` solves deterministically.
