# Agent Work Order — GPS Speed Logger

> Paste this whole file into an agentic coding session running in the repo root
> (`C:\Users\Ichi\Documents\speedlog`). Companion analysis: `docs/IMPROVEMENT_PLAN.md`.
> Run phases in order. Each phase is independently shippable — build, test, and stop for
> review at each phase gate.

---

## 1. Mission

You are implementing a staged upgrade to **GPS Speed Logger**, an offline-first Android
telemetry instrument (Kotlin, Jetpack Compose, Room, MapLibre GL, Play Services Location).
The app records GPS fixes into a local SQLite database during a driving/boating session,
renders a speed-gradient track on a dark vector map, and exports CSV.

Your job is to (a) fix measurement-integrity defects, (b) introduce a real session data
model, and (c) build the performance-instrumentation and diagnostics features the product
positioning promises but the code does not implement.

**Read these first and treat them as binding specs:**
- `PRODUCT.md` — users, purpose, constraints, product principles
- `DESIGN.md` — the design system (colors, typography, spacing, named rules)
- `AGENTS.md` — repo conventions, including the graphify knowledge graph
- `docs/IMPROVEMENT_PLAN.md` — the full findings this work order derives from

---

## 2. Non-negotiable constraints

1. **Zero network dependency for core function.** No analytics, no accounts, no cloud sync,
   no crash reporters, no new network calls. The only permitted network traffic is basemap
   tiles, and that must degrade gracefully offline.
2. **Ground truth over smoothing.** Never overwrite, discard, or silently filter raw
   recorded points. Filtering is *derived* and always disclosed in the UI with a count of
   excluded points and the active threshold.
3. **No data loss on migration.** Every schema change ships a tested Room `Migration`.
   Never use `fallbackToDestructiveMigration()`.
4. **Design system compliance.** Use the tokens in `DESIGN.md` and the existing
   `theme/Color.kt` / `theme/Type.kt` constants. Do not introduce new colors, new fonts, or
   Material You dynamic color. Honor the named rules: Color Role Exclusivity, Ambient Slate,
   Zero-Jitter Monospace, Border Definition.
5. **Minimum touch target 48×48 dp; minimum text size 11 sp.** No exceptions.
6. **Keep the existing package structure** (`data/`, `service/`, `ui/`, `utils/`, `theme/`).
   Add `domain/` for analytics/algorithms and `export/` for serializers.
7. **Kotlin only, Compose only.** No new XML layouts. Existing minSdk is 29, targetSdk 36.
8. Do not add dependencies without stating why in the phase summary. Preferred additions if
   needed: Hilt, `androidx.datastore:datastore-preferences`, `kotlinx-serialization-json`
   (already in the version catalog as a plugin).

---

## 3. Working method

- Before touching code in an area, query the knowledge graph:
  `graphify query "<question>"`, `graphify path "<A>" "<B>"`, `graphify explain "<concept>"`.
  After each phase, run `graphify update .`.
- Build with `./gradlew :app:assembleDebug` and run `./gradlew :app:testDebugUnitTest` after
  every phase. Both must pass before you move on.
- Write the tests **in the same phase** as the code they cover, not at the end.
- Commit per phase with a message naming the phase and the defects closed.
- At each phase gate, output: what changed, files touched, tests added, anything you
  deliberately deferred, and any assumption you had to make.
- If a requirement here conflicts with something you find in the code, say so and propose
  the resolution rather than silently picking one.

---

## 4. Phase 1 — Measurement integrity

**Goal:** the numbers the app reports become defensible. No UI features yet.

### 4.1 Fix the time base
In `service/LocationLoggingService.processLocation()`:
- Persist `location.time` as `timestampUtc` (fix time, not insert time).
- Add `elapsedRealtimeNanos: Long` to `LocationPoint` and persist
  `location.elapsedRealtimeNanos`.
- Compute every Δt used for speed, distance rate, and duration from the **monotonic**
  elapsed-realtime value. Use `timestampUtc` only for display, sorting, and export.
- Guard against non-positive Δt (drop the derived speed, keep the point).

### 4.2 Serialize the ingestion pipeline
Replace the per-fix `serviceScope.launch { }` with a single-consumer pipeline: a
`Channel<Location>(capacity = UNLIMITED)` drained by one coroutine, or
`Dispatchers.IO.limitedParallelism(1)`. Reading `lastLocationPoint`, computing the delta,
inserting, and updating `lastLocationPoint` must be one uninterrupted critical section.
Insert order must equal fix order.

