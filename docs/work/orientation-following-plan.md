# Orientation-following video recording — plan (S10)

PLAN START

## Goal / requirement (owner's words)
The saved recording must faithfully represent what was on screen for the whole take.
- The starting orientation may be **portrait OR landscape**; the output must honor whichever it started in.
- Any orientation introduced **during** the recording must also be followed.
- Throughout the file, captured content must appear **upright** (letterbox/pillarbox where the aspect differs). The video must not freeze at the start orientation.

Non-goals (explicitly out of scope):
- True mid-file resolution/orientation change of a single MP4/H.264 track (SPS change or multi-segment stitch). Rejected: MediaCodec cannot change dimensions without reconfigure, and player support is poor.
- Changing word capture (CaptureSession), Smart/Guided panels, RecordingClock/timer, size (W4) logic, or audio behavior.

## Why it is frozen today (verified in code)
- `RecordingEngine.prepareVideo()` configures the H.264 encoder once at the start-screen size (`RecordingEngine.kt:182-199`).
- `startVideoCapture()` creates the MediaProjection VirtualDisplay once at that same fixed size and wires it straight into the encoder input Surface (`RecordingEngine.kt:204-227`).
- MP4 track dimensions are fixed for the life of the file, so the starting orientation is baked in.

## Chosen approach: fixed "max canvas" + GPU rotation/letterbox pass
- Keep ONE MediaCodec/ONE track (max compatibility).
- Insert an OpenGL (EGL + GLES2) stage between the MediaProjection VirtualDisplay and the encoder input Surface:
  `VirtualDisplay -> SurfaceTexture -> GL render -> encoder Surface`.
- On each frame, draw the captured texture rotated (0/90/180/270) and letterboxed into the fixed canvas so content is always upright.
- Rotation source:
  - `DisplayManager.DisplayListener.onDisplayChanged` -> read the default display's current rotation / real size.
  - Android 14+: also honor `MediaProjection.Callback.onCapturedContentResize(w, h)` (API 34+ only; guard the override).
- Trade-off: output resolution is the canvas (slightly larger than one orientation) and orientation changes show black bars. This is what mainstream recorders do and is far more robust than variable-resolution files.

## Canvas sizing
- Read the real size at start `R0` (rotation-aware; never cache across rotation).
- `longSide = max(R0.w, R0.h)`, `shortSide = min(R0.w, R0.h)`.
- Start with a neutral canvas that holds both orientations upright, with a configurable cap on the long side to bound file size (e.g., cap 1920 or 2400; finalize during diagnosis):
  - `chooseCanvas(startSize, capLongSide)` returns `(canvasW, canvasH)` (recommended: square `side x side`, `side = min(longSide, cap)`, even numbers).
- Each frame is scaled to fit the canvas preserving aspect, centered; bars fill the rest.
- `startSize` being portrait or landscape must yield the SAME canvas so a take that starts landscape looks the same as one that starts portrait.

## Diagnosis phase (verify, do not assume)
Before writing the transform math, confirm how the system presents rotated content through a fixed-size VirtualDisplay on the owner's Samsung device:
1. Add DiagLog lines: on `onDisplayChanged` (rotation + real size), on `onCapturedContentResize` (API 34+), and per-frame content size read from the SurfaceTexture.
2. Reproduce: start portrait, rotate to landscape mid-take, rotate back; and start landscape, rotate to portrait.
3. Answer with file:line + observed output:
   - H1: fixed VirtualDisplay presents rotated content scaled-but-upright (needs only rescale) vs.
   - H2: presents it rotated (needs 90/270 rotate) vs.
   - H3: presents it letterboxed in old orientation.
   - H4: SurfaceTexture buffer size actually changes on rotation.
4. Confirm the media3 `Transformer` crop post-process and `CropMaskOverlay` assumptions under this behavior (they assume fixed orientation).
Output: final rotation/letterbox matrix spec + canvas cap decision.

## Implementation steps (after diagnosis)
1. Pure math module (testable, no Android deps):
   - `chooseCanvas(startSize, capLongSide): IntSize`
   - `rotationDegrees(androidRotation): Int` (0/90/180/270)
   - `frameTransform(rotationDeg, contentSize, canvasSize): Transform` returning source-crop rect + destination rect in canvas, preserving aspect and upright content.
2. `VideoRotationRenderer` (new): EGL context + GLES2 program; OES texture from SurfaceTexture; draw per frame applying `frameTransform`; call `SurfaceTexture.updateTexImage`; use `SurfaceTexture.getTimestamp` as encoder PTS; `swapBuffers` to encoder surface on a dedicated thread.
3. `RecordingEngine`:
   - `prepareVideo()`: compute canvas via `chooseCanvas`, configure encoder at canvas size, create encoder Surface, build `VideoRotationRenderer` bound to it.
   - `startVideoCapture()`: create VirtualDisplay sized to the CANVAS (fixed), attach its Surface to the renderer's SurfaceTexture (not directly to the encoder).
   - Register `DisplayManager.DisplayListener`; update rotation on change. API 34+: override `onCapturedContentResize` to mark size dirty.
   - `pause()/resume()`: keep GL thread; on pause detach the VirtualDisplay surface as today, re-attach on resume; ensure PTS monotonic.
   - `releaseVideo()/releaseCropRenderer()`: tear down EGL/SurfaceTexture/VirtualDisplay cleanly.
4. Crop interaction policy (must decide, see below).
5. Bump `VERSION_CONFIG`; update `docs/STATE.md`.

