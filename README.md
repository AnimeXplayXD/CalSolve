# CalSolve (`com.cal.solve`)

100% offline Android calculator & Math Notes-style problem solver featuring modular toggles, instant answer-only defaults, and an optional dedicated **Step-by-Step** toggle that reveals complete one-go derivations (including full integration & differentiation breakdowns) for both the current answer and every answer after.

## Status — Milestone 4 Complete (Offline Gemma 4 E2B Downloader + LiteRT-LM Parser + RAM-Only Mic)
- [x] **`:core:contracts`** — `ProblemIR`, toggle preferences (`stepByStepEnabled = false` default), zero-audio-storage Notebook workspace schemas, RAM-only `EphemeralAudioBuffer`, pinned Hugging Face model-pack contracts.
- [x] **`:core:math-engine`** — Exact arbitrary-precision `Rational` arithmetic, safe AST & recursive-descent parser (no `eval()`), PEMDAS arithmetic, percentages/GST/discount/compound interest/EMI, linear & quadratic equations, symbolic derivatives (power/product/quotient/chain/trig/exp/ln), indefinite & definite integrals (power/reciprocal/u-sub/integration by parts/FTC + Simpson fallback), and numeric/derivative verification.
- [x] **`:core:units-currency`** — Exact SI conversions (length/space, area, volume, time, mass, speed, temperature, data) + zero-cost, no-key offline-first currency rates (Frankfurter API primary + `fawazahmed0/exchange-api` CDN fallback + bundled offline snapshot).
- [x] **`:app` (Milestone 2)** — Apple-inspired shaded tactile Material 3 Compose UI (`Classic` / `Scientific` / full-screen `Canvas`), custom geometric `MathEmblemIcon` mode switcher, persistent History sidebar (button + edge swipe), top-right Share / Pencil-Stylus picker / Three-Dot menu, Jetpack Ink `1.0.0` canvas accepting **both finger & stylus** with 6 brush/eraser variations + undo/redo, Room workspace DB, DataStore toggles (default-off Step-by-Step toggle), Converter sheet, and hardened offline bundled KaTeX `0.16.45` WebView step sheet.
- [x] **`:app` (Milestone 3)** — Live **CameraX 1.5.3** scanner + permissionless **Android Photo Picker** (`PickVisualMedia`), EXIF-aware interactive corner-drag crop overlay, strictly **app-private `.webp` storage** (`filesDir/notebooks/...` with `.nomedia`, never Gallery/MediaStore), History sidebar thumbnails, and shared **editable `ProblemConfirmationSheet`** wired to Camera, Photo Picker, and Canvas ink.
- [x] **`:app` (Milestone 4)** — Resumable, SHA-256-verified direct Hugging Face downloader for **Gemma 4 E2B** (`litert-community/gemma-4-E2B-it-litert-lm`, pinned revision, ~2.31 GiB) keeping the APK slim, **`LiteRT-LM 0.16.1`** lazy multimodal parser (GPU vision with CPU fallback, 90 s idle & background auto-unload, strict `ProblemIR` JSON extraction with zero LLM arithmetic), and **RAM-only `AudioRecord` mic capture** (`EphemeralAudioBuffer` + in-memory WAV encoder, zero disk writes, deterministic zero-wipe on parse/cancel/dismiss/background).
- [ ] **Milestone 5** — `targetSdk = 37` (Android 17) upgrade, 16 KB page alignment audit, slim `arm64-v8a` signed GitHub Release APK & CI.

## Running Tests & Building Debug APK
```bash
./gradlew test :app:assembleDebug
```

See [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) for full architecture and privacy guarantees.
