# Crop Tasks Checklist (branch feature/swipe-crop, PR #4)

1. [DONE] The engine records the FULL screen at native size, with no crop, scale or VirtualDisplay-resize tricks. (Proof: RecordingEngine.kt: constructor params)
2. [DONE] Crop persistence: activeCrop is stored when recording starts, survives pause/resume, and is cleared only after Stop finishes saving or on Cancel. (Proof: RecordingService.kt: stopRecording())
3. [DONE] Media3 Transformer Crop is applied once to the merged final MP4 at Stop, only when activeCrop is not the full rectangle. Conversion from normalized top-left 0..1 to the effect's -1..1 coordinates (origin at the center): left = 2*n.left-1, right = 2*n.right-1, top = 1-2*n.top, bottom = 1-2*n.bottom. Even width and height, no scaling. If cropping fails, save the full video and toast "Crop failed, saved full video". (Proof: RecordingService.kt: stopRecording())
4. [TODO] Debug-only toast after saving: "crop=[l,t,r,b] expected=WxH saved=WxH", using MediaMetadataRetriever on the saved file. (Proof: )
5. [TODO] Drag handles' initial rectangle is inset by the status bar, navigation bar, display cutout and bottom gesture inset plus 16dp. The user can still drag anywhere. Add a "Full" button next to Cancel and OK. Swipe mode is unchanged. (Proof: )
6. [TODO] Final APK downloaded to ~/storage/downloads/reelvocab-crop12 with run number and ls -la shown. (Proof: )