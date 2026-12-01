# Phase 1 Implementation Summary

**Completed:** December 2024
**Goal:** Custom home screen launcher on head unit with language support

---

## Files Created

1. **`app/src/main/kotlin/dev/caraalink/video/CarHomePresentation.kt`** (new)
   - Full-screen home launcher Presentation shown on car display
   - 2 tiles: Android Auto, Radio Indonesia
   - Settings button in header
   - Time-based greeting (morning/afternoon/evening/night)
   - Touch-enabled tiles via `setOnClickListener()`
   - Mirrors `Dash` color palette from phone UI

2. **`app/src/main/kotlin/dev/caraalink/settings/LocaleHelper.kt`** (new)
   - Applies `AppSettings.appLanguage` to Application and Activity context
   - Wraps `Context` with chosen locale's `Configuration`
   - Used in `attachBaseContext()` of both `CarAALinkApplication` and `MainActivity`

3. **`app/src/main/res/values-in/strings.xml`** (new)
   - Complete Indonesian translation (100+ strings)
   - Covers all UI-visible strings from base `values/strings.xml`
   - Excludes `translatable="false"` strings (Arabic support copy, menu items)

---

## Files Modified

### Core display layer

1. **`app/src/main/kotlin/dev/caraalink/video/CarDisplay.kt`**
   - Added `Mode.HOME` to `Mode` enum (was `STATUS`, `AA`; now 3 modes)
   - Added `onOpenRadio` and `onOpenCarSettings` callbacks to constructor
   - Added `showHome()` method (posts to main thread → `mode = Mode.HOME` → `showCurrent()`)
   - Updated `showCurrent()` to handle `Mode.HOME` → instantiates `CarHomePresentation`

2. **`app/src/main/kotlin/dev/caraalink/link/CarSession.kt`**
   - Constructor: passed `onOpenRadio` and `onOpenCarSettings` to `CarDisplay`
   - `closeAa()`: changed from `showStatus(CLOSED)` to `showHome()`
   - `onCaptureConfig()`: first-time flow now shows home screen instead of `openAndroidAuto()` directly
   - Added `goHome()` public method (stops AA, shows home)
   - Added `openRadio()` stub (logs placeholder, shows home for now — Phase 2)
   - Added `openCarSettings()` stub (logs placeholder, shows home for now — Phase 3)
   - AA watchdog: when probe ends naturally, returns to home instead of `CLOSED`
   - `mayAutoOpenAa()`: doc updated to clarify HOME mode allows AA to open

---

### Language support

3. **`app/src/main/kotlin/dev/caraalink/settings/AppSettings.kt`**
   - Added `AppLanguage` enum: `SYSTEM`, `ENGLISH`, `INDONESIAN`
   - Added `appLanguage(context): AppLanguage` — reads `"app_language"` pref (default `"system"`)
   - Added `setAppLanguage(context, AppLanguage)` — writes `"en"` / `"id"` / `"system"`
   - Added `appLanguageTag(context): String?` — returns `"en"` / `"in"` or null for SYSTEM
     - Note: Android uses `"in"` for Indonesian locale (BCP-47 is `"id"`)

4. **`app/src/main/kotlin/dev/caraalink/CarAALinkApplication.kt`**
   - Added `import android.content.Context` and `import LocaleHelper`
   - Added `override fun attachBaseContext(base: Context) { super.attachBaseContext(LocaleHelper.wrap(base)) }`

5. **`app/src/main/kotlin/dev/caraalink/MainActivity.kt`**
   - Added `import android.content.Context` and `import LocaleHelper`
   - Added `override fun attachBaseContext(base: Context) { super.attachBaseContext(LocaleHelper.wrap(base)) }`

---

### String resources

6. **`app/src/main/res/values/strings.xml`**
   - Added 13 new strings for home screen:
     - `home_car_android_auto`, `home_car_radio`, `home_car_settings` (tile titles)
     - `home_car_greeting_morning/afternoon/evening/night` (time-based greetings)
     - `home_car_tap_to_start` (hint text)
     - `home_car_radio_subtitle`, `home_car_aa_subtitle`, `home_car_settings_subtitle`
     - `pref_language_title`, `pref_language_en`, `pref_language_id`

