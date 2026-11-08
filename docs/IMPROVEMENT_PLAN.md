# GPS Speed Logger — Improvement Plan

Review date: 2026-08-30
Scope reviewed: `app/src/main` (24 Kotlin files, ~4.2k LOC), Gradle config, manifest, resources, tests.

---

## 0. What the app is today

A single-Activity Compose app with one real screen (`MainScreen`) plus two nested "screens"
(`SessionDetailScreen`, `FullscreenMapScreen`) swapped by boolean state. A `START_STICKY`
foreground service (`LocationLoggingService`) writes one Room row per GPS fix. Sessions exist
only as a `sessionId` string column — there is no session table. A MapLibre GL vector map
renders a speed-gradient track. CSV export goes to `Downloads/GPSSpeedLogger` via MediaStore.

It works, and the visual language is strong and consistent. The gaps are concentrated in
**data integrity of the measurements themselves**, **the session model**, and **the features
the stated user (performance test drivers, telemetry engineers) would actually reach for**.

---

## 1. Tier 0 — Correctness and data-integrity defects

These undermine the product's own headline principle ("Ground Truth Over Smoothing").
Fix these before adding features.

### 1.1 Timestamps are recorded at DB-write time, not fix time
`LocationLoggingService.processLocation()` uses `System.currentTimeMillis()` inside a coroutine
launched after the callback fires. Consequences:
- Δt between points includes coroutine dispatch + DB latency jitter, so
  `calculatedSpeedMps = distance / Δt` inherits that jitter as speed noise.
- Wall-clock is not monotonic; an NTP correction or manual clock change mid-session
  produces negative or absurd Δt.

**Fix:** store `location.time` as the UTC timestamp, and additionally persist
`location.elapsedRealtimeNanos` as a monotonic clock. Compute all Δt from the monotonic
value; use UTC only for display and export.

### 1.2 Concurrent writes race on `lastLocationPoint`
Each fix does `serviceScope.launch { ... }`. Two fixes arriving close together both read
`lastLocationPoint`, both may find it `null`, both hit the DB, and both compute their delta
against the same predecessor. Row insert order is also not guaranteed.

**Fix:** serialize ingestion — a `Channel<Location>` consumed by a single coroutine, or
`Dispatchers.IO.limitedParallelism(1)`, or a `Mutex`. The delta computation must be a
single critical section.

### 1.3 Pause/resume creates a phantom straight-line "teleport"
Pause keeps `lastLocationPoint` in memory. On resume, the first new fix is diffed against
the pre-pause point, so `SessionAnalytics.totalDistanceMeters` includes a straight line
across the entire paused interval, and the map draws a straight segment through it.

**Fix:** add a `segmentIndex: Int` column, increment on resume, and never compute
distance/speed across a segment boundary. Also break the map LineString at boundaries.
Apply the same rule to any gap > N seconds (signal loss in a tunnel behaves identically).

### 1.4 Session ordering is arbitrary
`getAllSessionIds()` is `SELECT DISTINCT sessionId ... ORDER BY timestampUtc DESC`. SQLite
accepts this but sorts by the timestamp of *an arbitrarily retained row per group*, not by
the session's start or end. Verified against SQLite 3.49: with rows a=(1,9), b=(5,2), c=(7),
the query returns `c, b, a` — ordered by a first-seen row, not by max. So the "most recent
session" is not reliably first in the list.

**Fix:** a real `sessions` table (see 2.1), ordered by `startedAtUtc DESC`. Interim fix:
`SELECT sessionId FROM location_points GROUP BY sessionId ORDER BY MAX(timestampUtc) DESC`.

### 1.5 No accuracy gate → distance and max-speed drift
Every fix is recorded and every fix contributes to distance and max speed, regardless of
`horizontalAccuracyMeters`. A parked phone with ±30 m accuracy accumulates hundreds of
meters of phantom distance; one bad fix sets a bogus `MAX SPEED`, which is the single most
looked-at number in the app.

**Fix (product-principle compatible):** never discard raw data — store every fix. Add a
`qualityFlags` column and compute analytics over a *filtered view* with a user-configurable
accuracy threshold (default ~20 m), a plausibility limit on inter-point speed, and a
min-displacement gate. Surface "N of M points excluded" in the UI so the filtering is
transparent rather than hidden smoothing.

