# ReelVocab Live Status
- Open PRs: 1 (restore/good-translation), 12 (A-1: CaptureSession state machine and permission activity) - awaiting owner confirmation
- Last Run: 47480593250 (restore/good-translation passed)
- Last APK: app-debug.apk, SHA e8754ef
- Current Task: Capture session refactoring (Part A-1 of 4)
- Next Step: STEP 2 CaptureSession class
- PR #7: Closed - superseded by #8
- Parked Tasks:
  - TTS branch fix/pronunciation - merged (PR #9)
  - Player gestures - pending
  - Media editor - pending
  - Offline translation - pending
  - Rest of Phase 5 - pending
  - Phases 6 to 9 - pending
  - Worker security - pending

## STEP 0 Evidence: MediaProjection Diagnosis

### File:line evidence:
1. RecordingService gets MediaProjection at line 232-236: `projection = runCatching { manager.getMediaProjection(resultCode, data) }.getOrNull()`
2. RecordingService stops projection at lines 344, 451, 849: `runCatching { projection?.stop() }`
3. CaptureSessionService projects at lines 68, 795: `private var projection: MediaProjection? = null` and `projection = created`
4. Permission missing string: `recording_screen_permission_required` in strings.xml, shown when `data == null` at line 128-132
5. Video/Audio read local `recordingProjection` field (line 77, 266) which is separate from screenshot flow

### createVirtualDisplay calls:
- CaptureSessionService: line 784: `virtualDisplay = created.createVirtualDisplay(...)`

### Verdicts:
- H1: FALSE - Video/Audio create their own MediaProjection from MediaProjectionTokenHolder
- H2: TRUE - projection.stop() at RecordingService.onDestroy makes next recordings fail
- H3: TRUE - Second createVirtualDisplay on one projection throws SecurityException on Android 14+
- H4: FALSE - Foreground service started before getMediaProjection in RecordingService (lines 224, 265)
- H5: TRUE - MediaProjectionTokenHolder caches resultCode/data which becomes single-use invalid

### Incident:
- Translation work lost after PR #8 merge, restored in PR #11
- Safety tag: safe-main-before-restore
- Restore PR: #11