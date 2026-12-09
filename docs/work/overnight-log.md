# Overnight Log

# W1b - Capture Resize Fix
## Status: DONE
- Commit: f856218 -> 2f23070
- Run: 47606064966 (success)

## Sub-steps completed:
1. Changed resizeVirtualDisplay() to use vd.resize() + vd.setSurface() instead of releasing and recreating VirtualDisplay
2. Added findContentBounds() pure function to detect letterboxed frames
3. Updated grabFrame() DiagLog to include content bounds and LETTERBOXED flag
4. Added unit tests for findContentBounds() and createVirtualDisplay call count verification

## Decisions:
- Used resize() + setSurface() API which is available on VirtualDisplay to avoid SecurityException on Android 14+
- setSurface() replaces the ImageReader's surface without needing to recreate the VirtualDisplay

## Notes:
- The resize may fail (catch Exception), in which case the old size is kept
- Letterbox detection uses 8% threshold for bar detection on both opposite sides

---

# W2b - Orientation Lock Fix  
## Status: DONE
- Commit: f856218
- Run: 47602787796 (success)

## Changes:
- Added android:screenOrientation="locked" to CaptureActivity and SmartCaptureActivity
- Added android:configChanges to handle orientation without recreation

## Notes:
- CapturePermissionActivity intentionally left without locked orientation per plan

