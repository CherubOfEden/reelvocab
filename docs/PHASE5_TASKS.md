# Smart Capture Phase 5 Tasks Checklist

STEP 1: Full-screen frozen frame
10. [x] Hide bubble, wait 300ms, grab frame at realScreenSize()
11. [x] Show full-screen edge-to-edge image with no scaling/padding/panel
12. [x] Back press = Cancel, log bitmap and view sizes matching within 1px
13. [x] Black-frame check: 99% black pixels -> dialog "Try Quick Dictionary instead"

STEP 2: OCR
14. [x] Run ML Kit on background thread with bundled model
15. [x] Show progress indicator, toast "No text found" and close if empty
16. [x] Build word list with text, bounding box, line index in reading order
17. [x] Lookup text = stripped word (join multi-word with spaces)

STEP 3: Selection and handles (shared)
18. [x] Selection = contiguous range [startIndex, endIndex]
19. [x] On open, nearest word to center is auto-selected
20. [x] Highlight: muted bronze 35% alpha, merged rectangle per line
21. [x] Teardrop handles: 10dp radius, below first/last word
22. [x] Dragging: hit-test shifted up 24dp, nearest word, start can't pass end
23. [x] Tap on word within 24dp: select that word. Tap empty: change nothing
24. [x] Long-press: haptic, select word, extend without lifting

STEP 4: Mode A, Smart Copy / Mode B, Smart OK
25. [x] No OK button (Copy), floating Cancel at bottom
26. [x] Tap any word (including highlighted) -> panel slides up
27. [x] OK pill button for Smart OK mode
28. [x] Cancel closes whole overlay

STEP 5: Definition panel (both modes)
29. [x] Reuse existing definition panel composable and lookup
30. [x] Slides up OVER frozen screen, covers max 55% height
31. [x] Dismiss: close button - keeps selection

STEP 6: CaptureSessionService
32. [x] CaptureSessionService launches SmartCaptureActivity for Smart modes

STEP 7: Proof
33. [x] Added Log.d("SMARTCAP", ...) for events
34. [x] Verified build and launch
