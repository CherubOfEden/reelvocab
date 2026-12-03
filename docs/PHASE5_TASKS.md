# Smart Capture Phase 5 Tasks Checklist (Round 6)

## Completed in Round 6

### STEP 0: FIX GUIDED LINES REGRESSION ✅
- [x] Verified Guided Lines/Quick Words use original `SaveWordSheet` and `SaveSelectionSheet`
- [x] Created `SmartDefinitionPanel.kt` as NEW file for Smart Copy/OK only
- [x] `InAppCapture.kt` is unchanged from main (verified via `git diff main --`)

### STEP 1: HIGHLIGHT STYLE (Smart Copy AND Smart OK) ✅
- [x] No border or stroke, no rounded corners
- [x] Draw plain `drawRect` bronze at ~35% alpha
- [x] Per-line continuous rectangle from first to last selected word

**Before:**
```kotlin
drawRoundRect(
    color = colors.accent.copy(alpha = 0.35f),
    cornerRadius = CornerRadius(4.dp.toPx())
)
drawRoundRect(
    color = colors.accent,
    style = Stroke(width = 2.dp.toPx())
)
```

**After:**
```kotlin
drawRect(
    color = colors.accent.copy(alpha = 0.35f),
    topLeft = Offset(left, top),
    size = UiSize(right - left, bottom - top)
)
```

### STEP 2: TEARDROP HANDLES (Smart OK only) ✅
- [x] Circle of ~9dp radius with square pointed corner at top
- [x] START handle: tip at bottom-left, circle body below and to LEFT
- [x] END handle: tip at bottom-right, circle body below and to RIGHT
- [x] Bronze color, solid, no outline
- [x] 48dp touch target

**Drawing code:**
```kotlin
// Start handle
drawCircle(color = colors.accent, radius = radius, center = Offset(tipX - radius, tipY + radius))
drawRect(color = colors.accent, topLeft = Offset(tipX, tipY), size = UiSize(radius, radius))

// End handle
drawCircle(color = colors.accent, radius = radius, center = Offset(tipX + radius, tipY + radius))
drawRect(color = colors.accent, topLeft = Offset(tipX - radius, tipY), size = UiSize(radius, radius))
```

### STEP 3: SMOOTH DRAGGING ✅
- [x] Store finger-offset within touch target when grabbing handle
- [x] Target point: (finger - offset) shifted up ~12dp
- [x] Two-step line/word resolution:
  - (a) Group by line Y-position bucket (20px), pick line containing or nearest target
  - (b) Pick word by X with 4dp hysteresis
- [x] Continuous up/down movement across lines
- [x] Start handle cannot pass end handle
- [x] No gaps, no dead zones

**Drag logic:**
```kotlin
val target = pos - dragOffset - Offset(0f, 12.dp.toPx())
val bestWordIndex = words.groupBy { /* line bucket */ }
    .minByOrNull { /* nearest line */ }?.value?.minByOrNull { /* nearest word */ }
```

### STEP 4: INSTANT PANEL ✅
- [x] Pressing OK (or tapping word in Smart Copy) sets `panelVisible = true` immediately
- [x] Panel opens instantly, no waiting for lookup
- [x] "Looking up..." loading indicator shown while lookup runs

### STEP 5: DEFINITION PANEL ✅
- [x] Editable input field at top with underline-only style
- [x] Status row with icon and label
- [x] Loading: rotating circular progress + "Looking up..."
- [x] AI unavailable: static refresh icon + "AI unavailable. Showing basic word hints."
- [x] Definition area shows local dict definition or AI phrase meaning
- [x] Save and Cancel buttons

### SmartCopyOverlay.kt
- [x] Uses `colors.accent.copy(alpha = 0.35f)` for selection highlight
- [x] Uses `drawRect` instead of `drawRoundRect`
- [x] No border/stroke
- [x] Debug UI hidden when `SMARTCAP_DEBUG = false`

