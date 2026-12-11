# ReelVocab Live Status
- Open PRs: 12, 14

## Capture status (PR #12)
- S1: completed
- S1b: completed
- W1b: implemented (needs phone test)
- W2: implemented, needs phone test
- W4: implemented, needs phone test - PR #12, headSha=7d8a49a
- W5: implemented, needs phone test
- F1: implemented, needs phone test - PR #12, headSha=8aac9c9
- F2: implemented, needs phone test - PR #12, headSha=2275dfa (plus 59b5585, d4a3516)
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
Plan: docs/work/next-features-plan.md
Protocol: one slice per message; the owner types next
Order: N1, N2, N3, then P4, P5.

Feature P — Library player gestures:
- [x] P0
- [x] P1
- [x] P2
- [x] P3
- [x] P4
- [x] P5

Feature N — Player navigation & indicators:
- [x] N1 vertical indicators
- [x] N2 vault next/prev queue
- [x] N3 swipe navigation + auto-play

Feature E — Media editor:
- [x] E0
- [ ] E1
- [ ] E2
- [ ] E3
- [ ] E4
- [ ] E5
- [ ] E6
- [ ] E7
- [ ] E8
- [ ] E9

Feature T — Offline translation:
- [ ] T0
- [ ] T1
- [ ] T2
- [ ] T3
- [ ] T4
- [ ] T5
- [ ] T6

Feature B — Rest of Phase 5:
- [ ] B0
- [ ] B1
- [ ] B2
- [ ] B3
- [ ] B4
- [ ] B5
- [ ] B6
- [ ] B7
- [ ] B8
- [ ] B9

## Feature E trace (E0)
- Layout: MediaEditorScreen.kt:110-115 outer Column fillMaxSize; :168-174 content Column fillMaxSize + verticalScroll; :175-184 EditorPreview has no height/weight.
- VideoPreview MediaEditorScreen.kt:349-353 Column fillMaxSize + Box fillMaxSize + weight(1f); inside verticalScroll the scroll gives unbounded height so fillMaxSize/weight collapse to 0 -> preview has zero height. H1 TRUE.
- Player is composed: MediaEditorScreen.kt:357-368 AndroidView(PlayerView). H2 FALSE. Controls are separate scroll children, not full-screen: H3 FALSE. H4 FALSE.
- Trim: MediaEditorScreen.kt:187-191 TrimControls; startMs/endMs in MediaEditorViewModel.kt.
- Export: MediaEditorViewModel.kt:167 export; :177 startTransformer uses Transformer/Composition/EditedMediaItem + ClippingConfiguration (media3 1.5.0).
- media3 1.5.0 (libs.versions.toml:15); coil-compose + VideoFrameDecoder available in feature/media.
- feature/media cannot import feature/capture; E6 will copy the crop composables into core:designsystem.
