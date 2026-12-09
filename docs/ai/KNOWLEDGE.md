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