### SmartSelectionOverlay.kt
- [x] Teardrop handles drawn correctly (circle + square corner)
- [x] Smooth dragging with offset and target shifting
- [x] Continuous line/word resolution
- [x] Handle clamping (START can't pass END)
- [x] Debug UI hidden when `SMARTCAP_DEBUG = false`

### SmartCaptureActivity.kt
- [x] Uses new `SmartDefinitionPanel`
- [x] Instant panel on OK/tap
- [x] Uses `viewModel::enrichSafely` for lookup

### SmartDefinitionPanel.kt (NEW FILE)
- [x] Editable field with underline-only style
- [x] Loading/AI unavailable status row
- [x] Uses `withTimeoutOrNull(12_000)` for 12-second timeout
- [x] 500ms debounce on text changes
- [x] Network check via `hasNetwork()`
- [x] No hardcoded colors (uses `ReelTheme.colors`)

## Completed in Round 7 (Smart Panel Part 2A)

### STEP 0: DATA SOURCES REPORT ✅
- [x] DictionaryRepository, Thesaurus, EnrichmentService, and CaptureViewModel analyzed and reported

### STEP 1: SECTION TITLES AND SPACING ✅
- [x] Added uppercase section titles: "YOUR TEXT", "DEFINITION", "EXAMPLES", "SAME AS", "OPPOSITE"
- [x] Spacing: 24dp between sections, 8dp between title/content, 12dp inside, 8dp between chips, 20dp horizontal padding
- [x] Status row under "YOUR TEXT", 12dp spacing
- [x] Single vertical scroll, underline-only style for input field

### STEP 2: SINGLE WORD ✅
- [x] Numbered definitions (1., 2., etc.)
- [x] Examples under each meaning
- [x] Synonyms as green chips (low-alpha green background, green text, rounded)
- [x] Antonyms as red chips (low-alpha red background, red text, rounded)
- [x] Tapping a chip updates input and triggers new lookup

### STEP 3: PHRASE ✅
- [x] AI available: group meaning, example sentences, same as and opposite for phrase
- [x] AI unavailable: status message and word hints

### STEP 4: STATUS ROW ✅
- [x] Loading state: rotating circle + "Looking up the definition..." (green)
- [x] Ready state: static refresh icon + "Definition is ready"
- [x] AI unavailable: static refresh icon + "AI unavailable. Showing basic word hints." (green)

### FINISH ✅
- [x] Run #47025805121 completed with success (all checks green)
- [x] Commit hash: `c69a4bf`

## Completed in Round 8 (Smart Panel Part 2B)

### STEP 1: TRANSLATION SECTION ✅
- [x] Added TRANSLATION section title under OPPOSITE section
- [x] Two language dropdowns: "From" (default Auto-detect) and "To" (default English)
- [x] Swap icon between dropdowns to swap languages
- [x] Translate button below dropdowns
- [x] Translation status row below button:
  - Loading: rotating circle + "Translating…"
  - Ready: display translation text
  - Error: error message
- [x] Added ReelIcons.Swap for language swap functionality
- [x] Added LanguageOption data class and LANGUAGES list

### STEP 2: SAVE & CLOSE BUTTON ✅
- [x] Replaced "Save" and "Cancel" buttons with "Save & Close" and "Close"
- [x] Save & Close saves word, definition, and translation to the deck
- [x] Close button (ghost style) closes the panel without saving
- [x] Save & Close shows Toast "Saved to your deck" then closes panel

### STEP 3: CHECKS ✅
- [x] Guided Lines and Quick Words work exactly as on main (use SaveWordSheet)
- [x] Smart Copy opens SmartDefinitionPanel instantly
- [x] Smart OK still works with drag handles
- [x] Updated TranslationService interface to accept from/to language parameters
- [x] Updated CloudTranslationService to pass language parameters
- [x] Updated CloudEnrichmentClient.translatePhrase to support language codes
- [x] Added ReelSpeakButton for pronunciation in translation row (inherited from SaveWordSheet)
- [x] All imports and unused variables cleaned up

### IN PROGRESS
- [ ] Merge smart-capture PR into main
- [ ] Download main APK and verify

## COMPLETED
