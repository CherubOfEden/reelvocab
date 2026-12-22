# ReelVocab Live Status
- Open PRs: 12, 14

## Bubble Upgrade (PR #26)
- B1: DONE - last verified sha 341b9ff (settings scaffold)
- B2: DONE - last verified sha 7a759a7 (sleeping mode)
- B3: DONE - last verified sha 547b031 (long-press to cancel)
- B4: DONE - last verified sha f26f1b4 (Quick Settings tile + PiP fix)
- B5: DONE - last verified sha a7384f8 (Quick Dictionary)
- B6: DONE - last verified sha 122c367 (recording opacity + custom watermark)
- B7: removed (background playback already exists)
- B8: DONE - last verified sha 7a7ac5e (grouped menu + default mode + menu curation)
- B9: implemented, needs phone test (final checks: docs + test card)

## Capture status (PR #12)
- S1: completed
- S1b: completed
- W1b: implemented (needs phone test)
- W2: implemented, needs phone test
- W4: implemented, needs phone test - PR #12, headSha=7d8a49a
- W5: implemented, needs phone test
- F1: implemented, needs phone test - PR #12, headSha=8aac9c9
- F2: implemented, needs phone test - PR #12, heldSha=2275dfa (plus 59b5585, d4a3516)
- F4: reverted - broke portrait capture
- F5: implemented, needs phone test - PR #12, headSha=
- S2: implemented, needs phone test - config 17, CaptureSessionService now stores the word projection so early detach actually stops it (fixes first-attempt race after word capture for video AND audio); internal/both audio keeps MEDIA_PROJECTION FGS type; consent via same-process holder
- S3: pending
- S4: pending
- S5: pending
- S6: cancelled
- S7: cancelled
- S8: cancelled
- S9: pending
- S10: not feasible as single seamless file (see docs/work/orientation-following-plan.md); keep upright letterbox; full-screen-per-orientation needs native stitch (separate slice)

## Queue
Plan: docs/work/editor-v2-plan.md
Protocol: one slice per message; the owner types next
Order: N0, N1, N2, then P4, P5.

Feature Editor v2:
- [x] N0 recon and api probe
- [x] N1 pure model and tests
- [x] N2 skeleton
- [x] N3 player in the box
- [x] N4 ruler and frame timeline
- [x] N5 split, delete, undo
- [x] N6 text
- [x] N7 canvas with drag handles
- [x] N8 canvas with swipe
- [ ] N9 save
- [ ] N10 polish
- [ ] N11 make it default

Redesign (Home quality + app shell):
Plan: docs/work/redesign-plan.md
- [x] R0.0 trace
- [x] R0.1 seen memory
- [x] R0.2 word of the day quality
- [x] R0.3 one save pipeline
- [x] R0.4 [APK] home UI bugs
- [ ] R1.0 trace
- [x] R1.1 pure logic and tests — f4a6ef9
- [x] R1.2 [APK] fixed header — 0b254c5
- [ ] R1.3 [APK] menu drawer and info pages
  - Owner review: Overview, Privacy and Capture methods info texts (info_overview_*, info_privacy_*, info_capture_* in app/src/main/res/values/strings.xml)
  - Info page texts are first drafts; a content pass is planned once Transcription, Smart Listener and Movies exist.
- [ ] R1.4 [APK] notification center
- [ ] R1.5 [APK] spotlight guide
- [ ] R1.6 docs

Phase 6 reminders:
Plan: docs/work/phase6-plan.md
- [x] Rem0 trace
- [x] Rem1 pure logic and tests
- [ ] Rem2 scheduling
- [ ] Rem3 notifications
- [ ] Rem4 [APK] settings UI
- [ ] Rem5 [APK] tracking and diagnostics
- [ ] Rem6 [APK] checks
- [ ] Rem7 docs and logs

## Parked
- Media Editor (parked after M0)
- ClipCards (Phase 11 — for a separate app)
- Full Page Capture (Phase 12 — needs Accessibility Service, policy risk)
- TTS pronunciation fix (branch fix/pronunciation, unproven)
- Remaining roadmap phases: 5 (rest), 6, 7, 8, 9
