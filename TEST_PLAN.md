# Light Sensor Monitor — QA Test Plan & Verification Matrix

**Target App:** `com.example.lightsensorapp` (v1.0, `minSdk 26`, `targetSdk 34`)  
**APK Artifact:** `app/build/outputs/apk/debug/app-debug.apk`  
**Database Version:** Room Schema `v2` (`MIGRATION_1_2`)

---

## 1. Test Environment Matrix

| Env ID | Device Profile | Android Version | Sensor Configuration |
|---|---|---|---|
| `ENV-A` | Flagship / Mid-range Phone | Android 13–14 (API 33–34) | Full suite: Light, Proximity, Rotation Vector, Linear Accel, Battery Temp |
| `ENV-B` | Budget Phone / Older Device | Android 8.0–12 (API 26–31) | Light + Accelerometer only (no Rotation Vector / Linear Accel / Magnetometer) |
| `ENV-C` | Android Emulator (No Light) | Android 14 (API 34) | Light sensor disabled or absent (fallback verification) |
| `ENV-D` | Upgrade Device (v1 DB) | Android 12–14 | Pre-seeded v1 `light_database` containing ≥ 20 legacy rows |

---

## 2. Functional Test Cases

| ID | Feature Area | Preconditions | Test Steps | Expected Result | Status |
|---|---|---|---|---|---|
| `F-01` | Live Light Readout | `ENV-A`, uncovered sensor | Launch app; shine flashlight near top bezel, then dim room | Live lux updates smoothly and Environment pill switches between `Dim Indoor`, `Indoor / Soft`, `Bright Office`, `Overcast Outdoor`, `Direct Sunlight`. | `[ ]` |
| `F-02` | 1-Second Logging & History | `ENV-A`, empty DB | Tap **Start**, wait 10s, tap **Stop** | ~10 rows recorded in Room (`Config & Log` history), spaced ~1,000 ms apart; live status dot turns green while recording. | `[ ]` |
| `F-03` | Clear Readings | ≥ 5 stored rows | Tap **Clear** | Room count drops to `0`, sparkline clears, polar radar resets, and **Export** button disables. | `[ ]` |
| `F-04` | Window Selector & Stats | ≥ 65 rows recorded | Switch chips: `30s`, `1m`, `5m`, `All`; then pause recording for 2 minutes | Min/Max/Avg/Samples update per window; relative windows remain populated after pausing (anchored to latest timestamp). | `[ ]` |
| `F-05` | Sparkline Touch Inspection | ≥ 10 rows on chart | Tap a point; drag horizontally across chart; tap **×**; scroll screen vertically | Crosshair + highlighted halo track finger smoothly; pill displays exact timestamp, lux, environment, and secondary metrics; vertical scrolling is not hijacked. | `[ ]` |
| `F-06` | Dual-Series Overlay | Recorded rows with motion/tilt/temp | Toggle `Lux Only`, `Motion`, `Tilt Angle`, `Temp °C` | Dashed secondary curve draws with independent normalization and legend updates; selected point dot highlights on both series. | `[ ]` |
| `F-07` | Threshold Alert (Visual/Haptic/Notif) | `POST_NOTIFICATIONS` granted | Enable **Lux Threshold Alert**, set limit `200 lx`, shine bright light > 250 lx, then drop below 180 lx | UI top bar/card/sparkline turn warning red; subtle vibration + single notification fire (8s cooldown); clears/resets below 95% hysteresis (`190 lx`). | `[ ]` |
| `F-08` | CSV Export & Share | ≥ 10 multi-sensor rows | Tap **Export**, share CSV to Files/viewer | Android share sheet opens via `FileProvider` with valid `text/csv` URI; header equals `timestamp_ms,iso_8601,lux,proximity_covered,pitch_deg,azimuth_deg,motion_score,battery_temp_c,environment_label`; UTC ISO-8601 & `.` decimal format verified. | `[ ]` |
| `F-09` | Preset Profiles Selector | `ENV-A` | Tap each chip: `Workspace`, `Plant Light`, `Photo / Video`, `Outdoor Heat` | Banner displays accurate `PASS` / `ADJUST` / `WARNING` status, key metric (`EV100`, lux zone, target range, temp), and actionable tips; selection persists after app restart. | `[ ]` |
| `F-10` | Calibration Multiplier & Offset | `ENV-A`, raw ~100 lx | Expand **Calibration**, set `1.50×` and `+20 lx`, record 3 samples, reset | Live readout updates to `170.0 lux`; subtext shows `Raw: 100.0 lux • Cal: 1.50× +20 lx`; recorded DB rows store calibrated values; persists across restart; negative raw+offset clamps cleanly to `0.0 lux`. | `[ ]` |
| `F-11` | Audio Light Finder | `ENV-A`, media volume up | Toggle **Audio Light Finder** ON; cover sensor then expose to bright light; toggle OFF | Smooth continuous pitch sweep (`220 Hz` dark → `1,760 Hz` bright) without clicks/pops; live `Hz` pill updates; clean fade-out on stop. | `[ ]` |
| `F-12` | Polar Light Compass Radar | `ENV-A`, **Spatial & DLI** tab | Slowly rotate phone 360° near a window; tap **Reset Radar** | Red needle follows live heading; Amber (peak) & Cyan (avg) wedges populate sectors; peak direction & coverage update; **Reset Radar** clears radar without deleting Room DB rows. | `[ ]` |
| `F-13` | DLI & 24h Exposure Chart | Recorded samples spanning ≥ 2 hours | Open **Spatial & DLI** tab; toggle `Avg Lux` vs `Lux-Hours` | Bar chart renders 24 rolling hourly buckets with peak hour highlighted; `Total Lux-Hours` and `DLI` match formula check (`10,000 lx × 1h ≈ 0.666 mol/m²/d`). | `[ ]` |
| `F-14` | Home Screen Widget | `ENV-A`, home screen | Place Light Sensor Monitor widget; tap **Start/Stop** and **Refresh** | Widget displays active session name, live lux, and environment state; Start/Stop button successfully toggles background recording service and updates button state. | `[ ]` |
| `F-15` | Quick Settings Tile | `ENV-A`, Android notification shade | Add **Light Logger** tile to Quick Settings; tap tile | Tile toggles state between active (colored) and inactive (gray), starting or stopping 1-second background recording from anywhere on device. | `[ ]` |
| `F-16` | Quick Threshold Presets | `ENV-A`, Config & Log tab | Tap each preset chip (`Dark Room 10 lx`, `Screen Dim 50 lx`, `Office Desk 400 lx`, `Grow Light 2k lx`, `Direct Sun 10k lx`) | Threshold input text field and slider instantly update to the selected preset value (`10`, `50`, `400`, `2000`, `10000`). | `[ ]` |
| `F-17` | Webhook & Broadcast Automation | `ENV-A`, Config & Log tab | Enter webhook URL, enable broadcast intent, trigger threshold crossing | When threshold is exceeded or cleared, Android Broadcast `com.example.lightsensorapp.LUX_THRESHOLD_EVENT` fires with extras and background HTTP POST fires to webhook URL with JSON payload. | `[ ]` |
| `F-18` | Visual Summary PNG Export | ≥ 10 recorded rows, active session | Tap **Export** button, select **Share Visual Summary (PNG)** from dropdown menu | Android share sheet opens via `FileProvider` with valid `image/png` URI; generated bitmap renders crisp session summary card containing session name, time range, total samples, active preset, min/max/average in active unit, DLI, dominant environment, and rendered sparkline trend. | `[ ]` |
| `F-19` | Audit Report PDF Export | ≥ 10 recorded rows, active session | Tap **Export** button, select **Share Audit Report (PDF)** from dropdown menu | Android share sheet opens via `FileProvider` with valid `application/pdf` URI; generated `PdfDocument` produces professional A4 audit report layout containing complete session statistics and vector-drawn sparkline curve. | `[ ]` |
| `F-20` | Sparkline Pinch-to-Zoom & Horizontal Pan | ≥ 20 recorded rows on sparkline | Pinch two fingers on sparkline (scale up to 10x), drag horizontally across samples, and tap **Reset Zoom** pill | Smooth pinch zoom and horizontal pan track gestures; subtle `Reset Zoom` pill appears when zoomed in (`> 1.05f`) and instantly restores default view when tapped. | `[ ]` |
| `F-21` | Tap-to-Bookmark Event Markers & Pins | Recorded chart readings | Double-tap a sparkline point (or tap **Pin** on inspection pill), enter note or use quick preset ("Opened Curtains"), and export CSV | Bookmark dialog opens; saving displays confirmation; labeled vertical marker pin renders directly on Canvas sparkline; exported CSV includes `bookmark_note` column. | `[ ]` |
| `F-22` | Night-Comfort Auto-Theme (<50 lx Hysteresis) | Enable night comfort via TopAppBar icon; drop room light below 50 lx for ≥ 5s, then raise above 55 lx | App smoothly transitions to ultra-low-glare OLED pure black (`#000000`) and warm amber text (`#FFB347`); brief shadows under 50 lx lasting <5s do not trigger theme switch due to 5s hysteresis buffer. | `[ ]` |
| `F-23` | Automated Scheduled SAF Backups | Tap **Export**, select **Schedule Auto-Backup**, pick folder via SAF and choose Daily cadence | WorkManager queues `LightBackupWorker`; background worker successfully writes timestamped CSV and summary PNG into chosen SAF folder and updates last backup timestamp. | `[ ]` |
| `F-24` | Smart Photoperiod & Plant Schedule Tracker | Select **Plant Light** preset, switch plant tiers (`Low-Light`, `Tropical`, `Succulents`), expose sensor ≥ minLux | Circular Progress Ring dynamically renders completed hours today (`X.X / Y.Y hrs`); daily goal notification triggers once per day upon reaching 100%. | `[ ]` |
| `F-25` | Workspace Ergonomics & Eye-Fatigue Coach | Select **Workspace** preset with recorded Room readings over last 60m | Preset banner displays concise rolling ergonomics insight (average lux & flicker status); optional gentle coaching alerts respect 60-minute cooldown. | `[ ]` |
| `F-26` | Room & Balcony Sun-Path Mapper | Open **Spatial & DLI** tab, select/type spot label, tap **Log Spot Snapshot (3s Stabilized)** | App captures 3s stabilized average lux, azimuth, pitch, and hour; groups snapshots in comparative breakdown with automatic placement recommendations and clear action. | `[ ]` |
| `F-27` | Auto-Pause Data Hygiene & Clean Session Outliers | Enable auto-pause in settings; cover proximity, face-down phone (`pitch < -70°`), or inject 10x stationary spike; tap **Clean** | Corrupted readings are automatically skipped and not saved to Room; **Clean** button retroactively scrubs outlier/pocket/face-down readings from active session. | `[ ]` |
| `F-28` | Circadian Health & Melanopic Lux (EML) Preset | Select **Circadian & Sleep** preset chip | Computes live EML (with daytime ~1.10x and evening ~0.85x weighting), Circadian Health Score (0–100%), and biological timing warnings for morning brightness and evening wind-down melatonin risks. | `[ ]` |

