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
- [ ] N7 canvas with drag handles
- [ ] N8 canvas with swipe
- [ ] N9 save
- [ ] N10 polish
- [ ] N11 make it default
