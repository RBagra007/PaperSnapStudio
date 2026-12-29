# PaperSnap Studio — Android

Native offline-first Android document scanner and PDF studio built with **Kotlin**, **Jetpack Compose**, **Material 3**, **CameraX**, bundled **on-device ML Kit OCR & QR**, and **PDFBox Android** — inspired by PaperSnap Studio (`papersnap_web_v3`) and [OSS-DocumentScanner](https://github.com/ossappscollective/OSS-DocumentScanner).

## Key Features

- **100% Local-first & Offline**: All scans, OCR, QR logs, signatures, stamps, edits, backups, and exports stay on your device. No backend, ads, or account required.
- **Built-in CameraX Scanner**:
  - Live 4-corner **document edge detection** (pure-Kotlin Sobel + convex-hull quad finder) with pinch-to-zoom & `1x/2x` toggle.
  - Toggleable **Auto-Capture Mode** with stability indicator, flash/torch, volume-button shutter, and transparent bottom overlay.
  - **ID Card Scan Mode (1-Side & 2-Side)**: ISO ID-1 framing, Front/Back guided capture, crop queue, and A4 sheet composer (`Stacked` / `Side by side`, cut border, labels, saves to `IDs`).
  - **Live Direct QR & Barcode Scanner**: Instant decoded value display in both QR mode and normal camera mode, plus persistent `papersnap_qr_scans.txt` log (`QR .txt`) with search, dedup guard, copy, save, and share.
- **Smooth Perspective Crop & Image Enhancement**:
  - **4 corner handles + 4 mid-edge handles**, precision drag sensitivity (`45%–100%`), live magnifier loupe, Rotate `90°`, `Auto-crop all`, and non-destructive original backup (`Re-crop` / `Revert original`).
  - Filters: `Original`, `Whitepaper`, `Whiteboard`, `Grayscale`, `B&W` (threshold slider), `Color boost`, plus contrast, brightness, saturation, sharpness, anti-glare, book-spread split, and `Apply to all`.
- **Multi-Language Offline OCR & TTS**:
  - Bundled ML Kit v2 models for **Auto (EN + हिंदी)**, **English / Latin**, **Hindi / देवनागरी**, **Chinese**, **Japanese**, and **Korean**, plus batch `OCR All`, smart title suggestions, receipt extractor (`CSV`/`XLSX`), and matching Text-to-Speech read-aloud.
- **Digital Signatures, Rubber Stamps & Company Logos**:
  - Draw signatures or upload signature/stamp/logo photos with **automatic shadow-aware paper background removal** (`Original`, `Blue Pen`, `Black Ink`, `Teal`, `Stamp Red`), live checkerboard preview, and auto-crop.
  - Dedicated **Settings → Digital Signatures & Stamps** manager to view, upload/draw, store optional details (role, company, GSTIN, phone), set default signature/stamp, and delete items (synced inside encrypted backups).
- **Complete PDF Toolbox**:
  - **Export, Save & Print** with `Export` presets (`Balanced`, `Govt 200KB`, `WhatsApp`, `Print HD`) and 8 formats: `PDF`, `Lock PDF`, `JPEG`, `PNG`, `Long Image`, `DOCX`, `XLSX`, `CSV`.
  - **Multi-PDF Merge**: Pick multiple `.pdf` files from device storage and merge them into one document.
  - **Single-PDF Page Extractor**: Visual thumbnail grid to select, **reorder**, **rotate 90°**, and save only chosen pages as a new PDF or open as an editable document.
  - **Password-Protected PDF Unlock**: Unlock encrypted PDFs offline (Android 7–15 via `pdfbox-android`) to view, extract, reorder, rotate, or import.
  - **Default Save Location / Always Ask**: Choose a persistent SAF folder in Settings or prompt every time (with automatic fallback if permission expires).
- **Organization, Security & Reminders**:
  - Colored folders, favorites, pin-to-top, tags, long-press multi-select, Trash with auto-purge retention, full-text OCR search, and **1-tap Home-Screen Document Shortcuts**.
  - **App Lock & Secret ID Vault** supporting Android Phone Lock (PIN/Pattern/Password/Biometric) + optional custom 4-digit PIN.
  - **AES-256 Encrypted Local Backup & Restore** (includes scans, settings, QR log, signatures, and stamps) + **scheduled weekly/monthly backup reminders**.
  - **Offline Document Expiry Reminders** (30 days before, 7 days before, and expiry day at 9:00 AM, restored after reboot).
  - **Bilingual UI**: English & हिंदी (`Settings → App Language`), Light / Dark / System themes.

## Build & Test

```bash
gradle testDebugUnitTest assembleDebug --no-daemon
```

Unit tests: **58 tests** across 7 JVM test suites (`app/src/test/java/com/papersnap/studio/core/`).

Signed ABI-split debug APKs generated in `app/build/outputs/apk/debug/`:
- `app-arm64-v8a-debug.apk`
- `app-armeabi-v7a-debug.apk`
- `app-universal-debug.apk`

## Developer

Made by **Raman Mehta** · `mehta.raman1991@gmail.com`

Package name: `com.papersnap.studio` (`minSdk = 24`, `targetSdk = 35`)
