# PaperSnap Studio — Android

Native offline-first Android document scanner and PDF studio built with **Kotlin**, **Jetpack Compose**, **Material 3**, **CameraX**, bundled **on-device ML Kit OCR & QR**, and **PDFBox Android** — inspired by PaperSnap Studio (`papersnap_web_v3`) and [OSS-DocumentScanner](https://github.com/ossappscollective/OSS-DocumentScanner).

## Key Features

- **100% Local-first & Offline**: All scans, OCR, QR logs, signatures, stamps, edits, backups, and exports stay on your device. No backend, ads, or account required.
- **Built-in CameraX Scanner**:
  - Live 4-corner **document edge detection** (pure-Kotlin Sobel + convex-hull quad finder with reusable `QuadDetectionWorkspace` buffers for low-GC live analysis), pinch-to-zoom & `1x/2x` toggle.
  - Toggleable **Auto-Capture Mode** with stability indicator, flash/torch, volume-button shutter, and transparent bottom overlay.
  - **ID Card Scan Mode (1-Side & 2-Side)**: ISO ID-1 framing, Front/Back guided capture, crop queue, and A4 sheet composer (`Stacked` / `Side by side`, cut border, labels, saves to `IDs`).
  - **Live Direct QR & Barcode Scanner**: Instant decoded value display in both QR mode and normal camera mode, plus persistent `papersnap_qr_scans.txt` log (`QR .txt`) with search, dedup guard, copy, save, and share.
- **Smooth Perspective Crop & Image Enhancement**:
  - **4 corner handles + 4 mid-edge handles**, precision drag sensitivity (`45%–100%`), live magnifier loupe, Rotate `90°`, `Auto-crop all`, and non-destructive original backup (`Re-crop` / `Revert original`).
  - Filters: `Original`, `Whitepaper`, `Whiteboard`, `Grayscale`, `B&W` (threshold slider), `Color boost`, plus GPU `ColorMatrix` preview, contrast, brightness, saturation, sharpness, anti-glare, book-spread split, `Apply to all`, Undo/Redo, and **Hold-to-Compare original**.
- **Multi-Language Offline OCR, Privacy Masking & TTS**:
  - **Parallel `Auto (EN + हिंदी)`** execution (~1.6–2x faster) via `coroutineScope { async {} }`.
  - **`lite` flavor**: English / Latin + Hindi / Devanagari bundled offline. **`full` flavor**: also bundles Chinese, Japanese, and Korean.
  - **1-Tap Privacy Auto-Detect & Mask**: Detects Aadhaar-like, PAN-like, Luhn-checked card numbers, phone numbers, and emails in OCR text and drops `REDACT_BLUR` boxes right over sensitive lines.
  - Select/Copy OCR panel, search match snippet previews, smart title suggestions, receipt extractor (`CSV`/`XLSX`), and matching Text-to-Speech read-aloud.
- **Workflow Profiles, Smart Naming & Storage Cleanup**:
  - **One-Tap Scan Profiles** (`General`, `Govt Portal 200KB`, `Expense Bill`, `ID Card`, `Whiteboard / Notes`) + **Quick Scan Target Folder**.
  - **Smart Export Naming Templates** (`{title}`, `{category}_{date}_{title}`, `Scan_{date}_{seq}`, `{ocr_title}_{date}`, `{category}_{ref}_{date}`) with OCR invoice/ref & date extraction.
  - **Storage Analyzer & Cleanup** in Settings (`Scans`, `Originals`, `Signatures`, `Temp`, `Trash` breakdown with 1-tap `Clean temp`, `Drop backups`, and `Empty trash`).
- **Digital Signatures, Rubber Stamps & Company Logos**:
  - Draw signatures or upload signature/stamp/logo photos with **automatic shadow-aware paper background removal** (`Original`, `Blue Pen`, `Black Ink`, `Teal`, `Stamp Red`), live checkerboard preview, and auto-crop.
  - Dedicated **Settings → Digital Signatures & Stamps** manager to view, upload/draw, store optional details (role, company, GSTIN, phone), set default signature/stamp, and delete items (synced inside encrypted backups).
- **Complete PDF Toolbox & "Open With"**:
  - **Open With (`ACTION_VIEW`)** and **Share Sheet (`ACTION_SEND` / `SEND_MULTIPLE`)** support for PDFs and images.
  - **Streaming PDF Export (`PdfGenerator.generateToStream`)** with `Export`, `Save`, and `Print` presets (`Balanced`, `Govt 200KB`, `WhatsApp`, `Print HD`) and 8 formats: `PDF`, `Lock PDF`, `JPEG`, `PNG`, `Long Image`, `DOCX`, `XLSX`, `CSV`.
  - **Multi-PDF Merge**, **Single-PDF Page Extractor** (select, reorder, rotate `90°`), **Password-Protected PDF Unlock** (`pdfbox-android`), and configurable **Default Save Location / Always Ask**.
- **Organization, Security & Reminders**:
  - Colored folders, favorites, pin-to-top, tags, long-press multi-select (with **Bulk Folder, Tag, OCR, Merge, Vault, Trash**), Trash retention, full-text OCR search with match snippets, and **1-tap Home-Screen Document Shortcuts**.
  - **App Lock & Secret ID Vault** supporting Android Phone Lock (PIN/Pattern/Password/Biometric) + optional custom 4-digit PIN.
  - **Streaming `PSB2` Chunked AES-256-GCM Encrypted Backup & Restore** (backward-compatible with legacy `PSB1` backups) with **custom timestamped backup filenames** (`{timestamp}`, `{date}`, `{time}`, `{compact_ts}`, `{readable}`) and **automatic Daily/Weekly/Monthly scheduled backups** (password wrapped via Android Keystore).
  - **Offline Document Expiry Reminders** (30 days before, 7 days before, and expiry day at 9:00 AM, restored after reboot).
  - **Bilingual UI**: English & हिंदी (`Settings → App Language`), Light / Dark / System themes.

## Performance & Optimization Highlights (`v1.1.0`)

- **R8 Minification & Resource Shrinking** with tightened ProGuard rules (shrunk `arm64-v8a` from ~50M debug to **29M `full` / 27M `lite`** release; `armeabi-v7a` from ~44M to **23M `full` / 22M `lite`**).
- **Constant-Memory Streaming I/O**: Temp-file streaming PDF generation (`generateToStream` + chunked RC4 `StreamEncryptor`) and chunked `PSB2` AES-256-GCM backup/restore — no full archive or multi-page JPEG list buffered in RAM.
- **Lower Runtime Heap**: `RGB_565` opaque thumbnails, byte-sized `signatureBitmapCache`, `android:largeHeap="true"` removed, debounced `saveLibrary` with `onStop()` flush, and zero-churn `QuadDetectionWorkspace` in CameraX analysis.

## What's New in `v1.2.0`

- **Custom Adaptive, Monochrome & Legacy App Icon** across `mdpi`–`xxxhdpi`.
- **Smart Document Tools**: Visiting Card contact parser + `.vcf`/Contacts insert, 300 DPI Passport/Visa Photo sheet builder, A4 Proof Collage (`2/3/4-up`), Border Finger Removal & Book Curve Dewarp, Paper-color Magic Eraser, and Duplicate Page detector.
- **PDF & Export Upgrades**: External PDF Size Compressor (`100KB`–`1MB`), Logo/Tiled/Opacity/Angle Watermarks, ISO 32000-1 PDF `/Outlines` Bookmarks, embedded PDF text extraction (`PDFTextStripper`), and `.txt` / `.md` exports (10 formats total).
- **Productivity & Finance**: Offline QR Code Generator (`Text`, `URL`, `Wi-Fi`, `UPI Pay`, `vCard`), Smart Auto-Classify after OCR, Quick Form Filler Profile & 1-tap stamps, Offline OCR Diff Viewer, Expense & GST Analytics Dashboard + CSV export, Per-Document AAC Voice Memos (backed up in `PSB2`), Android Quick Settings Tile (`PaperSnap Scan`), and manual GitHub Releases update checker.

## What's New in `v1.3.0`

- **Smooth UX & Reader**: Long-press drag-and-drop **Page Reorder** with multi-step Undo, plus full-screen pinch-to-zoom **Document Reader** with double-tap zoom and Night Reading inverted mode.
- **Signatures & Cleanup**: Midpoint quadratic Bezier **Signature Smoothing** with transparent **PNG export** from Settings, plus 1-tap **OCR Text Cleanup** (fixes `O/0`, `I/l/|/1` in GSTIN, PAN, IFSC, currency amounts, and line-break hyphenation).
- **Print & Export Upgrades**: **Table Grid Detector** → structured `.csv` export (`Table .CSV`), **Saddle-Stitch Booklet Print Order** (A4 2-up foldable spreads), **Dark-Mode Reading PDF** (soft dark-slate inversion), and non-destructive **Page Margin Trimmer**.
- **Batch, Finance & Productivity**: **Batch Watermark** across multi-selected docs, **Expiry Renewal Checklist** with offline `.ics` calendar export (`VALARM` `-7d` & `9 AM`), **Home-Screen Monthly Expense & GST Widget**, **5 Dynamic Accent Themes** (`Emerald`, `Royal Blue`, `Amber`, `Slate`, `Rose`) for Light & Dark modes, and **Auto-Backup Retention** (`Keep last 3/5/10/20` auto-prune).
- **Build Upgrade**: CI upgraded to Gradle `8.10.2` (compatible with AGP `8.5.2`).

## What's New in `v1.4.0`

- **Folder Management (`Manage` & Long-Press):** Rename, recolor, or safely delete any folder (`Bills`, `IDs`, `Notes`, `Receipts`, or custom folders); documents inside a deleted folder stay safely under `All (No folder)` with duplicate-name protection.
- **Sign & Mark Upgrades:** Live text rendering inside all stamp/text boxes, always-visible quick bar with **`✗` (Cross)**, **`✓` (Tick)**, **`Date`**, and **`+ Text Box`** (multi-line custom text with `Place on page` / `Use for drag`).
- **Edit Studio Undo/Redo & Long-Press Hints:** Step-by-step Undo/Redo (up to **40 steps**) covering filters, sliders (1 step per drag), text edits, rotation, OCR clean, crop, and markup — plus **long-press detail hints** on every Edit & Markup tool/filter.
- **Open PDF Everywhere:** **`Open PDF`** added inside **Passport Photo Sheet**, alongside `Export / Save / Open / Print` on Export screen, plus a dedicated **PDF Quick Actions** card (`Open PDF`, `Save PDF`, `Share PDF`).
- **Separate Vault Lock & App Lock Modes:** Independent **Secret ID Vault** PIN (4–6 digits) / custom Password / Fingerprint / Phone Lock separate from **Whole App Lock** (PIN, Password, Fingerprint/Face, Phone Lock).

## Build & Test

```bash
gradle testFullDebugUnitTest testLiteDebugUnitTest assembleLiteRelease assembleFullRelease --no-daemon --max-workers=2
```

Unit tests: **97 tests** per flavor across 12 JVM test suites (`app/src/test/java/com/papersnap/studio/core/`).

Optional release signing environment variables: `KEYSTORE_PATH`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD` (falls back to debug keystore when unset).

R8 minified ABI-split APKs:
- `app/build/outputs/apk/lite/release/`: `app-lite-arm64-v8a-release.apk`, `app-lite-armeabi-v7a-release.apk`, `app-lite-universal-release.apk`
- `app/build/outputs/apk/full/release/`: `app-full-arm64-v8a-release.apk`, `app-full-armeabi-v7a-release.apk`, `app-full-universal-release.apk`

## Developer

Made by **Raman Mehta** · `mehta.raman1991@gmail.com`

Package name: `com.papersnap.studio` (`minSdk = 24`, `targetSdk = 35`, `versionName = 1.4.0`, `versionCode = 6`)