### 4.3 Segment boundaries
- Add `segmentIndex: Int` to `LocationPoint` (default 0).
- Increment on resume from pause, and whenever the gap since the previous fix exceeds a
  configurable `SEGMENT_BREAK_SECONDS` (default 30).
- Distance, calculated speed, and elevation delta must **never** be computed across a
  segment boundary. The first point of a new segment has `calculatedSpeedMps = null`.
- The map must render one LineString per segment rather than one continuous line.

### 4.4 Quality flags and a derived filter
- Add `qualityFlags: Int` to `LocationPoint` (bitmask). Set flags at ingest for:
  accuracy above threshold, implied speed above a plausibility ceiling (default 400 km/h),
  displacement below the accuracy radius (jitter-while-stationary), missing Doppler speed.
- Introduce `domain/TrackFilter.kt` with a `FilterConfig(maxAccuracyMeters, maxPlausibleMps,
  minDisplacementFactor)` and a pure function producing a filtered view of a point list.
- **Store every raw point regardless of flags.** Filtering happens only at analytics and
  render time.

### 4.5 Rewrite `SessionAnalytics`
Move to `domain/SessionAnalytics.kt`. It must:
- Accept a `FilterConfig` and report `excludedPointCount` / `totalPointCount`.
- Compute **time-weighted** averages; expose `avgOverallMps` and `avgMovingMps` separately.
- Compute max speed from accuracy-gated points only, plus a `maxSustainedMps` (highest speed
  held for ≥ 3 consecutive seconds) — the sustained figure is the one the KPI card shows,
  with the instantaneous peak available underneath.
- Skip all cross-segment deltas.
- Elevation: hysteresis threshold of 3 m (configurable) for gain **and loss**, and use the
  barometer (`Sensor.TYPE_PRESSURE`) as the elevation source when the device has one,
  falling back to GPS altitude. Record which source was used.
- Remove `colorHex` from `SpeedBracket`; brackets become a `SpeedBracketId` enum mapped to
  theme colors in the UI layer. Bracket thresholds must be expressed in the user's selected
  unit, with correct labels for KM/H, MPH, and KNOTS.

### 4.6 Fix session ordering (interim)
Change `getAllSessionIds()` to
`SELECT sessionId FROM location_points GROUP BY sessionId ORDER BY MAX(timestampUtc) DESC`.
(Phase 2 replaces this entirely.)

### 4.7 Room migration + indices
- Bump the DB to version 2 with a real `Migration(1, 2)` adding the new columns.
- Set `exportSchema = true` and wire the schema directory into the Gradle config.
- Add `@Index(value = ["sessionId", "timestampUtc"])` to `LocationPoint`.

### 4.8 Tests (required to close this phase)
- `LocationUtils.calculateHaversineDistance`: known reference pairs to ±0.5 %, identical
  points → 0, antimeridian crossing, polar case, symmetry.
- `SpeedUnit`: conversion factors, formatting at boundaries, null input, unit rotation.
- `SessionAnalytics`: empty list, single point, all-idle track, track with a segment break
  (assert the gap distance is **not** counted), time-weighted vs sample-weighted divergence
  on a deliberately uneven sample interval, elevation hysteresis.
- `TrackFilter`: each quality flag triggers on the right input and on nothing else.
- Room migration test 1 → 2 with `MigrationTestHelper`.

**Phase gate:** all tests green; a recorded pause/resume session reports a distance equal to
the sum of its segments; no session reports a max speed derived from a single outlier fix.

---

## 5. Phase 2 — Session model and architecture

**Goal:** sessions become first-class, and the data layer becomes something you can test.

### 5.1 `sessions` table
```
sessions(
  id: String PK,
  startedAtUtc: Long,
  endedAtUtc: Long?,
  label: String?,            // user-editable, defaults to a formatted timestamp
  vehicle: String?,
  notes: String?,
  unitAtCapture: String,
  segmentCount: Int,
  pointCount: Int,
  summaryJson: String?       // serialized SessionAnalytics, written on stop
)
```
- FK from `location_points.sessionId` with `ON DELETE CASCADE`.
- The row is created when the user presses START — **before the first fix** — so a run with
  zero fixes still appears in the list and can be deleted.
