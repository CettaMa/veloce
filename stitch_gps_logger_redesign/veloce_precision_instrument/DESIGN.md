---
name: Veloce Precision Instrument
colors:
  surface: '#121318'
  surface-dim: '#121318'
  surface-bright: '#38393f'
  surface-container-lowest: '#0d0e13'
  surface-container-low: '#1a1b21'
  surface-container: '#1e1f25'
  surface-container-high: '#292a2f'
  surface-container-highest: '#34343a'
  on-surface: '#e3e1e9'
  on-surface-variant: '#c5c9ae'
  inverse-surface: '#e3e1e9'
  inverse-on-surface: '#2f3036'
  outline: '#8f937a'
  outline-variant: '#454934'
  surface-tint: '#b0d500'
  primary: '#ffffff'
  on-primary: '#2a3400'
  primary-container: '#cbf230'
  on-primary-container: '#586c00'
  inverse-primary: '#536600'
  secondary: '#bdf4ff'
  on-secondary: '#00363d'
  secondary-container: '#00e3fd'
  on-secondary-container: '#00616d'
  tertiary: '#ffffff'
  on-tertiary: '#213145'
  tertiary-container: '#d3e4fe'
  on-tertiary-container: '#56657c'
  error: '#ffb4ab'
  on-error: '#690005'
  error-container: '#93000a'
  on-error-container: '#ffdad6'
  primary-fixed: '#cbf230'
  primary-fixed-dim: '#b0d500'
  on-primary-fixed: '#171e00'
  on-primary-fixed-variant: '#3e4c00'
  secondary-fixed: '#9cf0ff'
  secondary-fixed-dim: '#00daf3'
  on-secondary-fixed: '#001f24'
  on-secondary-fixed-variant: '#004f58'
  tertiary-fixed: '#d3e4fe'
  tertiary-fixed-dim: '#b7c8e1'
  on-tertiary-fixed: '#0b1c30'
  on-tertiary-fixed-variant: '#38485d'
  background: '#121318'
  on-background: '#e3e1e9'
  surface-variant: '#34343a'
typography:
  display-xl:
    fontFamily: JetBrains Mono
    fontSize: 64px
    fontWeight: '700'
    lineHeight: 68px
    letterSpacing: -0.03em
  display-xl-mobile:
    fontFamily: JetBrains Mono
    fontSize: 44px
    fontWeight: '700'
    lineHeight: 48px
    letterSpacing: -0.03em
  headline-lg:
    fontFamily: Space Grotesk
    fontSize: 24px
    fontWeight: '700'
    lineHeight: 30px
    letterSpacing: 0.04em
  headline-md:
    fontFamily: Space Grotesk
    fontSize: 18px
    fontWeight: '600'
    lineHeight: 24px
    letterSpacing: 0.02em
  title-sm:
    fontFamily: Space Grotesk
    fontSize: 14px
    fontWeight: '600'
    lineHeight: 18px
    letterSpacing: 0.05em
  body-md:
    fontFamily: Space Grotesk
    fontSize: 14px
    fontWeight: '400'
    lineHeight: 20px
    letterSpacing: 0em
  data-lg:
    fontFamily: JetBrains Mono
    fontSize: 28px
    fontWeight: '600'
    lineHeight: 32px
    letterSpacing: -0.02em
  data-md:
    fontFamily: JetBrains Mono
    fontSize: 18px
    fontWeight: '500'
    lineHeight: 22px
    letterSpacing: -0.01em
  data-sm:
    fontFamily: JetBrains Mono
    fontSize: 13px
    fontWeight: '500'
    lineHeight: 16px
    letterSpacing: 0em
  label-caps:
    fontFamily: JetBrains Mono
    fontSize: 10px
    fontWeight: '600'
    lineHeight: 12px
    letterSpacing: 0.12em
rounded:
  sm: 0.125rem
  DEFAULT: 0.25rem
  md: 0.375rem
  lg: 0.5rem
  xl: 0.75rem
  full: 9999px
