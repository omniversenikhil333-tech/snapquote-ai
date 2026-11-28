## Download & Install (Android)

[![Download APK](https://img.shields.io/badge/Download_APK-v0.6.0--beta-2ea44f?style=for-the-badge&logo=android&logoColor=white)](https://github.com/omniversenikhil333-tech/snapquote-ai/releases/latest)
[![Total Downloads](https://img.shields.io/github/downloads/omniversenikhil333-tech/snapquote-ai/total?style=for-the-badge&color=blue)](https://github.com/omniversenikhil333-tech/snapquote-ai/releases)

### Step 1: Download the APK
1. Open the **[SnapQuote AI Releases](https://github.com/omniversenikhil333-tech/snapquote-ai/releases)** page on your Android phone.
2. Under **Assets** on the latest release, tap **`SnapQuote.AI.apk`** to download it.

### Step 2: Allow Installation & Install
Android blocks APK files downloaded outside the Play Store by default until you grant per-app permission to the browser or file manager opening the file:
1. Tap the downloaded **`SnapQuote.AI.apk`** file in your browser's download bar or inside the **Files** app.
2. When the security prompt appears, tap **Settings** and toggle **Allow from this source** **On** for Chrome (or your file manager).
3. Press **Back** and tap **Install**, then **Open** once installation finishes.

> **Samsung Galaxy Users:** If you see an *App blocked by Auto Blocker* message, go to **Settings → Security and privacy → Auto Blocker**, turn it off temporarily while installing, and turn it back on afterward.

### Offline Mode Note
This beta build includes built-in offline trade estimation out of the box—no Gemini API key is required to create quotes, calculate line items, or export A4 PDFs.








```markdown
# SnapQuote AI

SnapQuote AI is a native Android application for contractors and home-service trades to create professional job estimates and quotes quickly.

Built with **Kotlin** and **Jetpack Compose**, the app combines structured AI-assisted estimation with deterministic financial calculations and local quote persistence.

## Current Status

**Development status: Phase 6 — Partially Verified**

- Phase 1–5B completed
- Phase 5B baseline established
- 68 baseline tests passing
- Phase 6 native PDF generation and sharing implemented
- 76 total unit/Robolectric tests passing
- Android instrumented PDF-generation test is prepared but has not yet been executed on a physical device or emulator

## Features

### Quote Creation

- Customer name, phone, and address
- Job/work description
- Trade selection
- Photo-based job intake
- AI-assisted estimate generation
- Offline fallback estimation

### Estimate Review

- Editable materials
- Editable labor
- Editable quantities and prices
- Confidence indicators
- Unresolved-value confirmation
- Deterministic recalculation
- Save only after user review

### Financial Calculations

All quote financial calculations are handled by the deterministic `QuoteCalculator`.

The application does not rely on AI-generated aggregate totals.

Supports:

- Materials subtotal
- Labor subtotal
- Markup
- Tax
- Grand total

### Local Persistence

Quotes are stored locally using:

- Room
- QuoteRepository
- QuoteDao
- QuoteEntity
- QuoteItemEntity

### AI Estimation

The existing Gemini pipeline supports:

- Structured JSON responses
- Multimodal job input
- Image input
- Validation and sanitization
- Confidence normalization
- Cancellation handling
- Stale-response protection
- Offline trade-specific fallback

### PDF Export

Phase 6 adds:

- Native Android `PdfDocument`
- A4 quote layout
- Multi-page document support
- Line-item tables
- Financial totals
- Local PDF caching
- Android `FileProvider`
- PDF sharing through Android's share chooser

## Architecture

```text
Jetpack Compose UI
        |
        v
     ViewModel
        |
   +----+----------------+
   |                     |
   v                     v
GeminiQuoteEngine    QuoteRepository
   |                     |
   v                     v
AI Estimation          Room Database
   |                     |
   +---------+-----------+
             |
             v
       QuoteCalculator
             |
             v
        Saved Quote
             |
             v
      QuotePdfExporter
             |
             v
      Android FileProvider
             |
             v
        Share Sheet
```

## Technology Stack

- Kotlin
- Jetpack Compose
- Android SDK
- Room
- Kotlin Coroutines
- ViewModel
- StateFlow
- Robolectric
- Gemini API
- Native Android `PdfDocument`
- AndroidX FileProvider

## Project Structure

```text
app/
├── src/
│   ├── main/
│   │   ├── java/
│   │   │   └── com/example/
│   │   │       ├── ai/
│   │   │       ├── data/
│   │   │       ├── pdf/
│   │   │       └── ui/
│   │   ├── res/
│   │   └── AndroidManifest.xml
│   │
│   ├── test/
│   │   └── java/
│   │
│   └── androidTest/
│       └── java/
│
├── build.gradle.kts
└── ...
```

## Building the Project

This repository currently does not include the Gradle wrapper.

Use a system Gradle installation:

```bash
gradle :app:testDebugUnitTest
```

To build a debug APK:

```bash
gradle assembleDebug
```

The APK will normally be generated under:

```text
app/build/outputs/apk/debug/
```

## Testing

Run the complete unit/Robolectric test suite:

```bash
gradle :app:testDebugUnitTest --rerun-tasks --no-build-cache
```

Current verified baseline:

```text
68 baseline tests
68 passed
0 failed
0 errors
0 skipped
```

Phase 6 adds additional PDF-generation tests.

## Phase 6 PDF Testing

The PDF implementation includes an Android instrumented test for real `PdfDocument` generation.

The real-device/emulator test still needs to be executed in an Android environment.

## Security Notes

- API keys must not be committed to Git.
- Local configuration files should remain ignored.
- Generated APK/build files should not be committed.
- PDF files are written to the application's cache directory.
- PDF sharing uses Android `FileProvider`.

## Development Rules

This project follows a strict phased development approach.

Important architectural rules:

- `QuoteCalculator` is the financial calculation authority.
- Gemini does not control persisted financial totals.
- User approval is required before final quote persistence.
- Room remains the persistence layer.
- Unknown values are not silently converted into zero.
- Existing working architecture should not be rewritten without a demonstrated requirement.

## Roadmap

- [x] Phase 1 — App shell and navigation
- [x] Phase 2 — Persistence and state
- [x] Phase 3 — Job intake and capture
- [x] Phase 4 — Estimate review and deterministic calculation
- [x] Phase 5 — Gemini pipeline hardening
- [x] Phase 5B — Evidence and verification closeout
- [x] Phase 6 — Native PDF generation and sharing *(Partially Verified — T1 pending)*
- [ ] Phase 7 — To be defined

## License

Private project.

License and distribution terms have not yet been defined.
```