---

## 3. Physical Sensor-Fusion Test Cases

| ID | Test Scenario | Physical Action | Expected Result | Status |
|---|---|---|---|---|
| `SF-01` | Pocket / Covered-Sensor Guard | With **Ignore Covered Readings** ON, cover top bezel/proximity sensor under bright light (or inside pocket) | Status switches to **Sensor Covered / Pocketed**; DB records `proximity_covered = 1`; threshold alerts suppressed; excluded from Min/Max/Avg/Peak/Radar/DLI. | `[ ]` |
| `SF-02` | Covered Readings Included | Toggle **Ignore Covered Readings** OFF, cover sensor and record | Samples still flagged `Covered` in history/CSV, and included in session stats & chart. | `[ ]` |
| `SF-03` | Directional Light Mapping | Hold phone Upright facing North lamp, then East dark wall, then Tilted 35° | Posture updates (`Flat Face-Up`, `Flat Face-Down`, `Upright`, `Tilted`); azimuth & cardinal direction match physical compass; Peak Direction records brightest heading. | `[ ]` |
| `SF-04` | Ambient Flicker vs Motion | (a) Place phone stationary under dimming/flickering lamp. (b) Wave/walk with phone in steady light. | (a) Badge shows **Ambient Flicker** (high index, low motion). (b) Badge shows **Motion-Induced** (discounted flicker, elevated motion score). | `[ ]` |
| `SF-05` | Workspace Glare Detection | Select **Workspace** preset at 400 lx; tilt phone to ~35° | Banner switches from `PASS` to `ADJUST` with glare angle recommendation. | `[ ]` |
| `SF-06` | Direct Sun Thermal Risk | Expose sensor > 10,000 lx for ≥ 10s while battery temp > 38°C (or test threshold logic) | `Outdoor Heat` preset & readout banner show **High Thermal Risk** warning and thermal notification fires once (60s cooldown). | `[ ]` |
| `SF-07` | Photo EV100 Accuracy | Read steady 250 lx source under **Photo / Video** preset | `EV100` displays `log2(250 / 2.5) = 6.6` (`EV 6.6 @ ISO 100`). | `[ ]` |

