# CalSolve (`com.cal.solve`)

100% offline Android calculator & Math Notes-style problem solver featuring modular toggles, instant answer-only defaults, and an optional dedicated **Step-by-Step** toggle that reveals complete one-go derivations (including full integration & differentiation breakdowns) for both the current answer and every answer after.

## Status — Milestone 1 Complete (Core Engine)
- [x] **`:core:contracts`** — `ProblemIR`, toggle preferences (`stepByStepEnabled = false` default), zero-audio-storage Notebook workspace schemas, RAM-only `EphemeralAudioBuffer`, pinned Hugging Face model-pack contracts.
- [x] **`:core:math-engine`** — Exact arbitrary-precision `Rational` arithmetic, safe AST & recursive-descent parser (no `eval()`), PEMDAS arithmetic, percentages/GST/discount/compound interest/EMI, linear & quadratic equations, symbolic derivatives (power/product/quotient/chain/trig/exp/ln), indefinite & definite integrals (power/reciprocal/u-sub/integration by parts/FTC + Simpson fallback), and numeric/derivative verification.
- [x] **`:core:units-currency`** — Exact SI conversions (length/space, area, volume, time, mass, speed, temperature, data) + zero-cost, no-key offline-first currency rates (Frankfurter API primary + `fawazahmed0/exchange-api` CDN fallback + bundled offline snapshot).
- [ ] **Milestone 2** — Android `:app` (Jetpack Compose Material 3, adaptive `sw600dp+` layout, `Simple`/`Scientific`/`Converter`/`Math Notes` toggles, Room notebooks, single hardened offline KaTeX WebView step sheet).
- [ ] **Milestone 3** — Stylus/finger handwriting (`androidx.ink` 1.0.0), CameraX + Photo Picker (private app storage only), editable confirmation preview bar.
- [ ] **Milestone 4** — First-launch resumable SHA-256-verified **Gemma 4 E2B** download from Hugging Face, `LiteRT-LM` lazy loader/unloader, RAM-only `AudioRecord` mic input.
- [ ] **Milestone 5** — `targetSdk = 37` (Android 17) hardening, 16 KB page alignment, slim `arm64-v8a` signed GitHub Release APK & CI.

## Running Core Tests
```bash
gradle test
```

See [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) for full architecture and privacy guarantees.
