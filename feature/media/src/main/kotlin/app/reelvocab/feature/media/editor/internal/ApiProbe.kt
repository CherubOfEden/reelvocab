package app.reelvocab.feature.media.editor.internal

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.format.MimeTypes
import androidx.media3.common.mediaedit.MediaItem as EditedMediaItem
import androidx.media3.common.mediaedit.MediaItem.ClippingConfiguration.Builder as ClippingConfigurationBuilder
import androidx.media3.common.mediaedit.MediaItemSequence as EditedMediaItemSequence
import androidx.media3.common.mediaedit.Setter.Volume
import androidx.media3.common.mediaedit.SpeedProvider
import androidx.media3.common.mediaedit.setSpeed
import androidx.media3.common.mediaedit.setVolume
import androidx.media3.common.mediaedit.withRemoveAudio
import androidx.media3.transformer.Transformer
import androidx.media3.transformer.ProgressHolder
import androidx.media3.ui.FrameExtractor

internal object ApiProbe {

    fun probeMediaItemClip(): EditedMediaItem {
        val item = MediaItem.Builder()
            .setUri(android.net.Uri.parse("android.resource://app.reelvocab/raw/test"))
            .setClippingConfiguration(
                ClippingConfigurationBuilder()
                    .setStartPositionMs(0L)
                    .setEndPositionMs(10000L)
                    .build()
            )
            .build()
        return EditedMediaItem.Builder(item).build()
    }

    fun probeThumbnails(context: Context, mediaItem: MediaItem): FrameExtractor {
        return FrameExtractor.Builder(context, mediaItem).build()
    }

    fun probeThumbnailFrame(frameExtractor: FrameExtractor, positionMs: Long): Bitmap {
        return frameExtractor.getFrame(positionMs).await()
    }

    fun probeRotate(): Object {
        return androidx.media3.transformer.ScaleAndRotateTransformation.Builder()
            .setRotationDegrees(90)
            .build()
    }

    fun probeCrop(): Object {
        return androidx.media3.common.mediaedit.Crop(0f, 1f, 0f, 1f)
    }

    fun probeOutputSize(): Object {
        return androidx.media3.transformer.Presentation.createForHeight(1080)
    }

    fun probeSpeed(): EditedMediaItem {
        val provider = object : SpeedProvider {
            override fun getSpeed(positionMs: Long): Float = 1.5f
            override fun nextChangePositionMs(): Long = androidx.media3.common.C.TIME_UNSET
        }
        val item = MediaItem.Builder()
            .setUri(android.net.Uri.parse("android.resource://app.reelvocab/raw/test"))
            .setSpeed(provider)
            .build()
        return EditedMediaItem.Builder(item).build()
    }

    fun probeMute(): EditedMediaItem {
        val item = MediaItem.Builder()
            .setUri(android.net.Uri.parse("android.resource://app.reelvocab/raw/test"))
            .apply { setRemoveAudio(true) }
            .build()
        return EditedMediaItem.Builder(item).build()
    }

    fun probeVolume(): EditedMediaItem {
        val item = MediaItem.Builder()
            .setUri(android.net.Uri.parse("android.resource://app.reelvocab/raw/test"))
            .apply { setVolume(Volume(0.7f)) }
            .build()
        return EditedMediaItem.Builder(item).build()
    }

    fun probeAudioOnlyExport(): EditedMediaItemSequence {
        val item = EditedMediaItem.Builder()
            .setUri(android.net.Uri.parse("android.resource://app.reelvocab/raw/test"))
            .build()
        return EditedMediaItemSequence.withAudioFrom(setOf(item))
    }

    fun probeProgressAndCancel(transformer: Transformer) {
        val progressHolder = ProgressHolder()
        transformer.getProgress(progressHolder)
        transformer.cancel()
    }

    fun probeListener() {
        throw UnsupportedOperationException("Listener probe only, not executed at runtime")
    }
}