<div align="center">
  <img src="app/src/main/res/mipmap-xxxhdpi/ic_launcher_round.webp" alt="Veloce App Icon" width="96" />
  <h1>Veloce — Offline-First GPS Speed &amp; Telemetry Logger</h1>
</div>

**Veloce** is an offline-first Android GPS speed logger and telemetry instrument built with Kotlin and Jetpack Compose. It is designed both for riders and track-day drivers who need a glanceable live HUD, and as a research instrument for evaluating **GPS Doppler speed** against **position-derived (Haversine) speed**.

> **Instrument-Grade Honesty:** Every on-screen value traces back to a recorded GNSS fix or a disclosed derivation. Raw location points are never overwritten or silently filtered.

---

## Key Features

- **Offline-First Foreground Logging**
  - Records GNSS fixes continuously via a foreground service (`LocationLoggingService`) into a local **Room** database (`AppDatabase` v4 with `Session`, `LocationPoint`, and `Marker` entities).
  - Tracks monotonic `elapsedRealtimeNanos`, `segmentIndex` (pause/resume-aware), and `qualityFlags` without network dependency, accounts, analytics, or cloud sync.
- **Configurable Recording Profiles**
  - `HIGH_ACCURACY`: 1 Hz (`1000 ms`, `0 m` filter) for performance runs and lap timing.
  - `BALANCED`: 0.5 Hz (`2000 ms`, `1 m` filter) for everyday drives.
  - `ENDURANCE`: `5000 ms`, `5 m` distance filter for long tours.
- **Glanceable Live HUD & Vector Map**
  - High-contrast dark instrument UI (`JetBrains Mono` + `Space Grotesk`) with `>= 48 dp` glove-friendly touch targets.
  - Live Doppler vs. Haversine speed readouts, trace graphs, landmark triggers, and a speed-gradient track rendered on **MapLibre GL** (degrades gracefully offline).
- **Post-Run Telemetry & Analytics**
  - **Drift & Session Analytics:** Compares Doppler-reported speed against Haversine-derived speed (`DriftAnalytics`, `SessionAnalytics`, `TripStats`).
  - **Performance Runs:** Segment-aware detection for acceleration (e.g., `0–100 km/h`, `0–60 mph`), braking, and standing-distance runs with confidence scoring (`PerformanceRuns`).
  - **Lap & Track Tools:** Lap analysis, landmark triggers, and disclosed track filtering/simplification (`TrackFilter`, `TrackSimplifier`, `TrackDecimator`), plus side-by-side session comparison (`SessionCompareScreen`).
- **Multi-Format Export & Import**
  - Export individual or batched sessions to **CSV**, **GPX 1.1**, **GeoJSON (RFC 7946)**, and **KML**, with round-trip session import support (`SessionImporter`, `BatchExporter`).

---

## Tech Stack

| Layer | Technology |
| :--- | :--- |
| **Language** | Kotlin `2.3.20` (Java 17 bytecode) |
| **UI** | Jetpack Compose (BOM `2026.03.01`), Material 3 |
| **Location & Maps** | Google Play Services Location (`21.2.0`), MapLibre GL Android SDK (`11.7.1`) |
| **Persistence** | Room (`2.8.4`, exported schemas v1–v4), DataStore Preferences (`1.1.1`) |
| **Serialization** | `kotlinx.serialization-json` (`1.7.3`) |
| **Testing** | JUnit 4, Kotlinx Coroutines Test, Robolectric (`4.14.1`), Room Testing, Compose UI Test |
| **SDK Targets** | `minSdk 29` / `targetSdk 36` / `compileSdk 36` |

---

## Project Structure

```text
app/src/main/java/com/example/gpsspeedlogger/
├── data/          # Room entities (Session, LocationPoint, Marker), DAOs, migrations, repositories
├── domain/        # Pure Kotlin telemetry logic (DriftAnalytics, PerformanceRuns, LapAnalysis, TrackFilter, etc.)
├── export/        # Serializers & round-trip import/export (CSV, GPX, GeoJSON, KML, BatchExporter)
├── service/       # Foreground LocationLoggingService & live telemetry bus
├── theme/         # Instrument color palette, typography, and dimensions
├── ui/            # Jetpack Compose screens: HUD, Analytics, Sessions, Track Inspector, Compare, Settings
└── utils/         # Speed unit conversions, Haversine/location helpers, map tile sources, decimation
```

---

## Getting Started

### Prerequisites
- Android Studio (supporting AGP `9.0.1` and JDK 17)
- Android SDK 36 (`minSdk 29` device or emulator for running the app)

### Build & Run
1. Clone the repository:
   ```bash
   git clone https://gitlab.com/thesis-ichi/veloce.git
   cd veloce
   ```
2. *(Optional)* Add a custom `CARTO_API_KEY` in `local.properties` if you want to override the default basemap key:
   ```properties
   CARTO_API_KEY=your_key_here
   ```
3. Build the debug APK:
   ```bash
   ./gradlew assembleDebug
   ```
4. Run unit tests:
   ```bash
   ./gradlew test
   ```

---

## Documentation
- [PRODUCT.md](PRODUCT.md) — Product scope, target users, hardware capabilities, and instrument principles.
- [DESIGN.md](DESIGN.md) — Color tokens, typography scale, and visual system.
