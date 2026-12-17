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

## D. Bubble rules
- The bubble's Quick Settings tile toggle must use `Intent.FLAG_ACTIVITY_NO_USER_ACTION` and `FLAG_ACTIVITY_NO_ANIMATION` (through the `CaptureLaunch` helper) — otherwise the tile triggers Picture-in-Picture in video apps.
- The bubble idle timer must be paused when `isActiveUse` is true (word capture, video, audio) — the timer must not sleep the bubble during active use.