## Crop interaction (the main risk)
- Crop rects are normalized to the screen and applied in a media3 `Transformer` post-process that assumes one fixed orientation; `CropMaskOverlay` uses start-screen coordinates.
- Phase 1 (this slice): when orientation-following is active, record the FULL canvas and DISABLE the crop mask / crop post-process for that take (or: only allow crop when the take stays in one orientation). This keeps the feature safe and shippable.
- Phase 2 (optional, later): make crop rotation-aware (map crop to the recording canvas; update mask + Transformer). Do not attempt in Phase 1.

## Tests
- JVM unit tests for the pure math:
  - `chooseCanvas` for 1080x2400, 2400x1080, square, with/without cap -> identical canvas regardless of start orientation.
  - `frameTransform` for rotation 0/90/180/270, portrait and landscape content into a square canvas -> upright, centered, correct aspect, bars only where needed.
  - Rotation toggling back and forth yields consistent transforms.
- Existing `CaptureSession` state-machine tests must stay green (unaffected).

## Risks / impact
- `RecordingEngine` video path: medium change (new GL stage).
- `RecordingService.stopRecording` crop/Transformer: gate off while orientation-following (Phase 1).
- `CropMaskOverlay` / `showMaskIfEnabled`: gate/disable during orientation-following takes.
- File size/bitrate scale with canvas area; cap the long side.
- Perf on low-end devices with a big canvas + GL; cap + test.
- Audio path and timestamps unchanged (ms preserved through GL via SurfaceTexture).
- Word capture, Smart/Guided, timer, W4 size logic: unaffected.

## Full-screen switching (owner clarification) — hard constraint & options
Owner wants each orientation to appear FULL-SCREEN in the output (portrait fills portrait edge-to-edge, landscape fills landscape edge-to-edge), i.e. the video should "become" the orientation the user switched to, not a small picture letterboxed inside the starting orientation.

Hard constraint (must be stated plainly): a single video frame is ONE rectangle with ONE resolution for the whole file. "Full portrait" and "full landscape" are different shapes, so they cannot both be full-screen inside one fixed-resolution track. `MediaMuxer` fixes a track's width/height when `addTrack()` is called; it cannot change mid-file. Therefore true full-screen switching requires the file's resolution to CHANGE mid-stream.

Options:
- A) Upright letterbox in a fixed canvas (current S10 plan). Content is always faithful and upright, but the non-current orientation is smaller (bars). Robust, player-safe. Does NOT meet "full-screen both".
- B) Segmented recording: finalize a clip at each orientation's full resolution, start a new encoder on rotation, then concatenate on save. Each clip is full-screen. To play as one file the container must tolerate a mid-file size change (H.264 SPS change / fragmented MP4 / WebM VP9 / TS). Android `MediaMuxer` MP4 cannot express this; concatenation must be custom (muxer writing new SPS) or via a media library. Extra save time; some galleries/players "jump" size, glitch, or refuse. Higher risk.
- C) Fixed canvas + crop-FILL the off orientation so it fills but loses edges (not faithful; crops content). Not recommended.

Recommendation:
- If "full-screen at BOTH orientations, seamless, one file" is mandatory -> Option B is the only route, scoped as a separate R&D slice, with explicit compatibility caveats and longer save time. Not a small change; requires custom segmented encode + stitching; may be rejected by some players.
- Otherwise keep Option A (upright letterbox); choose canvas = square of the long side so each orientation fills at least one dimension fully (less "tiny" than a portrait-only canvas).

## "Flash full-screen then revert" observation
Owner saw the other orientation briefly fill the screen during rotation, then snap back to the
starting orientation. Verified in code: there is NO resize logic in the recording path
(`grep` finds no `virtualDisplay.resize` / `onConfigurationChanged` in capture recording). The
VirtualDisplay is created once with `VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR` at a fixed size
(`RecordingEngine.kt:204-227`). The "flash" is a system-compositor transient during rotation,
not a fixable in-app bug, and it cannot be held to make full-screen switching persistent within a
fixed-resolution file.

Decision (engineering call): Do NOT implement variable-resolution single-file switching.
- Reliably producing "full portrait then full landscape" in ONE seamless video needs the file's
  resolution to change mid-stream. Android's standard sink (MediaCodec + MediaMuxer/MP4) fixes a
  track's dimensions at addTrack and cannot change them; doing it properly needs a native
  stitching/remux library (ffmpeg/mp4parser) plus a player that tolerates mid-file size changes.
  That is a large, risky dependency and would jeopardize the now-stable recording, with no
  guarantee the Samsung gallery plays it smoothly.
- The only native-only way to get full-screen in EACH orientation is segmented recording: finalize
  a full-size clip at each orientation and start a new one on rotation -> each clip is full-screen
  but it is multiple files/parts (or a playlist), not one seamless file.
- Fixed-canvas letterbox (Option A) is the reliable ceiling, but it does NOT meet "full-screen in
  both" because one fixed aspect always bars the other when played on the phone.

Recommendation: keep the current upright behavior (no sideways content). If full-screen-per-
orientation is required, scope a separate R&D slice using a native remux/stitch library (B), or a
segmented "one recording, multiple full-size parts" UX. S10 full-screen-as-single-file: not
feasible with standard Android APIs; not recommended in this slice.

## Test card (phone, after implementation)
1. Build label verified in Settings.
2. Start recording in PORTRAIT, rotate to LANDSCAPE and back during the take -> saved video shows content upright the whole time (bars where aspect differs).
3. Start recording in LANDSCAPE, rotate to PORTRAIT and back -> same.
4. Start landscape and never rotate -> no sideways content.
5. Audio/video still start first-try; audio still captured.

PLAN END
