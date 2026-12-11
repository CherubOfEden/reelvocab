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
- [x] E1
- [x] E2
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