### 1.6 Average speed is sample-weighted and includes idle time
`SessionAnalytics` averages per-sample. Sample intervals vary (1–2 s, longer on signal loss),
so the mean is biased toward densely-sampled stretches, and it silently mixes moving and
stationary samples.

**Fix:** time-weighted average, and report `avgOverall` and `avgMoving` as separate KPIs.

### 1.7 Elevation gain is noise accumulation
Raw GPS altitude has ±10–15 m error; the code accumulates every positive delta above 0.5 m.
Over an hour this returns a large, meaningless number.

**Fix:** raise the hysteresis threshold (3–5 m) or apply a median/Kalman filter, and fuse
`Sensor.TYPE_PRESSURE` when the device has a barometer. Report elevation *loss* too.

### 1.8 Live speed readout is stale when idle
`MainViewModel.lastPoint` is `SELECT * FROM location_points ORDER BY timestampUtc DESC LIMIT 1`
across *all* sessions. When not recording, the HUD displays the last speed from a previous
session as if it were live.

**Fix:** a live-location channel independent of the DB (a foreground-only `LocationRequest`
while the app is visible), and a "NO FIX / STANDBY" state that never shows a stale number.

### 1.9 `TrackDecimator` does not do what its doc says
The KDoc claims it preserves "sharp directional turns"; the implementation is plain
step-sampling (and `abs`, `max`, `sqrt` are imported but unused). At high decimation ratios
corners get cut and the drawn route diverges from the recorded route.

**Fix:** Douglas–Peucker (or Visvalingam–Whyatt) with a pixel-space epsilon derived from
current zoom, keeping first/last/max-speed points pinned.

### 1.10 Map view lifecycle double-destroy
`SpeedMapView` calls `mapView.onDestroy()` from both the `ON_DESTROY` observer and
`onDispose`. There is also no `onSaveInstanceState`, and `setStyle` has no error callback —
if the CARTO style fails to load (offline, key rejected) the map is silently blank forever
with no retry and no message.

### 1.11 App theme is a **light** theme
`themes.xml` uses `android:Theme.Material.Light.NoActionBar`. On a dark-cockpit night-driving
app this produces a white window background flash on every cold start and light-styled
system bars. Should be a dark `NoActionBar` theme with the `ChartNavy` window background and
a matching splash.

---

## 2. Tier 1 — Missing features, ranked by value to the stated user

The product doc names "performance test drivers" and "sensor drift diagnostics." Neither is
actually implemented. These are the highest-leverage additions.

### 2.1 A real Session entity (foundation for almost everything below)
Today a session with zero fixes does not exist at all — press START, lose GPS, press STOP,
and the run vanishes. There is nowhere to put a name, vehicle, notes, or cached summary.

Add `sessions(id, startedAtUtc, endedAtUtc, label, vehicle, notes, unitAtCapture,
pointCount, summaryJson)` with FK + `ON DELETE CASCADE`, plus indices on
`location_points(sessionId, timestampUtc)`. Cache the computed `SessionAnalytics` on stop so
the list and detail screens don't recompute over the full track.

### 2.2 Performance-run instrumentation — the actual missing product
- **Acceleration timers:** 0–100 km/h, 0–60 mph, 100–200, 60–130, with best-of-session and
  all-time bests. Detect runs automatically from the speed trace (launch detection at a
  sustained-zero baseline) and let the user tag them manually.
- **Braking distance / deceleration:** 100–0, peak g, stopping distance.
- **Standing distance timers:** 1/8 mile, 1/4 mile, 400 m, 1000 m with trap speed.
- **Lap / split markers:** manual lap button plus geofenced start/finish line; per-lap table
  with delta-to-best; a "theoretical best lap" from best sectors.

This is what turns the app from a logger into an instrument for its stated audience, and all
of it is computable from data already being recorded.

### 2.3 Sensor drift diagnostics (promised in PRODUCT.md, absent in code)
The dual pipeline exists but nothing compares the two streams. Add a **Drift** analytics card
and chart: mean bias (Doppler − Haversine), RMSE, max divergence, 95th-percentile deviation,
correlation, and divergence-vs-accuracy scatter. Flag windows where the two disagree beyond a
threshold — that is exactly the "sensor drift diagnostics" the positioning claims.