- `endedAtUtc`, `pointCount`, and `summaryJson` are written on stop. Recompute lazily if
  `summaryJson` is null (e.g. after a process kill mid-session).
- DB version 3 with a migration that back-fills `sessions` from existing
  `location_points` groups. **Existing user data must survive.**

### 5.2 Repository layer
Create `data/SessionRepository.kt` as the single entry point to the database. The ViewModel,
the service, and the exporters all go through it. Delete `DataRepository.kt` /
`DefaultDataRepository.kt` (dead scaffolding emitting `listOf("Android")`).

### 5.3 Dependency injection
Introduce Hilt. `AppDatabase`, `SessionRepository`, `SettingsRepository`, and the location
client become injected singletons. `AppDatabase.getDatabase(context)` must no longer be
called from three separate places.

### 5.4 Settings persistence
Create `data/SettingsRepository.kt` backed by DataStore Preferences, replacing the ad-hoc
`SharedPreferences` reads scattered through the ViewModel. Keys: speed unit, accuracy
threshold, plausibility ceiling, segment-break seconds, sample interval, auto-pause on/off,
keep-screen-on, speed-alert threshold, default export format, elevation source preference.
**Keep the service's logging-state flags in SharedPreferences** — they are read
synchronously on service restart and must not become suspending.

### 5.5 Performance fixes
- Batch inserts: buffer up to 10 points or 5 seconds, flush on pause/stop/destroy and on
  low-memory. No data may be lost if the process is killed — flush before `stopSelf()`.
- Enable WAL journal mode.
- Delete the 1 Hz `LaunchedEffect` polling loop in `MainContent`; collect the session flow
  once and drive the elapsed-time display from a local ticker.
- `SessionDeckItem` reads the cached summary from the `sessions` row — no per-row Flows.
- Analytics computation moves off the composition thread (`flowOn(Dispatchers.Default)`).
- Add a downsampled DAO query for chart rendering; keep full resolution for export only.
- Wrap `deleteSessions` in `@Transaction`.

### 5.6 Tests
DAO tests against an in-memory database (insert/query/cascade delete/ordering), migration
tests 2 → 3 including the back-fill, and a repository test for the batching flush semantics.

**Phase gate:** a device with existing recorded sessions upgrades cleanly and shows every
old session with correct ordering, labels, and summaries.

---

## 6. Phase 3 — Surface correctness

### 6.1 Live location independent of the database
Add a foreground-only live location source (a `LocationRequest` active while the app is
visible, whether or not a session is recording). The HUD binds to it. When there is no
current fix, show `NO FIX` / `STANDBY` — **never** a stale speed from a previous session.
`getLastPoint()` across all sessions is removed from the live path.

### 6.2 Dark app theme
Replace `android:Theme.Material.Light.NoActionBar` with a dark `NoActionBar` theme whose
window background is `ChartNavy` (`#0A1420`), plus a matching splash screen. Eliminate the
white cold-start flash. Verify light/dark system settings both render dark.

### 6.3 Map hardening (`ui/map/SpeedMapView.kt`)
- Remove the double `mapView.onDestroy()` (observer + `onDispose`).
- Add `onSaveInstanceState` handling.
- Add a `setStyle` error path: on failure show a Signal Coral banner with a RETRY action;
  the track, position dot, and scrubber must still render over an empty canvas.
- Render one LineString per segment (from Phase 1.3).

### 6.4 Replace `TrackDecimator` with Douglas–Peucker
Move to `domain/TrackSimplifier.kt`. Epsilon derived from zoom so the drawn line stays within
~1 px of the true path. Pin first point, last point, max-speed point, and every segment
boundary. Test: assert maximum perpendicular deviation is bounded, and endpoints preserved.

### 6.5 Real navigation
Replace the `var selectedDetailSessionId` + `BackHandler` pattern with Navigation 3 (already
a declared dependency) or, if that proves awkward, at minimum `rememberSaveable` so
navigation state survives process death. Routes: main, session detail, fullscreen map,
settings.

### 6.6 Settings screen
Build the settings UI on top of `SettingsRepository`. Group into: Units & Display,
Recording (interval, accuracy gate, auto-pause, segment break), Cockpit (keep screen on,
HUD mode, night dimming), Export (default format, destination), Data (DB size, bulk delete,
vacuum), About (version, offline/no-telemetry statement).

