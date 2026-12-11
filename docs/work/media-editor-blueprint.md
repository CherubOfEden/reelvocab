# Media Editor Blueprint (docs/work/media-editor-blueprint.md)

Owner-approved design for the ReelVocab media editor. It REPLACES slices E0 to E9 of docs/work/next-features-plan.md. The previous attempts failed in three ways: invented API names, a wrong layout, and steps that were too big. This document fixes all three: verified APIs plus an API probe first, a layout with exact numbers, and small slices with acceptance tests.

## 0. Rules for the AI (read first, obey literally)

0.1 One slice per message (section 16). Each report is at most 12 lines and ends with "Say next for <slice>". Rules from AGENTS.md apply (specific git add paths, CI is the compiler, no merging, no excuses, proof before claims).
0.2 NO API FROM MEMORY. Media3 changes between versions. Sources, in order: (a) the official reference page for the EXACT version pinned in libs.versions.toml (developer.android.com/reference/androidx/media3/... or the androidx/media GitHub tag), (b) the ApiProbe compile check (slice M0), (c) the fallback named in section 8. Every Media3 call the editor uses must first compile inside ApiProbe.kt. A signature that fails to compile is fixed by reading the reference page, then recorded in docs/work/media-editor-api-notes.md (a table: call, verified signature, version).
0.3 The numbers in section 3 are law. Every layout slice logs one EDITOR_LAYOUT line with the measured dp of each region. A difference above 4 dp from the table is a bug, fixed before the slice is reported.
0.4 Scope: feature/media/.../editor/**, the new module core/crop (copied crop code), Settings rows, the manifest and navigation entries this feature needs. Do NOT touch: capture code (CaptureSession, CaptureSessionService, RecordingService, CaptureActivity, SmartCaptureActivity), the Smart and Guided panels, the Worker, .github, the Gradle wrapper, the Library viewer and PlayerScreen gestures.
0.5 Non-destructive: the original file is never modified. Only "Replace original", an explicit setting AND a confirmation, may replace it, and only after a successful export.
0.6 Colors from Palette tokens only (CI token gate), strings in strings.xml (escape & as &amp;), dp and sp only, no debug UI visible by default.
0.7 Every pure rule (math, state, mapping, geometry) lives in plain Kotlin with JVM tests. UI is thin.

## 1. Product definition

Entry: Library, open an item, tap "Edit" (video, audio or image). Back returns to the Library.

Version 1 features:

| Media | Tools |
|---|---|
| Video | Split, Delete clip, Trim (drag handles), Crop (two styles, aspect chips), Rotate 90 degrees, Speed (whole video 0.25x to 4x), Volume and Mute (whole video), Undo, Redo, Export (quality), Save new or replace |
| Audio | Split, Delete clip, Trim, Speed, Volume, Undo, Redo, Export |
| Image | Crop (two styles, aspect chips), Rotate 90, Flip horizontal and vertical, Reset, Save |

NOT in version 1 (do not build, do not leave stubs): per-clip speed, text, stickers, filters, transitions, music tracks, keyframes, multiple tracks, waveform, reordering or duplicating clips, freeze frame, reverse.

## 2. UX principles

1 The preview is always visible and is at least 38 percent of the screen height. 2 Everything is undoable until export. 3 Every mode has a clear exit: Cancel or Done, never a trap. 4 One-hand friendly: the primary controls sit in the lower half. 5 Errors never lose work: failed export keeps the project and says why. 6 Calm Quiet Luxury look: dark charcoal canvas (use the dark palette tokens for the whole editor whatever the system theme), warm ivory text, bronze accent for the playhead, selection, Done and Export; Jost for UI text. 7 Haptic tick on select, split, delete, snap. 8 Motion 150 to 250 ms, no flicker, no layout jumps when panels open (panels replace the tool strip in place). 9 Feedback for every action within 100 ms.

## 3. Layout (law)

Tokens: page margin 16 dp; touch targets at least 48 dp; section gap 12 dp; corner radius for panels 16 dp; text: 14 sp body, 12 sp labels, time text 12 sp. Look up the real token names in Palette.kt and Type.kt in M0 and write them into the api-notes file. The editor draws edge to edge on black; the top bar and tool areas handle insets with padding; the preview area has no inset padding.

### 3.1 Portrait, Edit mode (video)

```
+--------------------------------------+
| status bar inset                      |
+--------------------------------------+
| X      name (ellipsis)      [Export]  |  top bar 56 dp
+--------------------------------------+
|                                      |
|              PREVIEW                 |  weight(1f), black,
|        media drawn with Fit          |  at least 38 percent of height
|   [00:12.4 / 01:30.0]    (play)      |  overlay chip bottom-left, play circle centre
+--------------------------------------+
| play   00:12 / 01:30        undo redo |  transport row 44 dp
+--------------------------------------+
|  ruler: 0:00   0:05   0:10   0:15     |  timeline area 120 dp:
|  [thumb][thumb]|[thumb][thumb][thumb] |   top padding 8, ruler 20,
|        playhead (fixed centre)        |   track 64, bottom strip 28
|  Clip 2 - 12.4 s                      |   (selected clip info, 12 sp muted)
+--------------------------------------+
| Split Delete Crop Rotate Speed Volume |  tool strip 76 dp, horizontal scroll
+--------------------------------------+
| navigation bar inset                  |
+--------------------------------------+
```

Fixed heights on an 800 dp tall phone: top bar 56, transport 44, timeline 120, tools 76. Preview = 800 - status 24 - 56 - 44 - 120 - 76 - nav 48 = 432 dp (54 percent). On a 640 dp phone: 272 dp (42 percent). COMPACT MODE when the window is shorter than 600 dp: timeline 104 (ruler 16, track 56, strip 24), tools 64, transport row hidden (play and time move onto the preview overlay). The preview must still be 38 percent or more; if not, compact mode applies and then the tool labels hide (icons only).

Top bar: left X (back, confirms when dirty); title is the file name; right bronze pill "Export" (48 dp tall touch area, 36 dp visual).
Preview overlay: a time chip bottom-left (12 sp, translucent charcoal 60 percent, 8 dp radius); the play or pause circle (56 dp, translucent) only while paused or for 1.2 s after a tap.
Transport row: play or pause icon button 48 dp, time text "00:12 / 01:30" (tabular, muted ivory), undo and redo icon buttons at the right (disabled look when empty).
Timeline: details in section 4.
Tool strip: each tool is a 64 dp wide, 76 dp tall cell: 24 dp icon, 11 sp label below, 8 dp padding; active tools have a bronze icon and a small bronze dot; disabled tools are 38 percent opacity. Order: Split, Delete, Crop, Rotate, Speed, Volume. Tools with a non-default value show a small badge text (for example "1.5x").

### 3.2 Panels that replace the tool strip in place (Speed and Volume)

Height 112 dp, same position as the tool strip, no layout jump: row 1 (40 dp): title "Speed" left, value "1.5x" bronze right; row 2 (48 dp): slider with detents at 0.25, 0.5, 1, 1.5, 2, 3, 4; row 3 (24 dp): "Reset" text button left, "Done" bronze text button right. Volume: slider 0 to 100 percent, a Mute toggle at the left of row 3. Changes preview instantly; they commit to history on Done; the X in the top bar cancels the panel.

### 3.3 Portrait, Crop mode (video and image)

```
+--------------------------------------+
| X          Crop               [Done]  |  56 dp
+--------------------------------------+
|                                      |
|   PREVIEW (frame at the playhead,    |  weight(1f), at least 55 percent
|    paused) with the crop overlay      |
|                                      |
+--------------------------------------+
|  [ Drag handles | Swipe gesture ]     |  segmented control 44 dp, 16 dp margins
|  Free Original 1:1 4:5 3:4 9:16 16:9  |  aspect chips 48 dp, horizontal scroll
|  1080 x 1920 px              Reset    |  info row 40 dp
+--------------------------------------+
| navigation bar inset                  |
+--------------------------------------+
```

Crop mode hides the timeline and the tool strip; the preview grows. X cancels (discards crop edits), Done commits one history entry.

### 3.4 Export sheet (modal bottom sheet, 16 dp top radius)

Title "Export". Quality, radio rows 48 dp: Original (default), High 1080p, Medium 720p, Low 480p (hide any option larger than the source). A line "Result: 01:12 (speed 1.5x)" (computed length). Checkbox "Replace original" (only shown when the Settings option is on; default unchecked; confirming dialog before replacing). Button "Export" (bronze, full width, 52 dp). While exporting: determinate progress bar, percent text, "Cancel" button, screen kept on, the sheet cannot be dismissed by a swipe. Success: "Saved to Library" with "Open" and "Done". Failure: the real reason in plain words and "Try again".

### 3.5 Landscape

```
+----------------------------------------------------+
| X   name                                [Export]    |  top bar 48 dp
+----------------------------------------------+-----+
|                                              |tools|  tool column 72 dp wide,
|                PREVIEW (weight)              |(vert|  vertical scroll
|   [time chip]                  (play)        | ical)|
+----------------------------------------------+-----+
|  ruler + track + clip info (96 dp)                  |  timeline full width
+----------------------------------------------------+
```
Transport controls are overlaid on the preview (play centre, undo and redo top-right of the preview, time chip bottom-left). Speed and Volume panels open as a 280 dp wide side sheet replacing the tool column.

### 3.6 Audio editor

Same layout as 3.1, but the preview area shows a centered card: audio icon 72 dp, the file name, the duration. Timeline track shows flat bronze-tinted blocks (no thumbnails). Tools: Split, Delete, Speed, Volume. No Crop, no Rotate.

### 3.7 Image editor

Top bar (X, name, bronze "Save"); preview fills the rest; a bottom tool strip 76 dp: Crop, Rotate, Flip H, Flip V, Reset. Crop opens the Crop mode of 3.3.

### 3.8 Copy (strings.xml; keep short and calm)

"Select a clip first", "A video needs at least one clip", "Move the playhead away from the edge", "Discard changes?" with "Keep editing" and "Discard", "Exporting... keep the app open", "Could not save: <reason>", "Saved to Library", "Not enough storage space", "This file can't be edited on this phone: <reason>".

### 3.9 States

Loading: spinner centered in the preview plus muted text "Opening...". Error: a card with the reason and "Back". Empty states do not exist (an item always has media). Every panel and sheet has a loading, ready and error state.

## 4. Interaction specification

4.1 Preview: tap toggles play or pause. Nothing else (no pinch, no double tap).
4.2 Timeline model: the PLAYHEAD IS FIXED at the horizontal centre; the clips scroll under it. Timeline time in milliseconds is the sum of the kept clips, in SOURCE-rate time (speed never changes the timeline; the Export sheet shows the speed-adjusted result length).
4.3 Scale: pxPerSecond in dp; default 64; range 24 to 240; pinch with two fingers zooms around the playhead; double tap on the track toggles "fit all" (when it fits that range) and back.
4.4 Scrolling: one-finger horizontal drag scrubs: playheadMs = clamp(playheadMs - dx / pxPerMs, 0, duration); fling uses decay; while the finger is down or flinging, the player seeks with SeekParameters.CLOSEST_SYNC (throttled to one seek per 50 ms) and on release with EXACT; during playback the playhead follows the player (ticker every frame via withFrameNanos). Feedback loop rule: while the user scrubs, the player does not move the playhead; while playing, user scrubbing pauses playback and resumes it on release only if it was playing.
4.5 Clip blocks: height 64 dp; 2 dp gap and a thin ivory separator between clips; the selected clip has a 2 dp bronze outline and two trim handles (24 dp wide, 64 dp tall, bronze, rounded 6 dp) at its left and right edges; handles' touch area is 48 dp wide. Tap a clip selects it (haptic tick); tap empty space deselects.
4.6 Invariants for clips (version 1): the clips are ordered by source time and never overlap: clip i has srcStartMs less than srcEndMs, srcEndMs of clip i is at most srcStartMs of clip i+1. Minimum clip length 500 ms.
4.7 Trim: dragging a handle changes srcStartMs or srcEndMs of the selected clip, within [previous clip's srcEndMs (or 0), next clip's srcStartMs (or the source duration)] and the minimum length. So a trim can also win back footage that was cut away (a restored middle part), but never overlap a neighbour. While dragging, the preview shows the frame at the handle (seek CLOSEST_SYNC); one history entry on release; snapping to the playhead and clip edges within 8 dp with a haptic tick.
4.8 Split: cuts the clip under the playhead at the playhead time (the selection is not required). Refused with the toast "Move the playhead away from the edge" if the cut would leave a piece shorter than 500 ms. After a split nothing is selected, haptic tick.
4.9 Delete: enabled only when a clip is selected (otherwise the tool is dimmed and tapping it shows "Select a clip first"). Refused when only one clip remains ("A video needs at least one clip"). After deleting, the remaining clips close the gap, the playhead keeps its timeline time (clamped), the selection clears.
4.10 Undo and redo: a stack of immutable EditorState snapshots (50 entries). One entry per completed action (split, delete, trim release, rotate, speed Done, volume Done, crop Done). Any new action clears the redo stack.
4.11 Rotate: each tap rotates 90 degrees clockwise (0, 90, 180, 270), instant preview, one history entry.
4.12 Back and X: when the project differs from its initial state, show "Discard changes?"; during export Back asks to cancel the export.
4.13 Lifecycle: pause playback in onStop; release the ExoPlayer in onDestroy; the editor state survives rotation (ViewModel); keep the screen on only while exporting.
4.14 Accessibility: contentDescription on every icon button; the timeline exposes custom accessibility actions ("Split at playhead", "Delete selected clip"); all text scales with the system font up to 1.3x without clipping; touch targets 48 dp.

## 5. Architecture

Packages under feature/media/.../editor:
- model/ (pure, JVM tested): Clip, EditorState, EditorHistory, TimelineMath, PreviewGeometry, CropSpec, ExportPlan.
- engine/: EditorPlayer (ExoPlayer wrapper), ThumbnailProvider, ExportEngine (Transformer), ImageEngine, MediaProbe (duration, size, rotation).
- ui/: EditorScreen, EditorTopBar, PreviewPane, TransportRow, TimelineView, ToolStrip, SpeedPanel, VolumePanel, CropPanel, ExportSheet.
- EditorViewModel: single source of truth, exposes StateFlow<EditorUiState>, takes EditorEvent.

New module core/crop: COPIES (not moves) of the drag-handles overlay logic, SwipeCropView and the geometry helpers from feature/capture, because feature modules cannot import each other. The capture versions stay untouched. Record the duplication as tech debt in docs/STATE.md. Dependency direction: feature/media depends on core/crop; core/crop depends on nothing of the app.

EditorState (immutable): sourceUri, kind (Video, Audio, Image), sourceDurationMs, sourceWidth, sourceHeight (displayed, after the file's rotation metadata), clips: List<Clip>, selectedIndex: Int?, rotationDeg (0, 90, 180, 270, clockwise), flipH, flipV (images only), crop: CropRect? (normalized 0..1 in the DISPLAYED frame AFTER rotation), cropAspect, speed: Float (default 1.0), volume: Float (0..1, default 1.0), muted: Boolean.
EditorUiState adds: playheadMs, isPlaying, pxPerSecond, mode (Edit, Crop, Speed, Volume, Export), cropStyle (Drag, Swipe), export (Idle, Running(progress), Done(uri), Failed(reason)), loading, error, canUndo, canRedo, thumbnails status.
Threading: ExoPlayer, Transformer and the player surface run on the main thread; thumbnails and image work on Dispatchers.IO with at most 2 concurrent jobs; the ViewModel never holds a Context except the application context.

## 6. Pure models and math (JVM tests required)

6.1 TimelineMath: timelineDuration(clips) = sum(srcEnd - srcStart). timelineToSource(t): returns (clipIndex, sourceMs) and sourceToTimeline(clipIndex, sourceMs); both inverse of each other; t at an exact boundary belongs to the NEXT clip, except t equal to the duration which belongs to the last clip. clipStartTimeline(i) = sum of the lengths before i.
6.2 Operations (each returns a new state or a Refused(reason)): splitAt(t), deleteSelected(), trim(index, newStart, newEnd), select(index), rotate(), setSpeed(), setVolume(), setCrop(rect, aspect), reset().
6.3 History: push(state), undo(), redo(), limit 50, dedupe identical states.
6.4 Screen mapping: xForTime(t, playheadMs, pxPerMs, centerX) = centerX + (t - playheadMs) * pxPerMs; timeForX is the inverse.
6.5 Snap: snapTo(candidate, targets, thresholdPx) returns the nearest target within the threshold else the candidate.
6.6 PreviewGeometry: fitRect(contentW, contentH, areaW, areaH) (centered, scale to fit); rotatedSize(w, h, deg); cropLayout(areaW, areaH, frameW, frameH, crop) giving the three nested boxes of section 7.3.
6.7 CropMath: aspectValue(chip, frameW, frameH); initialRectFor(aspect, frame) (largest centered rectangle of that aspect); resizeKeepingRatio(rect, edge or corner, delta, aspect, bounds); clamp to [0,1] with a minimum size of 8 percent; toPixels(rect, frameW, frameH) with width and height rounded DOWN to even numbers; toNdc(rect) = left 2l-1, right 2r-1, top 1-2t, bottom 1-2b.
6.8 ExportPlan: from EditorState to a data description (clips with start and end, rotation, crop NDC, speed, volume, mute, target height) that the engine turns into Media3 objects; pure and unit tested (for example "two clips, crop 1:1, speed 2" produces the expected plan).
Required test examples: three splits give four clips and the right durations; deleting the middle clip closes the gap and maps timeToSource across it; a trim cannot pass a neighbour; split near an edge is refused; the last clip cannot be deleted; undo and redo sequences; fitRect for 2400x1080 in 1080x1800; toPixels rounds to even; toNdc(0,0,1,1) gives left -1, right 1, top 1, bottom -1.

## 7. Playback engine

7.1 EditorPlayer wraps one ExoPlayer. The playlist is the clips: one MediaItem per clip, all with the same uri, each with a MediaItem.ClippingConfiguration (start and end position in ms). Seek mapping: timeline t gives (i, posMs) and player.seekTo(i, posMs) (inside a clipped item position 0 is the clip start). Playback parameters: speed through player.setPlaybackParameters, volume through player.volume (0 when muted).
7.2 Surface: use a PlayerView inflated from an XML layout (res/layout/editor_player_view.xml) with app:surface_type="texture_view", app:use_controller="false", app:resize_mode="fit" and a black shutter. TextureView is required because the crop and rotation preview resizes and clips the view; SurfaceView would not follow. Put it in Compose with AndroidView.
7.3 Preview of rotation and crop, using only layout (no ExoPlayer effects, no CompositionPlayer: it is experimental): three nested boxes. Box A (clip): size = cropWidth x cropHeight where cropWidth = (r - l) * rotatedFrameW * k and cropHeight = (b - t) * rotatedFrameH * k, centered in the preview area, clipToBounds; k is the scale that fits the crop rectangle into the area. Box B (rotated frame): size rotatedFrameW*k x rotatedFrameH*k, offset by (-l * rotatedFrameW * k, -t * rotatedFrameH * k). Box C (the unrotated player view, centered in B): size unrotated displayed W*k x H*k with graphicsLayer(rotationZ = rotationDeg). With no crop and no rotation this reduces to a plain Fit. The three sizes come from PreviewGeometry.cropLayout with unit tests.
7.4 Displayed size: use player.videoSize after onVideoSizeChanged; also read MediaMetadataRetriever (width, height, METADATA_KEY_VIDEO_ROTATION) in MediaProbe and log both; if the player reports unapplied rotation of 90 or 270, swap width and height. Log "EDITOR_MEDIA probe=WxH rot=<deg> player=WxH" for the first load and use the player's value.
7.5 Audio: audio-only items use the same player without a surface. Images do not use the player.
7.6 Errors: any PlaybackException shows the error card with the reason and a Back button. Unsupported file: "This file can't be edited on this phone: <reason>".

## 8. Media3 API reference (verified versus to verify)

Verified from developer.android.com (the editing guide and the Media3 1.9.0 release article, December 2025): modules media3-transformer, media3-effect, media3-common (the guide shows 1.11.1 as the sample version: use the version already in libs.versions.toml and keep ALL media3 modules on the same version); media3-inspector with MetadataRetriever and FrameExtractor (new in 1.9.0); Transformer.Builder(context) with setVideoMimeType and setAudioMimeType; EditedMediaItem; Effects; built-in effects Presentation, ScaleAndRotateTransformation, Crop (the guide shows Crop(-0.5f, 0.5f, -0.5f, 0.5f) as an example of left, right, bottom, top in the -1 to 1 space); Composition.Builder(ImmutableList.of(sequence)); since 1.9.0 EditedMediaItemSequence is created with EditedMediaItemSequence.Builder(setOf(C.TRACK_TYPE_AUDIO, C.TRACK_TYPE_VIDEO)) and static helpers withAudioFrom(items), withVideoFrom(items), withAudioAndVideoFrom(items); since 1.9.0 speed is set with EditedMediaItem.Builder.setSpeed(SpeedProvider) (a SpeedProvider returning one constant speed and C.TIME_UNSET for the next change) and Effects.createExperimentalSpeedChangingEffects() is deprecated; Transformer uses InAppMp4Muxer by default; CompositionPlayer is experimental (not used); ExoPlayer has mute() and unmute().

To verify in M0 (ApiProbe) before use; use the fallback if it does not compile or does not behave:
| Need | Primary | Fallback |
|---|---|---|
| Clip a MediaItem | MediaItem.Builder().setUri().setClippingConfiguration(MediaItem.ClippingConfiguration.Builder().setStartPositionMs().setEndPositionMs().build()) | none, this is core |
| Thumbnails | FrameExtractor.Builder(context, mediaItem).build() then getFrame(positionMs) (or getThumbnail()) with .await() | MediaMetadataRetriever.getFrameAtTime(timeUs, OPTION_CLOSEST_SYNC), scaled down |
| Rotate | ScaleAndRotateTransformation.Builder().setRotationDegrees(deg).build() (check in the Javadoc whether the angle is clockwise or counterclockwise and map the app's clockwise steps accordingly; add a unit test for the mapping) | none |
| Crop | Crop(left, right, bottom, top) in NDC | none |
| Output size | Presentation.createForHeight(h) (and the 16:9 safe even-size rule) | skip scaling (quality Original only) |
| Speed | EditedMediaItem.Builder.setSpeed(provider) | SonicAudioProcessor plus a speed-change video effect from the pinned version's reference; if neither compiles, hide Speed and record it in STATE.md |
| Mute | EditedMediaItem.Builder.setRemoveAudio(true) | an audio processor with zero gain |
| Volume | an audio processor in Effects (for example ChannelMixingAudioProcessor with a scaled mixing matrix) | only Mute (hide the slider, keep a Mute toggle) |
| Audio-only export | EditedMediaItemSequence.withAudioFrom(items), AAC, .m4a name | record as unsupported |
| Progress and cancel | transformer.getProgress(ProgressHolder) polled every 200 ms; transformer.cancel() | none |
| Listener | Transformer.Listener onCompleted(Composition, ExportResult), onError(Composition, ExportResult, ExportException) | none |
Transformer must be built, started and cancelled on the application thread (the main Looper).

## 9. Thumbnails

Cell width = 64 dp wide, 64 dp tall (square cells, center-cropped) for one frame per cell; the time of a cell is the source time at its center. Cache key = (uri, sourceTimeRoundedTo500ms); LruCache of bitmaps up to 16 MB; at most 2 concurrent extractions on Dispatchers.IO; extraction scaled to 128 px on the long side; visible range plus 2 cells each side is loaded, everything else cancelled when scrolling away; a placeholder (charcoal block) while loading; on failure a charcoal block with no retry loop. At zoom changes the cells re-tile without reloading frames that are in the cache (nearest 500 ms).

## 10. The two crop methods (reuse, do not reinvent)

Both methods edit the same CropRect (normalized 0..1 in the displayed frame after rotation) and show the same bottom controls (3.3).
10.1 Drag handles: copy the existing capture drag-handles logic into core/crop: four edge handles and four corner handles, touch zones 48 dp extending inward, a draggable body that moves the whole rectangle, dimmed area outside the crop, white border, live "W x H px". Initial rectangle = the whole frame (or the aspect chip's initialRectFor). With an aspect lock, an edge drag keeps the ratio (resizeKeepingRatio, scaling about the opposite edge or corner) and clamps to the bounds.
10.2 Swipe gesture: copy SwipeCropView logic into core/crop and use it in its NO-BITMAP mode over the preview (transparent view, normalized output through cropNormalized()). Behavior as in the capture version: after 16 dp the edge is chosen from the swipe direction and locked for the gesture, the edge follows the finger one to one, minimum size 8 percent, weak snap to the frame border only on release. With an aspect lock, the edge follows the finger and the OTHER axis scales about the center so the ratio holds; if this cannot be made smooth, Swipe ships with Free only, ratio chips are disabled while Swipe is active (shown muted with "Use Drag handles for fixed ratios") and the decision is written in STATE.md.
10.3 Common: the segmented control remembers the last style (preferences); switching style keeps the current rectangle; Reset restores the full frame; Free, Original, 1:1, 4:5, 3:4, 9:16, 16:9, 4:3 chips (Original is the source's aspect); the frame shown in Crop mode is the frame at the playhead, paused; Done stores the rectangle, Cancel restores the previous one. The overlay draws over imageRect (the Fit rectangle of the rotated frame), never over the padded area.
10.4 Both methods must produce the same normalized values for the same on-screen rectangle (a parity unit test using the geometry helpers).

## 11. Export engine

11.1 Build from ExportPlan: for each clip an EditedMediaItem (MediaItem with ClippingConfiguration; effects: videoEffects in this order: rotation (if not 0), Crop (if set), Presentation (target height, if not Original); audio: mute or volume processor; setSpeed(provider) when speed is not 1). The same effect list is applied to EVERY item so all clips end with the same size. One sequence (withAudioAndVideoFrom for video, withAudioFrom for audio), one Composition, Transformer with video H.264 and audio AAC (H.265 only as a later option). Output to cache first.
11.2 Run on the main thread; ViewModel keeps the Transformer; progress polled every 200 ms into UiState; keep the screen on; Cancel calls cancel() and deletes the partial file.
11.3 Pre-checks: free space at least 1.5 times the estimated output (source size times duration ratio) else "Not enough storage space"; the source must still be readable; the output size is even.
11.4 After success: verify with MediaMetadataRetriever: duration equals the sum of the kept clips divided by speed within 0.3 s, and the size equals the expected size (crop in pixels, even) within 2 px; log "EXPORT expected=<dur>,<WxH> saved=<dur>,<WxH> ok|MISMATCH". A MISMATCH is shown to the owner only in debug builds.
11.5 Failure: ExportException is shown with its error code name and a plain sentence; the project stays open; "Try again". If an effect-heavy export fails on the phone, offer "Try again without crop preview scaling" is NOT allowed: report the real reason instead.
11.6 If the edit is only trims (no crop, rotation, speed, volume change, quality Original) try Transformer's trimming optimization ONLY if M0 verified its exact API; otherwise normal transcoding.

## 12. Images

Decode with BitmapFactory (inSampleSize for the preview, full size only at export) and apply the EXIF orientation (ExifInterface). Operations are stored as state (rotation, flipH, flipV, crop) and applied once at export: rotate and flip with Matrix, crop with the normalized rectangle to pixels (even not required), memory safe: for large images use BitmapRegionDecoder for the crop; if OOM or decode fails show "This image is too large to edit on this phone". Output format: JPEG quality 95 for JPEG sources, PNG for PNG, WebP lossless otherwise; EXIF orientation reset to normal in the output. Save through the same pipeline as videos (section 13).

## 13. Saving and library

Reuse the app's existing save pipeline (find it in M0: Gallery.save and the vault add function used by RecordingService). New item named "<original name> (edited)" with the right MIME type and duration; saved to the same MediaStore collection and folder as other app media; the library list refreshes and shows the new item first. Setting (Settings, "Media editor"): "Replace original after saving" default OFF; when ON, the export sheet shows the checkbox; replacing requires a confirmation dialog and happens only after the new file is verified, by overwriting the library entry (not by deleting before saving). Failure at any step keeps the original and the new file if it exists. Never leave a half-written file in the library.

## 14. Edge cases (each needs a test or a manual check)

Source with rotation metadata (portrait phone video) previews upright and exports upright. HDR or 10-bit source: export with the default tone mapping and, if it fails, report the reason. Variable frame rate: nothing special. Very long video (over 30 min): the timeline works through windowed drawing, thumbnails load lazily. Source deleted while editing: error card. Storage full: pre-check message. Content URI permission lost: error card "The file is no longer available". Crop smaller than the encoder minimum: refused below 8 percent. Rotate after crop: the crop rectangle is reset (rotation changes the frame), with a toast "Crop reset after rotation" unless crop is null. Crop plus speed plus several clips: all combine. Two quick taps on Split: the second is refused by the edge rule. Phone rotation while editing: state survives, layout switches. App backgrounded during export: the export continues while the process lives; on return the sheet shows the real state; if the process was killed the user sees "Export interrupted" and the original is untouched.

## 15. Logging and debug

DiagLog lines (never user text): EDITOR_OPEN(kind, WxH, duration), EDITOR_LAYOUT(window, top, preview, transport, timeline, tools, nav in dp), EDITOR_MEDIA(probe versus player size), EDITOR_ACTION(split, delete, trim, rotate, speed, volume, crop) with the new clip list, EDITOR_SEEK(source, timeline ms, mapped index and ms), EDITOR_THUMB(hits, misses, ms), EXPORT_PLAN, EXPORT_PROGRESS (every 10 percent), EXPORT result and verification. A debug-only Settings switch "Editor layout debug" draws 2 dp outlines around each region with its dp height, off by default.

## 16. Slice plan (one slice per message)

Every slice: a branch feature/media-editor (from main), commit and push after each numbered step, CI green, report with the CI run id and short sha, the test names with results, and an owner test card. Slices marked [APK] end with the APK block of the plan file (download with gh run download into ~/storage/downloads/reelvocab-<slice>, paste ls -la, run number and sha7; Settings shows Build <sha7>).

M0 RECON AND API PROBE (no behavior change). (a) Read and report with file:line: the libs.versions.toml media3 version and modules; Palette.kt and Type.kt token names; the Library to editor navigation and the current editor files; the save pipeline (Gallery.save, vault add); the capture crop files to copy (drag-handles overlay, SwipeCropView, CropGeometry); the Settings structure; whether Coil or other loaders are used. (b) Add missing dependencies at the same media3 version (inspector, exoplayer, ui, transformer, effect, common). (c) Write editor/internal/ApiProbe.kt: one function per row of section 8 that calls the API exactly as the table says (never called at runtime). CI compile is the proof; fix every failure from the official reference of the pinned version and write the verified signature in docs/work/media-editor-api-notes.md; for each row choose Primary or Fallback and write the choice. (d) Write the ApiProbe results table in the report. No UI yet.
M1 PURE MODEL AND TESTS. Everything in section 6 with the listed tests. JVM only.
M2 [APK] LAYOUT SKELETON. EditorScreen with fake state and NO player: top bar, preview placeholder (a ratio-correct gray frame), transport row, timeline placeholder with fake clip blocks, tool strip, Speed and Volume panels as static UI, portrait, compact and landscape variants, insets, font scale 1.3. Add the EDITOR_LAYOUT log and the debug outlines switch. Acceptance: heights within 4 dp of section 3 on the owner's phone; the preview is at least 38 percent; no overlap; the Library opens this screen from "Edit". Test card: portrait, landscape, a large font setting.
M3 [APK] PLAYER AND PREVIEW. EditorPlayer, the texture-view PlayerView, playlist from state, play and pause, time chip, MediaProbe, EDITOR_MEDIA log, error card, lifecycle, images in the preview, audio card. Acceptance: the video shows Fit, upright, in the preview area; rotation of the phone keeps position; leaving the editor releases the player.
M4 [APK] TIMELINE (read only). The custom timeline: fixed playhead, scrolling, fling, ruler, clip blocks from state (still a single clip), thumbnails with cache, pinch zoom, fit-all double tap, scrub-seek and playback-follow without feedback loops, EDITOR_SEEK logs. Acceptance: scrubbing shows the right frame; playback moves the timeline smoothly; thumbnails load progressively without jank.
M5 [APK] CLIP EDITING. Select, Split, Delete, trim handles, snapping, haptics, Undo and Redo, the discard dialog, edited playback through the clip playlist. Acceptance: split twice, delete the middle, the preview plays the two remaining parts without the cut-out part, undo restores it, trimming back can win the cut-out footage again.
M6 [APK] ROTATE, SPEED, VOLUME. The panels, preview effects (rotation by layout, speed by player parameters, volume by player), tool badges, history. Acceptance: all three change the preview instantly and undo works; Mute works.
M7 [APK] CROP CORE AND DRAG HANDLES. core/crop (copied logic), Crop mode UI (3.3), aspect chips, ratio lock, info row, Done, Cancel, Reset, applied preview (7.3). Acceptance: crop 1:1 and Free; the applied crop shows only the cropped region filling the preview; undo works; rotate resets the crop.
M8 [APK] SWIPE CROP. The second method in the same Crop mode, the segmented control with the remembered choice, the parity test, the ratio decision of 10.2. Acceptance: both methods give the same final rectangle for the same drag distances within 2 percent.
M9 [APK] EXPORT. ExportEngine, the sheet, progress, cancel, pre-checks, saving, "(edited)" naming, the Replace option, verification logs, audio-only export. Acceptance test card: 30 s video, split at 10 s and 20 s, delete the middle, speed 1.5x, crop 1:1, rotate: export Original; the result has the expected duration (10 s / 1.5 plus 10 s / 1.5 = 13.3 s) and a square size and plays in the Library and the Gallery.
M10 [APK] IMAGE EDITOR. Section 3.7 and 12, both crop styles, rotate, flip, reset, save "(edited)".
M11 [APK] AUDIO EDITOR. Section 3.6: timeline blocks, split, delete, trim, speed, volume, export to .m4a.
M12 [APK] POLISH AND REGRESSION. Small-screen compact mode checks, accessibility actions, haptics, copy review, edge cases of section 14, a Settings "Media editor" screen, performance pass on long videos, docs and tech-debt notes, a final regression test card: Library viewer, player gestures (if merged), word captures with no dialog, video and audio recording, crop in capture, translation.

## 17. Definition of done

Every acceptance line passes on the owner's phone; CI green; no debug UI visible; the Build label matches the reported commit; docs/STATE.md, docs/ai/KNOWLEDGE.md and docs/work/media-editor-api-notes.md updated; the owner has typed "merge #<PR>".

## 18. Decisions already made (do not reopen)

Layout-based preview (no ExoPlayer effects, no CompositionPlayer); TextureView; speed and volume are global in version 1; timeline in source time; fixed centered playhead; non-overlapping ordered clips (so trims can restore cut footage); new copy by default; both crop styles in version 1 with ratio lock for Drag handles and best effort for Swipe; crop code copied into core/crop and the capture code left alone; Transformer export on the main thread inside the editor screen with the screen kept on (a foreground service for long exports is a later improvement).

