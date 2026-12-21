# Light Sensor Monitor — User Manual

**App Package:** `com.example.lightsensorapp`  
**Version:** `1.0` (`minSdk 26`, `targetSdk 34`, Android 8.0–14)  
**Primary Interface:** Three-tab Jetpack Compose dashboard (**Monitor**, **Spatial & DLI**, **Config & Log**)

---

## Table of Contents
1. [Getting Started & Permissions](#1-getting-started--permissions)
2. [Tab 1: Monitor](#2-tab-1-monitor)
   - [Live Lux Readout & Environment Pills](#live-lux-readout--environment-pills)
   - [1-Second Recording, Clear & CSV Export](#1-second-recording-clear--csv-export)
   - [Audio "Geiger / Pitch" Light Finder](#audio-geiger--pitch-light-finder)
   - [Use-Case Preset Profiles](#use-case-preset-profiles)
   - [Sensor Fusion Insights](#sensor-fusion-insights)
   - [Session Statistics & Time-Window Selector](#session-statistics--time-window-selector)
   - [Interactive Dual-Series Sparkline & Touch Inspection](#interactive-dual-series-sparkline--touch-inspection)
3. [Tab 2: Spatial & DLI](#3-tab-2-spatial--dli)
   - [360° Polar Light Compass Radar](#360-polar-light-compass-radar)
   - [Daily Light Integral (DLI) & 24-Hour Exposure Chart](#daily-light-integral-dli--24-hour-exposure-chart)
4. [Tab 3: Config & Log](#4-tab-3-config--log)
   - [Sensor Calibration Multiplier & Zero Offset](#sensor-calibration-multiplier--zero-offset)
   - [Pocket / Covered-Sensor Guard](#pocket--covered-sensor-guard)
   - [Background Recording (Foreground Service)](#background-recording-foreground-service)
   - [Live Lux Threshold Alerts](#live-lux-threshold-alerts)
   - [Ambient-Adaptive Night-Comfort Theme & Automated Scheduled Backups](#ambient-adaptive-night-comfort-theme--automated-scheduled-backups)
5. [CSV Export Schema](#5-csv-export-schema)
6. [Missing Sensors & Graceful Fallbacks](#6-missing-sensors--graceful-fallbacks)
7. [Troubleshooting](#7-troubleshooting)

---

## 1. Getting Started & Permissions

1. Open **Light Sensor Monitor** on an Android device running Android 8.0 (API 26) or newer.
2. Live ambient light monitoring begins immediately if the device includes a hardware light sensor (`Sensor.TYPE_LIGHT`). If absent, the app displays a warning banner and disables recording and audio pitch sweep while remaining browsable.
3. **Optional Runtime Permission (Android 13+ / API 33+):**
   - `POST_NOTIFICATIONS` is requested gracefully when enabling **Lux Threshold Alert** or **Background Recording**.
   - If denied, all in-app visual warnings, calibration, subtle vibration alerts, CSV exports, charts, and local logging continue to work.
4. **No Internet or Cloud Permissions:** All readings remain stored locally on the device in a Room SQLite database (`light_database`, schema v2).

---

## 2. Tab 1: Monitor

### Live Lux Readout & Environment Pills
- Displays the current **calibrated lux** value in real time.
- Status indicator dot shows the current mode:
  - **Green:** Actively recording every 1 second.
  - **Slate / Gray:** Proximity sensor detects the screen is **Covered / Pocketed**.
  - **Red:** Active threshold alert or **High Thermal Risk** warning.
- **Environment Pill:** Automatically classifies ambient brightness:
  - `Dim Indoor` (< 50 lx)
  - `Indoor / Soft` (50–500 lx)
  - `Bright Office` (500–1,000 lx)
  - `Overcast Outdoor` (1,000–10,000 lx)
  - `Direct Sunlight` (> 10,000 lx)
  - `Sensor Covered` (when proximity obstruction is active)
- **Battery Temperature Pill:** Displays live device battery temperature (`°C`) from `ACTION_BATTERY_CHANGED`, highlighted red above `38.0°C`.
- **Calibration Subtext:** Whenever calibration differs from default (`1.00×, +0 lx`), small subtext shows `Raw: <value> lux • Cal: <multiplier>× <offset> lx`.

### 1-Second Recording, Clear & Export Menu
1. Tap **Start** to begin 1-second monotonic logging into Room. Each sample captures lux, proximity cover flag, pitch, compass azimuth, motion score, battery temperature, and environment label.
2. Tap **Stop** to pause recording.
3. Tap **Clear** to delete all stored Room readings and reset the polar radar.
4. Tap **Export** to open the compact export menu featuring three choices:
   - **Export CSV Data:** Writes multi-sensor rows chronologically to `cacheDir/exports/light_readings_<tag>_<timestamp>.csv` and opens Android share sheet via `FileProvider`.
   - **Share Visual Summary (PNG):** Generates a crisp, high-contrast visual summary card (`cacheDir/exports/light_summary_<tag>_<timestamp>.png`) containing session name, time range, total samples, active preset, min/max/average in active unit, DLI, dominant environment classification, and rendered sparkline trend.
   - **Share Audit Report (PDF):** Generates a professional audit report PDF (`cacheDir/exports/light_audit_<tag>_<timestamp>.pdf`) using native `PdfDocument` for archiving and formal sharing.
   - Files older than 24 hours in `cacheDir/exports/` are automatically pruned.

### Audio "Geiger / Pitch" Light Finder
1. Toggle **Audio Light Finder** ON in the **Monitor** tab.
2. The app synthesizes a continuous, click-free sine wave (`AudioTrack`, 44.1 kHz) mapped logarithmically from **220 Hz** (darkness) to **1,760 Hz** (30,000+ lux).
3. Sweep the phone behind furniture, inside enclosures, or across plant shelves to locate brightness peaks by ear without looking at the screen.
4. The live frequency pill displays the current tone (e.g., `~755 Hz`).
5. **Auto-Mute:** Audio automatically stops cleanly when toggled OFF or whenever the app moves to the background (`ON_STOP`).

### Use-Case Preset Profiles
Swipe or tap a chip in the horizontal **Use-Case Preset Profiles** row. The app evaluates live combined sensor data and shows an animated **PASS / ADJUST / WARNING** banner with actionable tips:

| Preset | Evaluation Rules |
|---|---|
| **Workspace** | Ideal desk range **300–500 lux**, warns on screen glare tilt (`20°–65°`), and alerts on stationary eye-strain flicker (`≥ 30/100`). Includes a **1-Hour Rolling Ergonomics Coach** displaying actionable coaching insights and an opt-in alert toggle (60m cooldown). |
| **Plant Light** | Classifies light intensity zones, live & peak compass facing, and proximity obstruction. Includes interactive **Plant Target Tiers** (`Low-Light Foliage` 4h @ ≥500 lx, `Tropical / Indoor` 6h @ ≥1,000 lx, `Succulents / Seedlings` 8h @ ≥3,000 lx), a live Canvas **Circular Progress Ring** tracking daily photoperiod hours completed today, and a daily goal notification toggle. |
| **Photo / Video** | Estimates `EV100 = log2(lux / 2.5)` at ISO 100, shows light direction & tilt, and warns when flicker (`≥ 25/100`) or motion could trigger auto-exposure hunting. |
| **Outdoor Heat** | Monitors direct sunlight (`> 10,000 lux`) combined with battery temperature (`> 38.0°C`) and recommends shade or brightness throttling. |
| **Circadian & Sleep** | Computes live **Equivalent Melanopic Lux (EML)** (with daytime ~1.10x and evening ~0.85x spectrum weighting) and a daily **Circadian Health Score (0–100%)**. Evaluates biological timing against Morning alert windows (`≥ 1,000 EML`), Daytime light (`≥ 250 EML`), and Evening wind-down risk (`> 50 EML` near bedtime with Night-Comfort Auto-Theme suggestions). |

The selected preset persists across app restarts.

### Sensor Fusion Insights
- **Stability & Flicker Index (0–100):** Correlates rolling lux fluctuations with linear acceleration to distinguish:
  - **Steady Light:** Consistent ambient brightness.
  - **Ambient Flicker:** Phone is stationary while lux fluctuates (likely LED/fluorescent flicker or passing shadows).
  - **Motion-Induced:** Phone is moving while lux shifts (walking/rotating).
- **Orientation & Heading:** Displays device posture (`Flat Face-Up`, `Flat Face-Down`, `Upright`, `Tilted`), tilt pitch (`°`), compass heading (`N`, `NE`, `E`, ... with degrees), and the **Peak** brightest recorded direction from Room.
- **Missing Sensor Notice:** Lists any unavailable optional hardware sensors cleanly when fallback mode is active.

### Session Statistics & Time-Window Selector
1. Choose a time window chip: **30s**, **1m**, **5m**, or **All**.
2. Relative windows anchor to the most recent recorded timestamp, so pausing recording preserves your visible chart instead of going blank.
3. Four summary cards display **Min**, **Max**, **Average**, and **Samples**. When **Ignore Covered Readings** is enabled, covered samples are automatically excluded from these stats.

### Interactive Dual-Series Sparkline & Touch Inspection
1. **Toggle Overlay:** Select **Lux Only**, **Motion**, **Tilt Angle**, or **Temp °C** to overlay a normalized dashed secondary curve alongside the primary lux line.
2. **Touch Inspection:** Tap any point or drag horizontally across the chart (without blocking vertical scrolling) to display a dashed crosshair, highlighted point markers, and a top pill showing exact timestamp, lux value, environment, motion score, tilt angle, battery temp, and covered status.
3. **Pinch-to-Zoom & Horizontal Pan:** Use two fingers to pinch-to-zoom (1.0x up to 10.0x zoom) and drag horizontally across historical samples when zoomed in. A subtle **Reset Zoom** pill appears in the top-right corner whenever zoomed in (`zoom > 1.05f`).
4. **Tap-to-Bookmark Event Markers:** Double-tap any point on the sparkline (or tap the **Pin** button on the inspection pill) to open a lightweight dialog to label that exact timestamp (e.g., "Opened Curtains", "Desk Lamp On", "Cloud Cover"). Bookmarked readings draw labeled vertical marker pins directly on the Canvas sparkline.
5. When **Lux Threshold Alert** is enabled, a dashed horizontal limit line appears across the chart, and the curve highlights in warning red whenever exceeded.

---

## 3. Tab 2: Spatial & DLI

### 360° Polar Light Compass Radar
1. Open the **Spatial & DLI** tab.
2. The radar divides `360°` into **24 sectors** (15° each) centered on **N / E / S / W**:
   - **Amber filled wedges / outline:** Peak brightness per heading.
   - **Cyan filled inner area / outline:** Average brightness per heading.
   - **Red live needle:** Current compass direction of the device.
3. Slowly rotate the phone around a room, balcony, or garden to map light sources. Live sweep readings update the radar even when recording is paused; recorded non-covered samples are also included.
4. Review **Peak Direction**, **Peak Brightness**, **Sectors Mapped (X / 24)**, and **Radar Samples**.
5. Tap **Reset Radar** to start a fresh directional sweep without deleting your Room history.

### Room & Balcony Sun-Path / Shadow Mapper
1. Open the **Spatial & DLI** tab.
2. Under **Room & Balcony Sun-Path Mapper**, select a quick-select spot chip (e.g., `"Balcony South Corner"`, `"Living Room Bookshelf"`, `"Kitchen Counter"`) or enter a custom spot name.
3. Tap **Log Spot Snapshot (3s Stabilized)**: the app captures a 3-second stabilized average lux reading along with the phone's live compass heading (`azimuthDeg`) and tilt (`pitchDeg`), storing it in the Room database (`spot_readings` table).
4. Review the **Comparative Spatial & Sun-Path Breakdown**: compares each tagged spot's average and peak light levels, compass orientation, and automatic placement recommendations (e.g., *"Best for High-Light Plants / Direct Sun"*, *"Bright Indirect Light"*, *"Deep Shade Zone"*).
5. Tap **Clear All** to reset spot-map entries.

### Daily Light Integral (DLI) & 24-Hour Exposure Chart
- Integrates stored non-covered readings from the past 24 hours into:
  - **Total Lux-Hours:** Time-weighted integration (gaps > 10 s are treated as single 1 s samples so pauses do not inflate totals).
  - **Estimated DLI (`mol/m²/day`):** Computed using standard broad-spectrum conversion `1 lux ≈ 0.0185 µmol/m²/s (PPFD)`:
    ```
    DLI = (Total Lux-Hours × 3600 × 0.0185) / 1,000,000
    ```
  - **DLI Zone Badge:** `Low / Indoor` (< 2), `Shade Plants` (2–6), `Partial Sun` (6–12), `High / Flowering` (12–20), `Full Direct Sun` (> 20).
  - **Peak Hour:** Shows the brightest clock hour (`HH:00`) and its average lux.
- Toggle the 24-hour bar chart between **Avg Lux** and **Lux-Hours** to spot peak daylight windows.

### Window & Curtain Transmission (`% VLT`) A/B Tester
1. Open the **Spatial & DLI** tab and scroll to the **Window & Tint % VLT Tester** tool.
2. **Step 1 ("Measure Reference / Outside"):** Tap to capture a 3-second stabilized baseline lux reading (`referenceLux`) in open light.
3. **Step 2 ("Measure Behind Glass / Curtain"):** Tap to capture a 3-second stabilized filtered lux reading (`filteredLux`) behind window glass, tint film, or curtains.
4. The app instantly computes and displays **Visible Light Transmission (`% VLT`)**, **Light Blocked (`%`)**, **Lux Loss**, and a practical rating (*"Clear Glass (~85–95%)"*, *"Light Sheer / Tint (~50–75%)"*, *"Solar / Car Tint (~20–45%)"*, *"Blackout Curtain (<5%)"*), with built-in division-by-zero guards.

---

## 4. Tab 3: Config & Log

### Sensor Calibration Multiplier & Zero Offset
1. Tap the **Calibration** card header to expand it.
2. Adjust **Multiplier** (`0.50×` to `2.00×`, ±0.05× steppers or slider) and **Zero Offset** (`−50` to `+50 lux`, ±1 lux steppers or slider).
3. Formula applied to all live readings, alerts, presets, audio pitch, and newly saved samples:
   ```
   calibratedLux = max(0, (rawLux × multiplier) + offset)
   ```
4. Tap **Reset to Default** to restore `1.00×` and `+0 lux`. Settings persist across restarts.

### Pocket / Covered-Sensor Guard
- When the proximity sensor detects an object closer than `maximumRange`, readings are flagged as **Sensor Covered / Pocketed** in the UI, sparkline, and Room database (`proximity_covered = 1`).
- Toggle **Ignore Covered Readings** ON (default) to exclude covered samples from session averages/min/max, peak direction, radar, DLI, and threshold alerts.

### Auto-Pause & Data Hygiene Filters
- **Auto-Pause Corrupted Readings:** Toggle **Auto-Pause Corrupted Readings** ON in the **Config & Log** settings card. Automatically pauses and skips logging into Room whenever the proximity sensor is covered, the phone is placed face-down (`pitch < -70°`), or a sudden impossible stationary spike occurs (`>10x` jump lasting only 1 second).
- **Clean Session Outliers:** Tap the **Clean** button next to **Clear** in the primary session controls to retroactively remove pocketed, face-down, or outlier readings from the active session and automatically recalculate session statistics.

### Background Recording (Foreground Service)
1. Toggle **Record in Background** ON.
2. Tap **Start** (on the **Monitor** tab). A persistent low-priority notification displays live lux and status with a **Stop** action button.
3. All multi-sensor fields continue recording every 1 second when the app is minimized or the screen turns off.
4. Toggling **Record in Background** while actively recording hands off seamlessly between in-process and foreground-service recording without losing continuity.

### Live Lux Threshold Alerts & Advanced Automation Rules
1. Toggle **Lux Threshold Alert** ON.
2. Enter an exact threshold (`1` to `100,000 lux`) and tap **Apply**, or drag the slider.
3. **Quick Threshold Presets:** Tap one-tap preset chips (`Dark Room 10 lx`, `Screen Dim 50 lx`, `Office Desk 400 lx`, `Grow Light 2k lx`, `Direct Sun 10k lx`) to instantly apply common real-world threshold targets.
4. **Advanced Webhook & Broadcast Automation (Up to 5 Custom Rules):**
   - Expand the **Advanced Automation Rules** section in Config & Log to configure up to 5 custom automation rules (persisted as JSON).
   - Each rule configures: **Rule Name**, **Condition** (`Lux > Threshold` or `Lux < Threshold`), **Sustained Duration** (`Instant (0s)`, `1 min`, `5 min`, or `10 min` consecutive match to prevent false triggers from clouds/shadows), **Active Time Window** (`All Day` or custom `Start Hour – End Hour`), and **Action** (local HTTP POST JSON payload including `rule_name`, `lux`, `environment`, `timestamp` and/or Android Broadcast Intent `com.example.lightsensorapp.RULE_TRIGGERED`, with configurable cooldown).
5. When calibrated lux exceeds the limit (and isn't suppressed by Pocket Guard):
   - Top bar, live readout card, sparkline, and matching history rows highlight in warning red.
   - A subtle one-shot vibration fires, and a notification posts (with 8-second cooldown and 95% hysteresis to prevent alert spam).

### Recorded History Log
- Displays the latest 100 stored readings (newest first) with timestamp, covered indicator, environment label, compass direction, tilt angle, battery temperature, and calibrated lux.

### Home Screen Widget
1. Long-press your device home screen, select **Widgets**, and find **Light Sensor Monitor**.
2. Place the widget (`110dp` minimum size, resizable horizontally and vertically).
3. The widget displays the active session name, latest calibrated lux, environment status, and buttons to **Start/Stop** recording and **Refresh** readings.

### Quick Settings Tile
1. Swipe down twice from the top of your screen to open the full Quick Settings panel.
2. Tap the edit pencil icon and drag the **Light Logger** tile into your active tiles.
3. Tap the tile from anywhere on your phone to instantly toggle 1-second background recording on or off. Tile state updates automatically to active (colored) or inactive.

### Ambient-Adaptive Night-Comfort Theme & Automated Scheduled Backups
1. **Night-Comfort Auto-Theme:** Tap the moon/eye/sun icon in the TopAppBar to enable opt-in night-comfort auto-theme mode. When active and calibrated lux drops below 50 lx (with a 5-second hysteresis buffer to prevent flicker from brief shadows), the app smoothly switches to an ultra-low-glare OLED pure-black background (`#000000`) with warm amber/red-shifted text and chart accents (`#FFB347` / `#FF8C42`) to preserve night vision.
2. **Automated Scheduled Backups:** Tap **Export** in the top bar, select **Schedule Auto-Backup**, choose your destination folder via Android's Storage Access Framework (`OpenDocumentTree`), and set a cadence (`Daily` or `Weekly`). WorkManager automatically writes timestamped `.csv` exports and summary report PNGs in the background. Last backup timestamp is displayed in the menu.

---

## 5. CSV Export Schema

Each exported CSV file uses UTF-8 encoding, UTC ISO-8601 timestamps, and `Locale.US` decimal separators (`.`):

| Column | Type / Format | Description |
|---|---|---|
| `timestamp_ms` | Integer | Unix epoch milliseconds |
| `iso_8601` | String | UTC timestamp (e.g., `2026-12-20T06:40:16.123Z`) |
| `lux` | Float (`%.2f`) | Calibrated light level in lux |
| `proximity_covered` | `0` or `1` | `1` if proximity sensor indicated covered/pocketed |
| `pitch_deg` | Float (`%.1f`) or empty | Phone tilt pitch angle in degrees |
| `azimuth_deg` | Float (`%.1f`) or empty | Compass heading in degrees (`0..360`) |
| `motion_score` | Float (`%.1f`) or empty | Normalized linear acceleration score (`0..100`) |
| `battery_temp_c` | Float (`%.1f`) or empty | Device battery temperature in Celsius |
| `environment_label` | String | Classified lighting zone (e.g., `Bright Office`) |
| `bookmark_note` | String or empty | Optional user event bookmark note for the reading timestamp |

---

## 6. Missing Sensors & Graceful Fallbacks

| Hardware Sensor | Fallback Behavior if Missing |
|---|---|
| `TYPE_LIGHT` | Displays unavailable banner; disables recording and Audio Light Finder. |
| `TYPE_PROXIMITY` | Pocket Guard toggle disabled; `proximity_covered` saved as `0`. |
| `TYPE_ROTATION_VECTOR` | Falls back to `TYPE_ACCELEROMETER + TYPE_MAGNETIC_FIELD`, then `TYPE_ACCELEROMETER` (tilt-only, no compass). |
| `TYPE_LINEAR_ACCELERATION` | Falls back to high-pass filtered `TYPE_ACCELEROMETER`; if absent, `motion_score` is saved as empty/null. |
| Battery temperature extra | Displays `--` / omits temperature pill; thermal warnings degrade cleanly to lux-only context. |

---

## 7. Troubleshooting

- **No notifications appear on Android 13+:** Check system app settings and ensure **Notifications** are enabled for *Light Sensor Monitor*.
- **Compass heading feels inaccurate:** Move the phone in a figure-8 motion to recalibrate the magnetometer away from metal objects or magnets.
- **CSV export button disabled:** Record at least one sample first (button enables when total sample count > 0).
- **Audio Light Finder stops unexpectedly:** By design, audio automatically mutes when the app is minimized or the screen turns off. Return to the **Monitor** tab and re-enable it.
- **Readings differ from a reference lux meter:** Use the **Calibration** card in **Config & Log** to match the multiplier and zero offset against your reference meter.


## Spatial & DLI Precision Fine-Tuning
- **Light-Source Spectrum Calibration (DLI):** Inside the **Daily Light & DLI (24h)** card, select your light source (`Sunlight: 0.0185`, `White LED: 0.0145`, `Grow LED: 0.0240`, or `Fluorescent: 0.0135`) to apply the exact spectral `Lux -> PPFD` conversion factor for accurate `mol/m²/day` plant light totals.
- **360° Radar Sweep Coverage & Sensor Plane Tagging:** The **360° Polar Light Compass Radar** now displays live **Sweep Coverage (%)** across all 24 sectors alongside **Sensor Plane** detection (`Horizontal (Desk)` when pitch < 30° vs. `Vertical (Window)` when pitch >= 30°).
