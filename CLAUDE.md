# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project Overview

MyApp ("Time and Place") is a hybrid Android application for location tracking and photo archival. It combines a Kotlin backend with an HTML/CSS/JavaScript frontend running in WebView.

**Tech Stack:**
- Android (Kotlin) with SDK 34, min SDK 26
- Gradle 8.6.0 with Kotlin DSL
- Leaflet.js for mapping (OpenStreetMap)
- Chaquopy for Python integration
- Google Play Services Location API

## Build Commands

```bash
# Build the project
./gradlew build

# Clean build
./gradlew clean build

# Run unit tests
./gradlew test

# Run instrumented tests (requires device/emulator)
./gradlew connectedAndroidTest

# Assemble debug APK
./gradlew assembleDebug
```

## Architecture

### Hybrid WebView Pattern
The app uses a native Android shell with web-based UI:
- **MainActivity** hosts a WebView that loads `assets/main.html`
- **WebAppInterface** (`app/src/main/java/.../WebAppInterface.kt`) provides the JavaScript bridge
- JavaScript calls native code via `Android.methodName()` (e.g., `Android.save(data)`, `Android.readFile(time, type)`)

### Permission Gating Flow
App startup follows a sequential permission chain:
1. `PrerequisiteStorage` → 2. `PrerequisiteLocation` → 3. `PrerequisiteNotification` → 4. `MainActivity`

### Key Components

| Component | Location | Purpose |
|-----------|----------|---------|
| WebAppInterface | `app/.../WebAppInterface.kt` | JS-to-Kotlin bridge (save, read, delete, search) |
| FileIO | `app/.../FileIO.kt` | File system operations, data persistence |
| LocationService | `app/.../LocationService.kt` | Background location tracking (180s intervals) |
| MyAppWidgetProvider | `app/.../MyAppWidgetProvider.kt` | Home screen widget |

### Frontend Tab Structure
- `assets/main.html` - Navigation hub
- `assets/tab/newTab1.html` + `js/tab1.js` - Auto-save map view with polylines
- `assets/tab/newTab2.html` + `js/tab2.js` - Manual location save with memo
- `assets/tab/newTab3.html` + `js/tab3.js` - Location history view
- `assets/tab/newTab4.html` + `js/tab4.js` - Photo record management

### Data Storage
Location data stored as JSON in external storage:
```
TimeAndPlace/
└── YYYY/
    ├── YYYY-MM-DD-0-.txt  (auto-saved)
    └── YYYY-MM-DD-1-.txt  (manual saves)
```

## Key Patterns

**JavaScript Bridge Call:**
```javascript
let data = Android.readFile(dateString, type);
Android.save(jsonData);
```

**Location Retrieval (synchronous with CountDownLatch):**
```kotlin
// WebAppInterface uses CountDownLatch to block until GPS returns
```

**Foreground Service:**
LocationService runs with WakeLock to prevent device sleep during background tracking.

## Dependencies

Core dependencies defined in `gradle/libs.versions.toml`:
- AndroidX: core-ktx, appcompat, activity, constraintlayout
- Location: play-services-location, play-services-maps
- UI: Material Design
- Crypto: Bouncy Castle (currently disabled in code)