### 6.7 Accessibility pass
- Every `IconButton` at least 48×48 dp.
- No text below 11 sp anywhere. Fix `MapHeatmapLegend` (currently 8–9 sp) and the
  background-location warning banner.
- Real `contentDescription` on every meaningful icon; `null` only for genuinely decorative ones.
- The tab row gets `Role.Tab` + `selectableGroup()` semantics.
- The live speed numeral gets `liveRegion = LiveRegionMode.Polite` and a spoken description
  that does not fire on every frame.
- Add `testTag`s to every interactive element and every telemetry readout.
- Extract all user-facing strings to `strings.xml`.

**Phase gate:** an accessibility scan reports no touch-target or contrast failures, and the
app never shows a stale or fabricated live speed.

---

## 7. Phase 4 — The instrument features

### 7.1 Performance run detection (`domain/PerformanceRuns.kt`)
Pure functions over a filtered, segment-aware point list:
- **Acceleration:** 0–100 km/h, 0–60 mph, 0–200 km/h, 60–130 mph, 100–200 km/h. Detect runs
  automatically — a run starts at a sustained near-zero baseline (< 2 km/h for ≥ 1 s) and
  ends at the target speed with monotonic acceleration throughout. Interpolate between
  samples for sub-sample-interval precision, and report a confidence figure derived from
  sample density and fix accuracy (a 1 Hz GPS cannot honestly claim ±0.01 s).
- **Braking:** 100–0 km/h and 60–0 mph time and distance, peak deceleration in g.
- **Standing distance:** 1/8 mi, 1/4 mi, 400 m, 1000 m elapsed time plus trap speed.
- Store results per session and keep an all-time personal-best table.
- UI: a **RUNS** tab in the session detail screen with a results table, and a live
  acceleration-timer readout in the cockpit during recording.

### 7.2 Lap and split markers
- A manual LAP button while recording (large target, haptic feedback).
- Optional geofenced start/finish line: drop a line on the map, auto-lap on crossing.
- New `markers(id, sessionId, timestampUtc, type, label, lat, lon)` table (DB version 4 +
  migration). Types: LAP, WAYPOINT, PAUSE_BOUNDARY.
- Per-lap table with time, delta-to-best, max/avg speed; highlight the best lap; compute a
  theoretical-best lap from best sectors.

### 7.3 Drift diagnostics (`domain/DriftAnalytics.kt`)
Compare the Doppler stream (`gpsSpeedMps`) against the Haversine stream
(`calculatedSpeedMps`): mean bias, RMSE, max divergence, p95 deviation, Pearson correlation,
and divergence bucketed by horizontal accuracy. Flag time windows where divergence exceeds a
threshold. UI: a **DRIFT** card in session detail plus a delta-over-time chart with the same
scrub interaction as the existing speed chart. This is the "sensor drift diagnostics" the
product positioning already claims.

### 7.4 Live analytics in the cockpit and the notification
- Add live **distance**, live max, live avg, live elevation to the telemetry deck. Distance
  is the most-wanted missing live field.
- Add a rolling 60-second speed sparkline above the deck.
- Rewrite the notification to show live speed, distance, and elapsed time, updated at most
  once per second, with working Pause/Resume/Stop actions (verify the actions still work
  after a process restart).

### 7.5 Cockpit HUD mode
- Keep-screen-on while recording (respect the setting).
- A full-screen speed-only mode: single very large monospace numeral, minimal chrome,
  one tap to exit.
- Optional horizontally-mirrored rendering for windshield reflection.
- Night auto-dim, and a landscape layout for the main screen.

### 7.6 Speed alerts and auto-pause
- Configurable over-speed threshold with audible tone + haptic + Signal Coral HUD state.
- Auto-pause when stationary for N seconds; auto-resume on movement. Auto-pause must create
  a segment boundary, and the UI must clearly distinguish auto-pause from manual pause.

**Phase gate:** a recorded test drive produces a 0–100 time, a lap table, and a drift report,
all consistent with the exported raw CSV when recomputed by hand.

---

## 8. Phase 5 — Data portability

- **GPX 1.1 export** with `<trk>` / `<trkseg>` per segment, `<ele>`, `<time>`, and speed +
  accuracy in a `<extensions>` block. Must validate against the GPX 1.1 schema and open
  correctly in at least one mainstream GIS/mapping tool.
