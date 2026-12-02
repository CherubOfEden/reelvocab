# Smart Capture Phase 5 Tasks Checklist (Round 3)

STEP 1: ONE COORDINATE SPACE [IN PROGRESS]
- [x] Consolidate Image + Selection Canvas into single Box(Modifier.fillMaxSize())
- [ ] Use `onSizeChanged` to track `viewSize` and derive screen boxes for selection
- [ ] Remove `SmartCaptureActivity`'s redundant `Image` drawing

STEP 2: DEBUG OVERLAY [PENDING]
- [ ] Draw red word boundaries (implemented, needs phone test)
- [ ] Draw green touch points (implemented, needs phone test)
- [ ] Add toast for: "touch x,y -> word|none"

STEP 3: HIT-TEST [PENDING]
- [ ] Implement inflated box hit-test (6dp)
- [ ] Implement nearest-word hit-test (28dp, vertical weight 2x)
- [ ] Prevent crossing lines

STEP 4: GESTURES [PENDING]
- [ ] Smart Copy: only tap
- [ ] Smart OK: tap/long-press/drag logic with `viewConfiguration` constants

STEP 5: PILLS [PENDING]
- [ ] Surface/clickable pills, above gesture layer
- [ ] Small height (36dp)

STEP 6: BUBBLE RESTORATION [PENDING]
- [ ] Create `restoreOverlays()` in `CaptureSessionService`
- [ ] Hook into all exit points (Cancel, Back, normal finish, onDestroy, crash)

STEP 7: PROOF [PENDING]
- [ ] Build & Verify
