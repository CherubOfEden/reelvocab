# Bubble Upgrade — Final Test Card (B1–B6, B8, B9)

Phone test checklist. Tick each box only when it passes on the real device.

## B1 — Settings scaffold
- [ ] Settings → Bubble shows all groups: Sleep mode, Auto-sleep, Recording opacity, Watermark, Bubble tap, Default mode
- [ ] Every value saves and persists across app restart

## B2 — Sleeping mode
- [ ] Tap bubble → Sleep → bubble fades to the configured opacity (default 8%)
- [ ] Single tap while sleeping does nothing
- [ ] Double tap while sleeping wakes to 100% and restarts the idle timer
- [ ] Dragging is disabled while sleeping
- [ ] Position is remembered after turning the bubble off and on

## B3 — Long-press to cancel
- [ ] Long-press (500ms) shows a haptic tick and a target view at the bottom center
- [ ] Dragging near the target magnetizes the bubble
- [ ] Releasing over the target turns the bubble off cleanly with a Toast
- [ ] Releasing elsewhere keeps the bubble and hides the target
- [ ] Target colors match the Quiet Luxury theme (charcoal + bronze)

## B4 — Quick Settings tile
- [ ] Tile appears in the notification shade ("ReelVocab bubble")
- [ ] Tapping the tile toggles the bubble on/off and collapses the panel
- [ ] Tile color updates immediately (Active / Inactive)
- [ ] Settings → Bubble shows an "Add Quick Settings Tile" button (API 33+)
- [ ] CRITICAL: Open YouTube, play a video, tap the tile. YouTube must NOT enter PiP.

## B5 — Quick Dictionary
- [ ] Bubble menu shows "Dictionary" in the MORE group
- [ ] Tapping it opens a 90% slide-up sheet without the bottom navigation bar
- [ ] Typing a word works, definitions load
- [ ] X or drag-down dismisses the sheet, the bubble reappears
- [ ] CRITICAL: YouTube must NOT enter PiP during this flow

## B6 — Recording opacity + custom watermark
- [ ] Recording opacity slider (0–100%) changes the faint bubble during recording
- [ ] At 0%, the bubble is invisible during recording but double-tap still pauses
- [ ] Watermark = Custom text shows the entered text (up to 100 chars) in place of the bubble icon
- [ ] Text is readable (warm ivory, soft shadow) at faint opacity
- [ ] Double-tap still pauses the recording
- [ ] Watermark does NOT show outside recording

## B8 — Capture modes menu + default mode
- [ ] Bubble menu shows groups: WORDS / RECORD / MORE
- [ ] A small bronze dot marks the current Default mode
- [ ] Changing Default mode moves the dot
- [ ] Bubble tap = "Open menu" → tap opens the full grouped menu
- [ ] Bubble tap = "Start default mode" → tap launches the default mode directly
- [ ] Switching back to "Open menu" works without restarting the app
- [ ] Settings → Bubble → Bubble menu items hides unchecked items and keeps the default mode checked
- [ ] CRITICAL: YouTube must NOT enter PiP in either mode

## Protected-features regression (must still work after all of B1–B9)
- [ ] Smart Copy captures and defines a word with no extra permission dialog
- [ ] Smart OK multi-select and drag-handles still work
- [ ] Guided Lines and Quick Words still work
- [ ] Video recording: start, pause, resume, stop, saved to Library
- [ ] Audio recording: same as video
- [ ] Word captures do NOT trigger PiP in YouTube or Netflix (the fix from earlier)
- [ ] Crop overlay in Guided Lines / Quick Words still opens and produces the correct crop
- [ ] Library viewer still plays images, audio and video
- [ ] The bubble does not crash the app on double-tap wake (the B2 looper fix)
