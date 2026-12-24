---
applyTo: '**'
---
# ReelVocab Knowledge Base

## A. Product
- The Cloudflare Worker handles AI definitions and dynamic translations (using Gemini, Groq, OpenRouter, NVIDIA). The app sends { "query": "...", "type": "translate", "targetLang": "..." }.

## B. Player (feature/media)
- `PlayerScreen.kt`: Media3 ExoPlayer inside `PlayerView` (`useController=false`), full screen with a floating top bar and controls. One `pointerInput(awaitEachGesture)` layer classifies tap/double-tap/vertical/horizontal.
- Gestures: single tap toggles controls; double-tap skips by the skip setting (right = forward, left = back); vertical drag on the left changes window brightness (video only), on the right changes `STREAM_MUSIC` volume; a vertical HUD bar shows the level. Horizontal drag: right-to-left = next, left-to-right = previous.
- Skip feedback: repeated taps within 700 ms accumulate (`SkipAccumulator`) and show a ripple "+N s"/"−N s".
- `PlayerPreferences` (SharedPreferences `player_prefs`): `auto_play` (default false) and `skip_seconds` (default 10, options 5/10/15). Auto-play controls whether the next/previous item starts playing.
- Vault: opening an item builds a same-type queue in the current list order so the player Next/Previous buttons work.

## C. Bubble features (implemented)
- B1 settings scaffold: `BubbleSettings` in `core/data` plus Settings > Bubble rows and dialogs (sleep, opacity, watermark, tap, default mode).
- B2 sleeping mode: idle timer fades the bubble to `sleepOpacity`; single tap is ignored, double tap wakes; position persists across restarts.
- B3 long-press to cancel: 500 ms long-press enters cancel mode, shows a bottom-center target, magnetizes, and turns the bubble off when dropped on it.
- B4 Quick Settings tile: `BubbleTileService` toggles the bubble, collapses the panel through `TileGhostActivity`, and refreshes its active state immediately.
- B5 Quick Dictionary: MORE menu item opens `QuickDictionaryActivity` (90% slide-up sheet) with the dictionary screen and no bottom bar.
- B6 recording opacity + custom watermark: recording opacity slider, custom text watermark (up to 100 chars, font size, lines, stacked/linear layout, alignment), and custom image watermark (1 MB limit, size slider).
- B8 grouped menu + default mode: WORDS / RECORD / MORE sections, bronze dot on the default mode, single-tap routing through `resolveTapAction`, one `launchCaptureMode` entry point, and a Settings checklist that curates visible menu items.

## C2. Reminders (Phase 6)
- Scheduling uses WorkManager only; no exact alarms and neither `SCHEDULE_EXACT_ALARM` nor `USE_EXACT_ALARM` is declared.
- Study day starts at 04:00 local time (`DEFAULT_STUDY_DAY_START_HOUR = 4`) via `studyDayOf`; time logic uses injectable `Clock` and `ZoneId`.
- Notifications: daily summary, due-word alert and empty-deck suggestion; one id per type per study day; due alerts are capped (default 2/day, 3h apart) and arrival batches within 30 min are grouped into one "N words due" notification.
- Reminder taps open the launcher Activity directly through PendingIntent (no service/receiver trampoline); due alerts update or cancel on early review.
- Full-screen reminder: on unlocked phone with "Display over other apps" permission the reminder overlay card shows with Snooze 10 min / Review now / Dismiss; when locked or permission missing a normal heads-up notification is posted. No lock-screen takeover, no `USE_FULL_SCREEN_INTENT`.
- Synonyms: full definition panels (Dictionary tab, deck/review/today detail sheets, Smart definition panel) show all word-level synonyms and antonyms with a small "vulgar" mark for blocklisted terms (`OffensiveTerms`); compact surfaces (reminder overlay card, reminder notifications, Home WOTD card, deck card rows) show "Same as" only for single-sense words and omit blocklisted terms (`DictionaryEntry.displayThesaurus()`).

## D. Bubble rules
- The bubble's Quick Settings tile toggle must use `Intent.FLAG_ACTIVITY_NO_USER_ACTION` and `FLAG_ACTIVITY_NO_ANIMATION` (through the `CaptureLaunch` helper) — otherwise the tile triggers Picture-in-Picture in video apps.
- The bubble idle timer must be paused when `isActiveUse` is true (word capture, video, audio) — the timer must not sleep the bubble during active use.