7. **`app/src/main/res/values-ar/strings.xml`**
   - Added same 13 new strings, translated to Arabic
   - Maintains full parity with English strings

---

## Technical Decisions Made

### 1. Home screen is a Presentation, not a Composable

**Why:** Compose cannot directly render into a `Surface` (the encoder input). The existing pattern uses `Presentation` (Android's `Dialog`-like API for virtual displays) with classic View hierarchy. Consistency with `CarStatusPresentation` and `AaCarPresentation` was prioritized.

**Alternative considered:** Jetpack Compose for TV with `ComposeView` → rejected because it adds complexity (mixing Compose into View tree) for no functional gain. Classic Views are simpler here.

### 2. Language applied at `attachBaseContext()`, not dynamically

**Why:** Android's `Resources` reads from the `Context`'s `Configuration.locale`. Wrapping at `attachBaseContext()` ensures every string lookup throughout the app sees the right locale. Dynamic in-session switching (via `Locale.setDefault()` alone) doesn't update `Resources` without an Activity restart, so this is the standard pattern.

**User experience:** Changing language requires app restart (via system settings or a restart prompt). This is acceptable for a language setting, which is set-once-and-forget.

### 3. Touch events use `setOnClickListener()`, not Compose gestures

**Why:** `CarHomePresentation` is a `Presentation` with a View tree. Touch arrives from `CarDisplay.touch()` → `presentation.window.decorView.dispatchTouchEvent()` — the standard Android View touch path. `setOnClickListener()` just works. No Compose interop needed.

### 4. Radio and Settings are stubs, not unimplemented crashes

**Why:** Phase 1 delivers a *working* home screen. Clicking "Radio" or "Settings" logs a placeholder message and returns to home. This lets the full flow (home → AA, home → radio-stub) be tested on real hardware in Phase 1, without waiting for Radio/Settings implementation (Phase 2/3).

### 5. HOME mode is neutral, not an error state

**Why:** The original code treated anything-other-than-AA as an error or waiting state (`CLOSED`, `WAITING`, `NOT_RESPONDING`). HOME is now the *starting point*. The user picks AA from there. When AA exits naturally, the session returns to HOME, not CLOSED — the car is still connected, just not running AA right now.

---

## Testing Checklist (Before Phase 2)

- [ ] Touch on "Android Auto" tile opens AA successfully
- [ ] Touch on "Radio" tile shows placeholder log, returns to home
- [ ] Touch on Settings button shows placeholder log, returns to home
- [ ] HOME/BACK key from head unit while on home screen does nothing (or logs, depending on `onKey()` routing)
- [ ] AA exits cleanly → returns to home screen
- [ ] Home screen greeting updates based on time of day
- [ ] Indonesian language displays correctly on both phone and head unit
- [ ] Language setting persists across app restart
- [ ] USB detach → reattach → home screen appears without AA auto-launching
- [ ] Monthly support page (if due) still appears before home screen

---

## Known Limitations / Not Implemented Yet

1. **Radio screen** — Phase 2
2. **Car settings screen** — Phase 3 (language picker, display settings)
3. **Idle encoder strategy** — when home screen is static (no animation), encoder keeps encoding at full rate; could add `KEY_REPEAT_PREVIOUS_FRAME_AFTER` or a manual frame throttle
4. **Localized clock** — greeting is time-based but no actual clock shown in header (design choice; can be added)
5. **Touch coordinate verification** — no real XL7 test yet; coordinate mapping assumed correct from existing AA touch code

---

## Next Steps (Phase 2)

1. Add `RadioPresentation.kt`
2. Integrate ExoPlayer/Media3
3. Hardcode Indonesian radio station list
4. Implement `openRadio()` → `display.showRadio()`
5. Test audio routing (Bluetooth A2DP to head unit)

---

*This document is a snapshot of Phase 1 completion. Update Phase 2 and Phase 3 docs separately as those are implemented.*
