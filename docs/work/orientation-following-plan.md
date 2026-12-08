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

## Test card (phone, after implementation)
1. Build label verified in Settings.
2. Start recording in PORTRAIT, rotate to LANDSCAPE and back during the take -> saved video shows content upright the whole time (bars where aspect differs).
3. Start recording in LANDSCAPE, rotate to PORTRAIT and back -> same.
4. Start landscape and never rotate -> no sideways content.
5. Audio/video still start first-try; audio still captured.

PLAN END