### 2.4 Live in-session analytics
The live deck shows duration, points, bearing, lat/lon — but **not distance**, which is the
first thing anyone wants while driving. Add live distance, live max, live avg, live
elevation, and a rolling last-60-s sparkline. Put live speed + distance + duration in the
**notification** too (currently static text).

### 2.5 Export formats beyond CSV
Stated use case is "Python, MATLAB, Excel, GIS." Missing: **GPX 1.1** (universal for GIS and
every mapping tool), **GeoJSON**, **KML**. Also missing: multi-session batch export, a
metadata/header block (device, app version, unit, filter settings, point count), a
session-summary JSON sidecar, and **import** (re-open a previously exported GPX/CSV).
Cache files under `cacheDir/exports` are never cleaned up.

### 2.6 Offline maps
PRODUCT.md claims "offline-capable" and "complete functional independence from network," but
the basemap style is fetched live from `basemaps.cartocdn.com` on every launch with no cached
style, no offline tile pack, and no failure UI. Use MapLibre's `OfflineManager` to let the
user download a region, cache the style JSON locally, and fall back gracefully.

### 2.7 Cockpit / HUD mode
For a windshield-mounted instrument: keep-screen-on while recording, a full-screen
speed-only mode with a very large numeral, an optional mirrored-text HUD projection mode,
auto-dimming at night, and landscape layout. Currently the screen sleeps mid-run and there is
no landscape treatment at all.

### 2.8 Settings screen
There is none — the only preference is the unit toggle. Needs: sample rate / update interval,
accuracy gate threshold, auto-pause on stationary, keep-screen-on, speed alert threshold,
default export format, map style, distance filter, and a data-management section
(total DB size, bulk delete, vacuum).

### 2.9 Other worthwhile features
- **Speed alerts** — audible/haptic over-limit alarm, essential for test runs.
- **Auto-pause / auto-resume** on stationary, to keep idle time out of runs and save battery.
- **Session compare** — overlay two sessions' speed traces and routes on the same axes.
- **Multi-select in the session list** (`deleteSessions` already exists in the ViewModel but
  no UI ever calls it).
- **Session search / filter / sort** by date, distance, max speed, label.
- **Trip statistics dashboard** — all-time totals, personal bests, distance by week.
- **Waypoint / marker capture** during a run (a one-tap "mark this spot" button).

---

## 3. Tier 2 — Performance and scale

- **No DB indices.** `location_points` has only the autoincrement PK. Every session query
  full-scans. Add `@Index(value = ["sessionId", "timestampUtc"])`. This is the single
  cheapest performance win.
- **One transaction per GPS fix.** Batch inserts (buffer ~10 points or 5 s, flush on
  pause/stop/destroy) and enable WAL.
- **`SessionAnalytics.calculate` runs on the composition thread** inside `remember(points)`.
  On a 50k-point session this jank's the detail screen open. Move it to a `flowOn(Default)`
  pipeline or read the cached summary from the session row.
- **Whole track loaded into memory** by `getPointsForSession` for chart, map, and analytics
  simultaneously. Add a downsampled query for charts and keep full resolution only for export.
- **1 Hz polling loop** in `MainContent` calls `firstOrNull()` on two Room Flows every second,
  creating and tearing down two queries per second. Collect the flows once; drive elapsed
  time from a local ticker.
- **`SessionDeckItem` opens two Flows per row.** With 200 sessions that's 400 live queries.
  Replaced entirely by the cached session summary from 2.1.
- **`deleteSessions` loops without a transaction** — wrap in `@Transaction`.
- **Battery:** fixed `PRIORITY_HIGH_ACCURACY` @ 2 s with no `setMinUpdateDistanceMeters`,
  no adaptive interval, no auto-pause. Add a battery-saver profile.

---

## 4. Tier 3 — Production hygiene

- **`applicationId = "com.example.gpsspeedlogger"`** — still the template ID; unshippable.
  Also `versionCode 1 / versionName "1.0"` with no versioning scheme.
- **`allowBackup="true"`** with empty backup rules means GPS traces go to Google cloud backup
  by default — directly contradicts "100% on-device, zero external telemetry." Set
  `allowBackup="false"` or write real include/exclude rules, and say so in the UI.
- **`proguard-rules.pro` is referenced but does not exist**, and `isMinifyEnabled = false`
  for release. Enable R8 with keep rules for Room and MapLibre.
