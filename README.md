# Student Notes

Offline-first 144Hz Android tablet note-taking app tuned for **Moto Pad 60 Pro 12.7" (144Hz) + Moto Pen Pro** on **Android 16 (API 36)**, powered by Jetpack Ink, Notewise-style calligraphy physics, a native PDF Knowledge Representation Graph, FSRS active-recall flashcards, and single-folder Google Drive sync.

[![Build Student Notes Debug APK](https://github.com/TPROSH/student-notes/actions/workflows/build-apk.yml/badge.svg)](https://github.com/TPROSH/student-notes/actions/workflows/build-apk.yml)
[![Latest Release](https://img.shields.io/github/v/release/TPROSH/student-notes)](https://github.com/TPROSH/student-notes/releases/latest)
![Platform](https://img.shields.io/badge/Platform-Android%208.0%2B%20%2F%20Target%20API%2036-3DDC84?logo=android&logoColor=white)
![Language](https://img.shields.io/badge/Kotlin-2.1.20-7F52FF?logo=kotlin&logoColor=white)
![UI](https://img.shields.io/badge/UI-Jetpack%20Compose-4285F4?logo=jetpackcompose&logoColor=white)
[![Ink](https://img.shields.io/badge/Ink-Jetpack%20Ink%201.0.0-1A73E8)](https://developer.android.com/jetpack/androidx/releases/ink)
[![License](https://img.shields.io/badge/License-Apache%202.0-blue.svg)](LICENSE)

### Video Walkthrough (v1.6.2)

[![Student Notes v1.6.2 Walkthrough](docs/screenshots/demo_thumbnail.png)](https://www.youtube.com/watch?v=L6zF7DdBln4)

> Watch the full walkthrough on YouTube: **[Student Notes v1.6.2 — Free GoodNotes Alternative for Android Tablets](https://www.youtube.com/watch?v=L6zF7DdBln4)** · Channel: [@roshf_tech](https://www.youtube.com/@roshf_tech)

## Screenshots

> Add tablet captures under `docs/screenshots/` to populate these previews.

| Library Shelf | Canvas & Calligraphy | Knowledge Graph |
| :---: | :---: | :---: |
| `docs/screenshots/library.png` | `docs/screenshots/canvas.png` | `docs/screenshots/knowledge_graph.png` |

## Core Features (v1.6.2)

- **144Hz Low-Latency Inking & Notewise-Style Calligraphy Engine** — Built on Jetpack Ink `1.0.0` with One-Euro filter smoothing, Moto Pen Pro tilt/pressure ribbon physics, motion prediction (`androidx.input:input-motionprediction`), uniform highlighter compositing, laser pointer, and hardware palm rejection.
- **GoodNotes-Style Light/Dark Library Shelf & Open-Notebooks Quick-Tab Bar** — Clean folder shelf with custom folder colors, instant switching across Library, Canvas, and All Pages via the persistent open-tabs bar.
- **Movable & Rotatable Floating Taskbar** — Drag anywhere on screen, rotate seamlessly between Horizontal and Vertical layouts with internal scrolling, and collapse into Zen auto-hide writing mode.
- **Offline Knowledge Representation Graph (KRG)** — Uses native Android 15/16 `PdfRenderer.Page.getTextContents()` extraction, automatic acronym/keyphrase/equation extraction, Top-K k-NN sparsification, PageRank hubs, community clustering, and Whole-Library semantic bridging backed by persistent SQLite storage.
- **FSRS Active-Recall Flashcards** — Study directly from your notes with a built-in stylus scratchpad and 4-level FSRS grading (`Again`, `Hard`, `Good`, `Easy`).
- **100% Free Offline Handwriting OCR** — Powered by ML Kit Digital Ink Recognition `19.0.0` (on-device, zero API key, 16 KB page-size aligned) plus optional local ONNX Runtime `1.20.0` inference support.
- **Single-Folder Google Drive Sync & PDF Export** — Atomic backup/restore and `knowledge_graph.json` merge sync via Google Drive REST v3 (`drive.file` scope) with full PDF export. See [GOOGLE_CLOUD_SETUP.md](GOOGLE_CLOUD_SETUP.md) for OAuth setup details.
- **PDF Hyperlinks, Multi-Position Import & Page Manager** — Native `PdfRenderer.Page.getGotoLinks()` navigation, EXIF-aware image import, cropping, 10 bundled high-res page templates, duplicate/rotate/bookmark/reorder grid, Zoom-to-Fit, Frame Lock, and bounded Go-to-Page validation.

## Architecture Overview

All Kotlin sources live in `app/src/main/java/com/noteflow/m2/` (package and `applicationId` intentionally retained as `com.noteflow.m2` to preserve installed app data and OAuth SHA-1 continuity).

| Area | Modules |
| :--- | :--- |
| **App Entry & Design System** | `MainActivity.kt`, `Models.kt`, `IosDesignSystem.kt`, `FontCatalog.kt`, `PageTemplateCatalog.kt` |
| **Inking, Input & Canvas** | `M2NotebookScreen.kt`, `StrokeEngine.kt`, `StylusInputEngine.kt`, `ColorPickerPopover.kt`, `ZoomAndJumpModals.kt` |
| **Library & Page Management** | `LibraryHomeScreen.kt`, `LibraryStore.kt`, `NotebookStore.kt`, `PageBitmapCache.kt`, `PageManagerOverlay.kt`, `ImportConverter.kt`, `ImageCropDialog.kt`, `PdfExporter.kt` |
| **Knowledge Graph & Flashcards** | `KnowledgeGraphEngine.kt`, `KnowledgeGraphOverlay.kt`, `KnowledgeGraphStore.kt`, `OfflineSemanticEmbedder.kt`, `FlashcardStudyOverlay.kt` |
| **Offline OCR & Search** | `OfflineOcrEngine.kt`, `SearchIndexDb.kt`, `SearchAndOcrDialog.kt`, `ConvertSelectionDialog.kt` |
| **Cloud Sync** | `DriveSyncManager.kt`, `DriveSyncDialog.kt` |

## Tech Stack

- **Platform:** Android 8.0+ (`minSdk = 26`, `compileSdk = 36`, `targetSdk = 36`)
- **Language / Build:** Kotlin `2.1.20`, AGP `8.9.1`, Gradle `8.11.1`, JDK `17`
- **UI & Graphics:** Jetpack Compose (BOM `2025.04.00`), Material 3, Jetpack Ink `1.0.0`, Motion Prediction `1.0.1`
- **Storage & Serialization:** SQLite, `androidx.ink:ink-storage`, `kotlinx-serialization-json 1.8.0`, `androidx.exifinterface 1.3.7`
- **On-Device AI / OCR:** ML Kit Digital Ink `19.0.0`, ONNX Runtime Android `1.20.0`
- **Sync:** Google Play Services Auth `21.3.0` (Drive `drive.file` scope)

## Build & Install

### Download Prebuilt APK (Recommended)
- Grab the latest tagged APK from [GitHub Releases](https://github.com/TPROSH/student-notes/releases/latest) or the latest workflow artifact from [GitHub Actions](https://github.com/TPROSH/student-notes/actions/workflows/build-apk.yml).

### Build Locally
Prerequisites: **JDK 17**, **Android SDK (API 36)**, and **Gradle 8.11.1**.

```bash
git clone https://github.com/TPROSH/student-notes.git
cd student-notes
cp local.properties.example local.properties  # optional: set sdk.dir if outside Android Studio
gradle assembleDebug
```

Output APK: `app/build/outputs/apk/debug/app-debug.apk`

> **Signing & OAuth Continuity:** Debug builds sign with `app/noteflow-debug.keystore` so local upgrades preserve app data and match the registered Google Drive OAuth SHA-1 (`7E:3E:29:E6:CC:51:10:B5:4B:AE:F9:AB:FC:FF:76:D9:46:97:79:B9`). Never replace this keystore or change `applicationId` (`com.noteflow.m2`).

## Maintenance & Versioning

This repository follows **Conventional Commits** (`feat:`, `fix:`, `docs:`, `perf:`, `refactor:`, `ci:`, `chore:`) and **Semantic Versioning** (`vMAJOR.MINOR.PATCH`). Pushing a `v*` tag triggers GitHub Actions to build and automatically publish a GitHub Release with `app-debug.apk` attached.

- [CHANGELOG.md](CHANGELOG.md) — Release history and highlights
- [CONTRIBUTING.md](CONTRIBUTING.md) — Branching workflow, commits, and safety rules
- [SECURITY.md](SECURITY.md) — Supported versions, disclosure, and keystore notes
- [GOOGLE_CLOUD_SETUP.md](GOOGLE_CLOUD_SETUP.md) — Google Drive OAuth setup
- [LICENSE](LICENSE) & [NOTICE](NOTICE) — Apache License 2.0 and third-party attributions