spacing:
  gutter: 0.75rem
  margin: 1rem
  space-xs: 0.25rem
  space-sm: 0.5rem
  space-md: 0.75rem
  space-lg: 1rem
  space-xl: 1.5rem
---

## Brand & Style

The design system embodies a pure Nordic Precision and Swiss Technical ethos engineered for professional telematics, track-day telemetry, and extreme cycling dynamics. It strips away all decorative fluff, skeuomorphic badges, and generic SaaS trends in favor of an unapologetic, instrument-grade cockpit interface reminiscent of Wahoo ELEMNT, Hammerhead Karoo, and VBOX motorsport data loggers.

The aesthetic balances extreme functional legibility at high vibration and direct sunlight with an obsessively calibrated typographic hierarchy. Key visual traits include:
- **Obsidian Dark Canvas:** Ultra-deep matte charcoal and obsidian tones optimize OLED power efficiency and eliminate peripheral glare during high-speed operation.
- **Instrument-Grade Contrast:** High-voltage chromatic highlights (Hyper Lime and Precision Cyan) are deployed strictly for actionable states, active logging flags, and telemetry data peaks.
- **Utilitarian Rigor:** Monospaced data readouts anchor numerical precision, while geometric Swiss typography commands structural navigation and status metrics.
- **Sub-pixel Structural Fidelity:** Subtle structural separations rely on calibrated tonal stepping and hairline translucent grids rather than muddy drop shadows.

## Colors

The palette operates under a high-efficiency dark architecture tuned for track, road, and velodrome cockpits:

- **Primary (`#D8FF3E` - Hyper Lime):** The core operational indicator. Reserved for the primary action trigger (Start/Stop logging), live recording beacons, delta time gains, and top-tier telemetry outliers.
- **Secondary (`#00E5FF` - Precision Cyan):** Secondary telemetry vectors, live calculated speed curves, satellite lock indicators, and calibrated sensor feedback.
- **Tertiary (`#64748B` - Muted Slate):** Cartographic contours, secondary grid axes, deactivated state fills, and auxiliary timestamps.
- **Neutral Canvas Hierarchy:**
  - Base Void: `#090A0F` (True dark substrate)
  - Surface Tier 1: `#12141A` (Primary instrument cards and map base)
  - Surface Tier 2: `#1A1D24` (Data modules, input troughs, tab rails)
  - Surface Tier 3: `#222733` (Hover and active touch feedbacks)
- **Status Accents:**
  - Critical / Braking: `#FF3B30`
  - Caution / Sensor Warmup: `#FF9500`
  - High-Confidence Signal: `#30D158`

## Typography

The type system implements a strict dual-engine strategy:

1. **Geometric Command Engine (`Space Grotesk`):** Used for navigation headers, section categorizations, and modal interfaces. Set predominantly in uppercase with expanded tracking for immediate legibility during rapid glance cycles.
2. **Monospaced Telemetry Engine (`JetBrains Mono`):** Used across every numeric variable, unit label, graph coordinate, and hardware flag. Monospaced metrics eliminate visual layout jitter as real-time speed, G-force, and cadence oscillate at 10Hz/20Hz sampling frequencies.
3. **Hierarchy Rules:** Units of measurement (e.g., `KM/H`, `M`, `PTS`) always scale to 40% of the accompanying numeric glyph height and adopt a muted opacity (`rgba(255,255,255,0.4)`).

## Layout & Spacing

Telemetry dashboards demand an ultra-rational, compact data grid with minimal dead space while maintaining touch precision for gloved hands.

- **Grid Architecture:** 4-column fluid mobile grid collapsing into 2-column or 1-column telemetry split cards. Tablet/cockpit mount landscape dynamically transitions to a 12-column analytical array.
- **Rhythm & Gaps:** A baseline 4px grid dictates micro-spacing, while an 8px rhythm drives component padding. Compact gutters (`0.75rem`) maximize screen real estate for telemetry curves and route vectors.
- **Thumb Zones:** Primary control surfaces (Start/Stop logging, Session Splitting) occupy the bottom 25% of the mobile viewport, preventing accidental occlusion of the map and HUD.