---

## 4. Edge Cases, Resilience & Migration Tests

| ID | Category | Test Steps | Expected Result | Status |
|---|---|---|---|---|
| `EC-01` | Missing Light Sensor | Run on `ENV-C` (no `TYPE_LIGHT`) | Error banner displayed; **Start**, **Audio Light Finder**, and recording disabled without crash. | `[ ]` |
| `EC-02` | Missing Secondary Sensors | Run on `ENV-B` (no Rotation Vector / Linear Accel / Proximity) | App uses fallbacks (Accel tilt-only / high-pass motion); missing-sensor note shown in Insights card; Pocket Guard switch disabled; zero crashes. | `[ ]` |
| `EC-03` | Denied `POST_NOTIFICATIONS` | On Android 13+, deny notification permission when enabling Alert / Background Recording | No crash or blocking dialog; visual alert, vibration, and background logging continue cleanly. | `[ ]` |
| `EC-04` | Background Recording & Screen Off | Enable **Record in Background**, tap **Start**, minimize app and lock screen for 60s; reopen app | Persistent notification updates live lux every 1s; ~60 contiguous rows recorded with all fusion columns; no duplicate rows! | `[ ]` |
| `EC-05` | Live Foreground ↔ Background Handoff | Start recording locally, toggle **Record in Background** ON, wait 10s, toggle OFF | Recording continues smoothly with no crash, no gap > 2s, and no duplicate 1-second samples. | `[ ]` |
| `EC-06` | Notification Stop Action | While background recording, tap **Stop** button on notification | Service stops, wake lock releases, notification disappears, and UI updates to `Idle` immediately. | `[ ]` |
| `EC-07` | Audio Auto-Mute on Background | Enable **Audio Light Finder**, press Home or turn screen off | Audio tone stops/mutes cleanly with no residual playback or clicks; remains OFF upon returning. | `[ ]` |
| `EC-08` | Room v1 → v2 Migration | Install updated APK over `ENV-D` containing v1 rows | App launches with zero crash; all legacy rows preserved with defaults (`proximity_covered=0`, `environment_label='Unknown'`, nullable fusion fields); new rows populate all columns. | `[ ]` |
| `EC-09` | Non-US Locale CSV Export | Switch device locale to German (`de_DE`) or French (`fr_FR`), export CSV | Numbers still use `.` decimal separator (`Locale.US`), never breaking CSV column parsing. | `[ ]` |
| `EC-10` | DLI Gap Protection | Record 60s, pause 4 hours, record 60s | `Total Lux-Hours` integrates only the ~120s recorded (~2 min), NOT the 4-hour pause. | `[ ]` |
| `EC-11` | Room v3 → v4 Migration (`bookmark_note`) | Install updated APK over a v3 database containing recorded rows | App launches without crash; existing rows retain data with `bookmark_note` as null; new bookmarks save and query correctly. | `[ ]` |
| `EC-13` | Room v4 → v5 Migration (`spot_readings`) | Install updated APK over a v4 database containing recorded rows | App launches without crash; `spot_readings` table creates cleanly via `MIGRATION_4_5`; spot snapshots log and query correctly. | `[ ]` |
| `F-29` | Advanced Webhook Rules (Sustained Duration & Time Window) | Create custom rule with 1 min sustained duration and custom time window in Config & Log tab | Brief spikes (< 1 min) or out-of-window readings do not fire; continuous matches inside window successfully fire HTTP POST JSON payload and Android Broadcast `com.example.lightsensorapp.RULE_TRIGGERED`. | `[ ]` |
| `F-30` | Window & Curtain Transmission (`% VLT`) Tester | Execute Step 1 (reference outside) and Step 2 (behind glass/curtain) in Spatial & DLI tab | Accurately computes and displays % VLT, light blocked %, lux loss, and practical rating (*Clear Glass*, *Light Sheer/Tint*, *Solar/Car Tint*, *Blackout Curtain*). | `[ ]` |
| `EC-14` | VLT Division-by-Zero Guard | Trigger VLT calculation when reference lux is `0` or negative | Handled gracefully without NaN/Infinity or crash, displaying 0% VLT. | `[ ]` |

