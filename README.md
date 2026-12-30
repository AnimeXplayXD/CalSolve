# CalSolve (`com.cal.solve`)

100% offline Android calculator & Math Notes-style problem solver featuring modular toggles, instant answer-only defaults, and an optional dedicated **Step-by-Step** toggle that reveals complete one-go derivations (including full integration & differentiation breakdowns) for both the current answer and every answer after.

## Status — Milestone 3 Complete (CameraX Scanner + Photo Picker + Confirmation Preview)
- [x] **`:core:contracts`** — `ProblemIR`, toggle preferences (`stepByStepEnabled = false` default), zero-audio-storage Notebook workspace schemas, RAM-only `EphemeralAudioBuffer`, pinned Hugging Face model-pack contracts.
- [x] **`:core:math-engine`** — Exact arbitrary-precision `Rational` arithmetic, safe AST & recursive-descent parser (no `eval()`), PEMDAS arithmetic, percentages/GST/discount/compound interest/EMI, linear & quadratic equations, symbolic derivatives (power/product/quotient/chain/trig/exp/ln), indefinite & definite integrals (power/reciprocal/u-sub/integration by parts/FTC + Simpson fallback), and numeric/derivative verification.
- [x] **`:core:units-currency`** — Exact SI conversions (length/space, area, volume, time, mass, speed, temperature, data) + zero-cost, no-key offline-first currency rates (Frankfurter API primary + `fawazahmed0/exchange-api` CDN fallback + bundled offline snapshot).
- [x] **`:app` (Milestone 2)** — Apple-inspired shaded tactile Material 3 Compose UI (`Classic` / `Scientific` / full-screen `Canvas`), custom geometric `MathEmblemIcon` mode switcher, persistent History sidebar (button + edge swipe), top-right Share / Pencil-Stylus picker / Three-Dot menu, Jetpack Ink `1.0.0` canvas accepting **both finger & stylus** with 6 brush/eraser variations + undo/redo, Room workspace DB, DataStore toggles (default-off Step-by-Step toggle), Converter sheet, and hardened offline bundled KaTeX `0.16.45` WebView step sheet.
- [x] **`:app` (Milestone 3)** — Live **CameraX 1.5.3** scanner + permissionless **Android Photo Picker** (`PickVisualMedia`), EXIF-aware interactive corner-drag crop overlay, strictly **app-private `.webp` storage** (`filesDir/notebooks/...` with `.nomedia`, never Gallery/MediaStore), History sidebar thumbnails, and shared **editable `ProblemConfirmationSheet`** wired to Camera, Photo Picker, and Canvas ink.
- [ ] **Milestone 4** — First-launch resumable SHA-256-verified **Gemma 4 E2B** download from Hugging Face, `LiteRT-LM` lazy loader/unloader, RAM-only `AudioRecord` mic input.
- [ ] **Milestone 5** — `targetSdk = 37` (Android 17) upgrade, 16 KB page alignment audit, slim `arm64-v8a` signed GitHub Release APK & CI.

## Running Tests & Building Debug APK
```bash
./gradlew test :app:assembleDebug
```

See [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) for full architecture and privacy guarantees.