- **GeoJSON export**: a `FeatureCollection` of `LineString` features per segment carrying
  speed properties, plus optional `Point` features for markers.
- **KML export** for Google Earth.
- **CSV improvements:** a commented metadata header (app version, device model, session id,
  label, unit, filter config, point count, timezone), explicit UTF-8 with BOM for Excel,
  ISO-8601 timestamp column alongside the epoch column, and the new columns
  (`segment_index`, `quality_flags`, `elapsed_realtime_ns`).
- **Batch export** of multiple selected sessions into one folder or zip.
- **Import** of previously exported GPX and CSV back into the database as a new session.
- **Cache hygiene:** purge `cacheDir/exports` on app start and after a share completes.
- Move `context.startActivity` for the share sheet out of the IO dispatcher into the UI layer.
- Tests: round-trip export → import → assert point-for-point equality within float tolerance.

---

## 9. Phase 6 — Field readiness

- **Offline maps:** cache the CARTO style JSON locally on first fetch; use MapLibre's
  `OfflineManager` to let the user download a bounded region with a size estimate and a
  progress UI; manage/delete downloaded regions from settings; render the track over a plain
  `ChartNavy` canvas when no basemap is available, with a clear "OFFLINE BASEMAP" indicator.
  This is what makes PRODUCT.md's "offline-capable" claim true.
- **Battery profiles:** High Accuracy (1 s), Balanced (2 s), Endurance (5 s + distance
  filter). Show an estimated battery drain per hour. Add `setMinUpdateDistanceMeters` and
  `setWaitForAccurateLocation`.
- **Android 14+ foreground-service hardening:** if location permission is revoked mid-session,
  stop the service, post a Signal Coral notification explaining why, and mark the session as
  ended-early rather than sitting in a useless foreground state. Guard against
  `ForegroundServiceStartNotAllowedException` when starting from the background.
- **Session compare:** overlay two sessions' speed traces on shared axes and both routes on
  one map, with per-KPI deltas.
- **Session list improvements:** multi-select (wire up the existing unused
  `MainViewModel.deleteSessions`), search by label, sort by date/distance/max speed.
- **Trip dashboard:** all-time distance, total time, personal bests, distance-by-week chart.

---

## 10. Phase 7 — Release hygiene

- Change `applicationId` off the `com.example.*` template namespace and adopt a versioning
  scheme.
- Set `allowBackup="false"` (or write explicit exclude rules for the database) so recorded
  traces never leave the device, and state that guarantee in the About screen.
- Create `proguard-rules.pro` (currently referenced but missing) with keep rules for Room,
  MapLibre, and the serialization models; enable `isMinifyEnabled = true` and
  `isShrinkResources = true` for release; verify a minified release build actually runs.
- Move `CARTO_API_KEY` out of source into `local.properties` → `BuildConfig` (enable
  `buildConfig = true`), and delete the unit-test assertion that pins the literal key value.
- Remove unused dependencies: `osmdroid` from the version catalog, and `navigation3` /
  `lifecycle-viewmodel-navigation3` / `kotlin-serialization` if Phase 3/5 did not adopt them.
- Set up release signing config (keystore path from `local.properties`, never committed).
- Add a `README.md`: what it is, how to build, the CSV/GPX schema, the privacy guarantee.

---

## 11. Definition of done (all phases)

- `./gradlew :app:assembleDebug :app:assembleRelease :app:testDebugUnitTest` all pass.
- Unit-test coverage of `domain/` and `utils/` is meaningful — every math function has tests
  for its edge cases, not just its happy path.
- Room migrations 1 → 2 → 3 → 4 are each covered by a migration test, and an upgrade from a
  pre-existing v1 database preserves every point and produces correct back-filled sessions.
- No user-facing string is hardcoded in Kotlin.
- No touch target below 48 dp; no text below 11 sp.
- The app launches, records, pauses, resumes, stops, and exports correctly with **airplane
  mode on**.
- Every number shown in the UI can be reproduced from the exported raw data.
- `graphify update .` has been run and the graph reflects the final structure.

---

## 12. Explicitly out of scope

Do not add: cloud sync, user accounts, analytics or crash reporting SDKs, ads, social
sharing beyond the OS share sheet, Material You dynamic color, a light theme, AI/ML features,
or any dependency that phones home. Do not restyle the app — the design system in `DESIGN.md`
is settled; you are implementing within it, not revising it.