---

## 5. Mathematical Sanity Checks

- **Calibration Formula:** `raw = 80 lx`, `multiplier = 1.25`, `offset = -10` → `80 × 1.25 - 10 = 90.0 lx`. With `raw = 10`, `multiplier = 0.5`, `offset = -20` → clamped to `0.0 lx`.
- **Audio Pitch Mapping:** `0 lx → 220 Hz`, `100 lx → ~533 Hz`, `1,000 lx → ~920 Hz`, `≥ 30,000 lx → 1,760 Hz`.
- **EV100 Formula:** `2.5 lx → EV 0.0`, `250 lx → EV 6.6`, `10,000 lx → EV 12.0`, `100,000 lx → EV 15.3`.
- **DLI Formula:** `10,000 lx` sustained for `10 hours` = `100,000 lux-hours` → `100,000 × 3600 × 0.0185 / 1,000,000 = 6.66 mol/m²/day`.

---

## 6. Release / Exit Criteria

- [ ] `./gradlew assembleDebug` exits with code `0` and zero Kotlin/KSP/Compose errors.
- [ ] All `F-*` functional tests pass on `ENV-A`.
- [ ] All `SF-*` physical sensor-fusion tests pass on `ENV-A`.
- [ ] All `EC-*` edge-case and migration tests pass (no crashes, no ANRs, no duplicate Room samples, clean wake-lock & audio teardown).
- [ ] Exported CSV opens cleanly in Excel / Google Sheets / LibreOffice Calc with aligned columns.


## Spatial & DLI Fine-Tuning Verification
- **DLI Spectrum Factor Scaling:** Switch between `Sunlight`, `White LED`, `Grow LED`, and `Fluorescent` in the DLI card and verify `Est. DLI` and the `DLI Zone` pill scale proportionally without altering `Total Lux-Hours`.
- **Polar Radar Coverage & Plane Detection:** Rotate the phone 360° to verify `Sweep Coverage` reaches `100%`, and tilt the phone flat (`<30°`) vs. upright (`>=30°`) to verify `Sensor Plane` switches between `Horizontal (Desk)` and `Vertical (Window)`.
