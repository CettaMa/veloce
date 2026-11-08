# Product

<!-- impeccable:product-schema 1 -->

## Platform

android

## Users
- Riders — road/track cyclists and track-day drivers — who start a recording before a run, glance at the live HUD while moving (vibration, direct sunlight, gloves), then review, compare and export sessions afterwards.
- Thesis research: the app is the instrument for a thesis evaluating GPS Doppler speed against position-derived (Haversine) speed; examiners and the researcher read session data as evidence.

## Product Purpose
Offline-first GPS speed logger: records GNSS fixes to a local Room database via a foreground service, shows live Doppler vs calculated speed, renders a speed-gradient track on a MapLibre vector map, and exports sessions (CSV, GPX, GeoJSON, KML). Success = numbers a rider trusts at a glance and a researcher can defend.

## Positioning
Instrument-grade honesty: every on-screen value traces to a recorded fix or a disclosed derivation; raw points are never overwritten or silently filtered.

## Operating Context
Phone mounted on handlebars/dash or in hand between runs; outdoors, high glare, intermittent or no network. Sessions reviewed later on the same device; exports shared via Android share sheet.

## Capabilities and Constraints
- Kotlin + Jetpack Compose only, minSdk 29 / targetSdk 36; Room, DataStore, MapLibre GL, Play Services Location.
- Zero network dependency for core function; only basemap tiles may use the network and must degrade offline. No accounts, analytics, cloud sync.
- Recording profiles: HIGH_ACCURACY (1 Hz), BALANCED (0.5 Hz), ENDURANCE (distance-filtered).
- Minimum touch target 48×48 dp; minimum text 11 sp.
- Hardware available: phone GNSS (fix, accuracy, Doppler speed, bearing, altitude). Not available: RTK, DGPS, HDOP/satellite count in the data model, IMU G-force, barometer-grade elevation, multi-band "dual GPS".

## Evidence on Hand
Recorded sessions in the on-device database. No testimonials, benchmarks, or VBOX comparisons exist; never fabricate telemetry, sensor states, or verification badges.

## Product Principles
1. Ground truth over smoothing — derived filtering is always disclosed with counts and thresholds.
2. Glanceability first — primary readouts legible in one sub-second glance.
3. Honest instrumentation — omit a readout rather than fake one.
4. Offline by default.

## Accessibility & Inclusion
Glove-friendly 48 dp targets, ≥11 sp text, live speed numeral uses polite liveRegion, meaningful icons carry contentDescription.
