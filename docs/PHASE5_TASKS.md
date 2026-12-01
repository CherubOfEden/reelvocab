# Smart Capture Phase 5 Tasks Checklist

STEP 0: Find the current code ✓
1. [DONE] Capture UI for Smart Copy/Smart OK: `InAppCapture.kt` - Composable with Dialog, half-screen panel
2. [DONE] Screenshot grab: `CaptureSessionService.kt` uses MediaProjection + VirtualDisplay + ImageReader
3. [DONE] ML Kit dependency: `OcrEngine.kt` uses bundled `TextRecognizerOptions.DEFAULT_OPTIONS`
4. [DONE] Definition lookup: `enrichment.enrich()` and `dictionary.lookupLocal()` in `EnrichmentService` / `AudioInsights.kt`
5. [DONE] Other modes (Guided Lines, Quick Words) in same file with `QuickWordPicker` and `CaptureLineRow` - keep unchanged

STEP 1: Full-screen frozen frame
10. [x] Hide bubble, wait 300ms, grab frame at realScreenSize()
11. [x] Show full-screen edge-to-edge image with no scaling/padding/panel
12. [x] Back press = Cancel, log bitmap and view sizes matching within 1px
13. [x] Black-frame check: 99% black pixels -> dialog "Try Quick Dictionary instead"

STEP 2: OCR
14. [ ] Run ML Kit on background thread with bundled model
15. [ ] Show progress indicator, toast "No text found" and close if empty
16. [ ] Build word list with text, bounding box, line index in reading order
17. [ ] Lookup text = stripped word (join multi-word with spaces)

STEP 3: Selection and handles (shared)
18. [ ] Selection = contiguous range [startIndex, endIndex]
19. [ ] On open, nearest word to center is auto-selected
20. [ ] Highlight: muted bronze 35% alpha, merged rectangle per line
21. [ ] Teardrop handles: 10dp radius, below first/last word
22. [ ] Dragging: hit-test shifted up 24dp, nearest word, start can't pass end
23. [ ] Tap on word within 24dp: select that word. Tap empty: change nothing
24. [ ] Long-press: haptic, select word, extend without lifting

STEP 4: Mode A, Smart Copy
25. [ ] No OK button, floating Cancel at bottom (96dp above)
26. [ ] Tap any word (including highlighted) -> panel slides up
27. [ ] Panel open: tap another word replaces content
28. [ ] Handle drag end -> update panel
29. [ ] Cancel closes whole overlay

STEP 5: Mode B, Smart OK
30. [ ] Auto-highlighted word with handles visible at bottom
31. [ ] Floating Cancel/OK row at bottom (96dp above)
32. [ ] Tap, long-press, drag handles -> selection
33. [ ] Only OK pressed -> panel slides up
34. [ ] Cancel closes whole overlay

STEP 6: Definition panel (both modes)
35. [ ] Reuse existing definition panel composable and lookup
36. [ ] Slides up OVER frozen screen, covers max 55% height
37. [ ] Frozen frame never scaled/moved
38. [ ] Dismiss: swipe down, tap above, close button - keeps selection
39. [ ] Cancel only closes whole overlay
40. [ ] Old half-screen layout removed for Smart Copy/Smart OK

STEP 7: Proof
41. [ ] Add Log.d("SMARTCAP", ...) for all events
42. [ ] Verify Media3 crop still works, toast shows expected size