# Changelog

All notable changes to **Student Notes** are documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [1.6.2] - 2026-12-28

### Fixed & Hardened
- Crash-resistant hardening across 12 reliability domains: eliminated unsafe `!!` assertions and wrapped async boundaries in `runSuspendCatching`.
- Fixed `PageBitmapCache` PDF text extraction path for reliable native text indexing.
- Bounded bitmap caches using `limitedParallelism(2)` to prevent OOM spikes on large planners and PDFs.
- Stabilized `pointerInput` gesture keys to avoid accidental gesture resets while writing or rotating the toolbar.

### Performance
- Wrapped bitmap rendering state with `remember(bmp)` for smoother 144Hz canvas frames on Moto Pad 60 Pro.

### Documentation & CI
- Renamed project branding and documentation to **Student Notes** (`TPROSH/student-notes`).
- Added `CHANGELOG.md`, `CONTRIBUTING.md`, `SECURITY.md`, GitHub issue/PR templates, and `docs/screenshots/.gitkeep`.
- Updated `.github/workflows/build-apk.yml` to automatically publish GitHub Releases with `app-debug.apk` attached on `v*` tags.

## [1.6.1] - 2026-12-28

### Added
- Open-Notebooks Quick-Tab Bar available across Library, Canvas, and All Pages views.
- Native Android 15/16 `PdfRenderer.Page.getTextContents()` extraction feeding the Knowledge Representation Graph (KRG).
- Top-K k-NN sparsification refinement for cleaner KRG hubs and clusters.

### Fixed
- Resolved taskbar rotation crash edge cases and Kotlin compilation errors.

## [1.6.0] - 2026-12-28

### Added
- GoodNotes-style Light/Dark Library Shelf.
- Movable and rotatable floating taskbar (Horizontal <-> Vertical with internal scrolling) and Zen auto-hide mode.
- FSRS active-recall flashcards with stylus scratchpad and 4-level grading.
- Offline semantic embedder (`OfflineSemanticEmbedder.kt`) for Whole-Library KRG bridging.

## [1.4.0] - 2026-12-27

### Added
- Verified Notewise-style calligraphy pen bar and iOS/GoodNotes-inspired visual polish.

## [1.3.6] - 2026-12-25

### Added
- Persistent SQLite Knowledge Representation Graph store with concept/formula extraction.
- Google Drive REST v3 `knowledge_graph.json` merge sync.

## [1.3.5] - 2026-12-25

### Added
- GoodNotes-style calligraphy ribbon physics, One-Euro stroke smoothing, and Moto Pen Pro palm rejection.

## [1.3.4] - 2026-12-25

### Fixed
- Removed `MULTIPLY` blend mode on transparent canvas to fix the highlighter black-page bug.

## [1.3.0] - 2026-12-25

### Added
- 10 bundled high-resolution default page templates.
- ML Kit offline handwriting OCR, NoteWise laser pointer, uniform highlighter, and auto-graph updates (`1.3.1`–`1.3.3`).

## [1.2.0] - 2026-12-25

### Added
- Main Menu, custom folder colors, mirrored exports sync, and portrait/landscape auto-fit (`1.2.1`).

## [1.0.0 - M1–M5] - 2026-12-25

### Added
- Core Jetpack Ink `1.0.0` authoring and atomic stroke persistence (`androidx.ink.storage`).
- Clickable PDF hyperlinks via `PdfRenderer.Page.getGotoLinks()`, Zoom-to-Fit, Frame Lock, and bounded Go-to-Page navigation.
- Multi-position universal import pipeline (PDF, EXIF-aware images, ruled templates) and Page Manager grid.
- Google Drive OAuth sync with permanent debug keystore SHA-1 and ONNX Runtime integration.