## Elevation & Depth

This system decisively eliminates diffuse, simulated drop shadows and artificial skeuomorphic bevels. Visual separation is accomplished entirely through surface luminance stepping and hairline structural borders:

- **Flat Tonal Hierarchy:**
  - `Level 0 (Floor):` `#090A0F` — Base viewport background and raw map raster tile plane.
  - `Level 1 (Card Matrix):` `#12141A` — Primary telemetry data units.
  - `Level 2 (Active/Floating Surface):` `#1A1D24` — Floating HUD controllers, telemetry tooltips, and bottom navigation sheets.
- **Hairline Framing:** All elevated data containers utilize an ultra-fine 1px border rendered in `rgba(255, 255, 255, 0.08)`. When a data card enters an active or threshold-exceeded state, the border shifts dynamically to `rgba(216, 255, 62, 0.35)`.
- **Zero-Shadow Philosophy:** Drop shadows create visual mud under sunlight. In lieu of shadows, ambient back-glow is applied strictly to active state indicators via calibrated 12px blur radial halos matching the accent hex (`#D8FF3E` at 15% opacity).

## Shapes

In alignment with Swiss precision engineering, curvature is disciplined and minimal:

- **Precision Radius (`0.25rem` / `4px`):** Applied to telemetry badges, metric containers, chart markers, and system toggles. This prevents the "toy-like" roundness of consumer apps and mirrors machined aluminum bevels.
- **Structural Radius (`0.5rem` / `8px`):** Applied to primary metric cards, bottom action panels, and map overlays.
- **Action Radius (`rounded-lg` / `8px` to full pill where semantic):** The main recording button features a functional pill or soft corner to denote primary touch affordance without breaking the geometric rhythm.

## Components

### Primary Trigger (Start / Stop Logging)
- High-visibility full-bleed or centered block button clad in `#D8FF3E` with `#090A0F` bold typography (`Space Grotesk`, `700`, uppercase).
- Includes an integrated 8px blinking status pip (Solid Black on Lime in standby; Solid White on Red in active logging).
- Haptic-ready press state depressing slightly in scale (0.98x) with zero color fade.

### Telemetry Metric Cards
- Surface background `#12141A` bordered by `1px solid rgba(255, 255, 255, 0.08)`.
- Label placed top-left in `label-caps` (`#64748B`), paired with an inline unit indicator (`KM/H`, `G`, `M`) at the top right.
- Massive numeric readout anchored in `JetBrains Mono` (`data-lg` or `display-xl`), crisp white (`#FFFFFF`) or accented when hitting personal session records (`#D8FF3E`).

### Telemetry Charts & Curve Monitors
- Ultra-clean dark canvas with gridlines ruled at `1px` stroke using `rgba(255, 255, 255, 0.05)`.
- Primary telemetry curve (GPS Speed) drawn with `2px` solid `#D8FF3E`.
- Secondary comparison curve (Calculated Velocity/Reference Lap) drawn with `1.5px` dashed `#00E5FF`.
- Fill beneath curves utilizes a vertical linear gradient transitioning from `rgba(216, 255, 62, 0.18)` at the crest to `rgba(216, 255, 62, 0.0)` at the baseline.

### Session List Items
- Clean horizontal rows on `#12141A` separated by 1px dividers or grouped into distinct sub-cards.
- Title rendered in `Space Grotesk` uppercase (`#FFFFFF`), session ID and coordinate hash in `JetBrains Mono` (`#64748B`).
- Utility action icons (CSV Export, Share, Delete) stripped of background pill badges; direct vector glyphs with `rgba(255,255,255,0.6)` resting state and `#00E5FF` active state.

### Mode Toggles & Segmented Controls
- Monolithic rail background `#090A0F` with `#1A1D24` active slider thumb.
- Selected segment marked by a bottom 2px hairline border in `#D8FF3E` and active text color shifted to pure white.