- **CARTO API key hardcoded** in `MapTileSources.kt` and asserted in a unit test. Move to
  `local.properties` → `BuildConfig` (`buildConfig = false` currently, so enable it), and
  delete the assertion that pins the literal key value.
- **`DataRepository` / `DefaultDataRepository` are dead scaffolding** emitting `listOf("Android")`.
  Delete them, and introduce a genuine repository layer: the ViewModel, the service, and
  `CsvExporter` all reach into `AppDatabase` independently today.
- **No DI.** `AppDatabase.getDatabase(context)` is called from three places. Hilt (or a small
  manual container) would make the service and ViewModel testable.
- **`exportSchema = false`, version 1, no migrations, no schema dir.** Any of the changes
  above will require a migration. Turn on schema export and add migration tests now.
- **Unused dependencies:** `navigation3`, `lifecycle-viewmodel-navigation3`, `osmdroid` (in the
  version catalog, replaced by MapLibre), `kotlin-serialization`. Either adopt Nav3 for real
  navigation (current nav is `var selectedDetailSessionId` + `BackHandler`, which loses state
  on process death — it isn't even `rememberSaveable`) or drop the dependency.
- **Android 14+ foreground-service hardening:** `requestLocationUpdates` catches
  `SecurityException` and then silently keeps a useless foreground service running with no
  user-visible error. Also no guard against `ForegroundServiceStartNotAllowedException`
  when started from the background.
- **`CsvExporter.shareSession` calls `context.startActivity`** from a `Dispatchers.IO` block.
  Move the intent launch to the main dispatcher / the UI layer.

---

## 5. Tier 4 — Testing, accessibility, and polish

### Testing
Two tests exist: a string assertion on a URL, and a compose smoke test. For an app whose
positioning is "uncompromising mathematical transparency," **none of the math is tested.**

Priority unit tests: `LocationUtils.calculateHaversineDistance` (known reference pairs,
antimeridian, poles, identical points), `SpeedUnit` conversions and formatting boundaries,
`SessionAnalytics.calculate` (empty, single point, idle-only, gaps, pause boundaries,
time-weighted average), `TrackDecimator` (endpoint preservation, max-speed preservation,
geometric error bound), CSV/GPX round-trip. Plus Room DAO tests with an in-memory DB and
migration tests.

### Accessibility
- `IconButton(modifier = Modifier.size(32.dp))` in `SessionDeckItem` — below the 48 dp
  minimum that DESIGN.md itself mandates.
- Font sizes down to **8–9 sp** in `MapHeatmapLegend` and the background-location warning —
  unreadable, and contradicts the "glanceable in 200 ms under direct sunlight" principle.
- `contentDescription = null` on meaningful icons (`GpsFixed` status, tab icons, REC badge).
- Tab row is a `clickable` `Row` with no `Role.Tab` / selection semantics.
- No `testTag`s anywhere, so UI tests can't address anything.
- A live-updating speed numeral needs `liveRegion` semantics or it will spam TalkBack.

### Internationalization
Every user-facing string is hardcoded in Kotlin; `strings.xml` contains only `app_name`.
`Locale.US` is used for number formatting throughout (correct for CSV, wrong for the UI).

### Design-layer leakage
`SpeedBracket` carries `colorHex: String` in the data layer, and the bracket thresholds
(0–20 / 20–50 / 50–80 / 80+) are hardcoded km/h even when the user has selected MPH or knots —
the labels lie in those units. Move colors to the theme and make thresholds unit-aware.

---

## 6. Suggested sequencing

| Phase | Theme | Contents |
|---|---|---|
| **1** | Data integrity | 1.1, 1.2, 1.3, 1.4, 1.5, 1.6, 1.7 + math unit tests |
| **2** | Foundation | 2.1 session entity + migration, indices, repository layer, DI, cached summaries |
| **3** | Correctness of surface | 1.8, 1.9, 1.10, 1.11, accessibility pass, settings screen (2.8) |
| **4** | The product | 2.2 performance runs, 2.3 drift diagnostics, 2.4 live analytics |
| **5** | Data portability | 2.5 GPX/GeoJSON/KML + import + batch export |
| **6** | Field readiness | 2.6 offline maps, 2.7 HUD mode, 2.9 alerts/auto-pause, battery profiles |
| **7** | Ship | Tier 3 hygiene, R8, signing, i18n, release build |

Phases 1–2 are prerequisites for everything else and should not be skipped or reordered.
