# Smart Capture Phase 5 Tasks Checklist

STEP 1: Full-screen frozen frame & Crash Fixes
10. [x] Hide bubble, wait 300ms, grab frame at realScreenSize() - CaptureSessionService:802
11. [x] Show full-screen edge-to-edge image - SmartCaptureActivity:90
12. [x] Back press = Cancel, try-catch protection around onCreate - SmartCaptureActivity:57
13. [x] Black-frame check: 99% black pixels -> dialog/toast - SmartCaptureActivity:198

STEP 2: OCR & Definition Panel Integration
14. [x] Run ML Kit on background thread - SmartCaptureActivity:99
15. [x] Reuse existing definition panel (`SaveWordSheet`, `SaveSelectionSheet`) via `CaptureViewModel` - SmartCaptureActivity:145,168
16. [x] Smart Copy: tap selects word, opens definition panel - SmartCaptureActivity:131
17. [x] Smart OK: selection confirmed, opens multi-selection panel - SmartCaptureActivity:137

STEP 3: Teardrop Handles and Drag Selection
18. [implemented, needs phone test] Selection state with startIndex/endIndex - SmartSelectionOverlay:31
19. [implemented, needs phone test] Auto-select first word on open - SmartSelectionOverlay:72
20. [implemented, needs phone test] Highlight with muted accent 35% alpha - SmartSelectionOverlay:131-140
21. [implemented, needs phone test] Teardrop handles: 10dp radius circles in bronze color - SmartSelectionOverlay:143-147
22. [implemented, needs phone test] Drag hit-test at 24dp above touch - SmartSelectionOverlay:103-115
23. [implemented, needs phone test] Long-press: haptic, select word, extend selection - SmartSelectionOverlay:86-91
24. [implemented, needs phone test] Start handle below first selected word - SmartSelectionOverlay:139-143
25. [implemented, needs phone test] End handle below last selected word - SmartSelectionOverlay:144-148

STEP 4: Floating Pills
26. [implemented, needs phone test] Cancel/OK pills 96dp above bottom - SmartSelectionOverlay:154-162

STEP 5: Proof & Verification
27. [x] Log.d("SMARTCAP", ...) for all events
28. [x] Build passes CI successfully (Run #46784405039)
29. [x] APK available for testing
