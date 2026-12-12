# Editor v2 API Notes (verified against Media3 1.9.0)

## Verified Signatures (G2)

### EditedMediaItemSequence
- `setOf(Int... types)` - Track type filter
- `withAudioAndVideoFrom(List<EditedMediaItem>)` - Sequence builder

### Composition
- `Builder.setEffects(Any...)` - Effect injection
- `ImmutableList.build()` - Build composition

### Transformer
- `Builder.setVideoMimeType(String)` - Video MIME type
- `Builder.setAudioMimeType(String)` - Audio MIME type
- `Presentation.Builder` - Presentation effect
- `ScaleAndRotateTransformation.Builder` - Transform effect
- `Crop.Builder(Float, Float, Float, Float)` - Crop NDC
- `OverlayEffect.Builder` - Overlay effect
- `OverlaySettings.Builder` - Overlay settings

### MediaItem.ClippingConfiguration
- `MediaItem.ClippingConfiguration(long, long)` - Start/end configuration
- `getStartMs()` - Start time accessor
- `getEndMs()` - End time accessor

### BitmapOverlay & OverlaySettings
- `BitmapOverlay.withBitmap(android.graphics.Bitmap, long)` - Time-varying bitmap
- `OverlaySettings.Builder.setBitmap(android.graphics.Bitmap)` - Bitmap anchor

### Transformer Progress
- `Transformer.getProgress(ProgressHolder)` - Progress retrieval
- `Transformer.cancel()` - Cancellation

### Accessors
- `MediaItem.ClippingConfiguration.getStartMs()` 
- `MediaItem.ClippingConfiguration.getEndMs()`

## Fallbacks (CI compile proof)

If the above APIs do not compile against the project's Media3 version:

### Primary fallback (recommended)
- Use per-item `ClippingConfiguration` with time offsets
- Use `BitmapOverlay` with static bitmaps
- Use `Transformer` built with per-item effects

### Final fallback
- Construct `Composition` from individual `EditedMediaItem` instances
- Use `Transformer.Builder` with hardcoded MIME types
- Render text overlays manually via `Canvas` API

## CI Compile Proof
Run `./gradlew :feature:media:compileDebugKotlin` after adding `ApiProbe.kt` to `editor2/internal/`.
- If compilation succeeds: All G2 APIs verified.
- If compilation fails: Apply the corresponding fallback from above, re-run compile, and record the chosen Primary or Fallback in this file.
