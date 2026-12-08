package app.reelvocab.feature.capture

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Handler
import android.os.HandlerThread
import androidx.media3.common.MediaItem
import androidx.media3.effect.Presentation
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer
import app.reelvocab.core.common.DiagLog
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Joins rotation segments into a single video. Segments of the minority
 * orientation are scaled to the majority orientation's size with black bars
 * (letterbox/pillarbox) using Media3 [Presentation].
 */
internal object SegmentJoiner {
    private const val JOIN_TIMEOUT_MIN = 10L

    private data class SegInfo(val file: File, val width: Int, val height: Int, val durationMs: Long)

    @Suppress("UnstableApiUsage", "UnsafeOptInUsageError")
    fun join(context: Context, segments: List<File>, outputFile: File): Boolean {
        val valid = segments.filter { it.exists() && it.length() > 0L }
        if (valid.isEmpty()) return false
        if (valid.size == 1) {
            return copySingle(valid.first(), outputFile)
        }

        val infos = valid.mapNotNull { readInfo(it) }
        if (infos.size < 2) {
            return copySingle(valid.first(), outputFile)
        }

        val target = chooseTargetSize(infos)
        DiagLog.log("JOIN ${infos.size} segments target=${target.first}x${target.second}")

        val items = infos.map { info ->
            val mediaItem = MediaItem.Builder().setUri(Uri.fromFile(info.file)).build()
            val presentation = Presentation.createForWidthAndHeight(
                target.first,
                target.second,
                Presentation.LAYOUT_SCALE_TO_FIT,
            )
            EditedMediaItem.Builder(mediaItem)
                .setEffects(Effects(emptyList(), listOf(presentation)))
                .build()
        }

        val joined = runTransformer(context, items, outputFile)
        if (joined) return true
        DiagLog.log("JOIN failed; leaving segments on disk, copying first")
        return copySingle(valid.first(), outputFile)
    }

    @Suppress("UnstableApiUsage", "UnsafeOptInUsageError")
    private fun runTransformer(
        context: Context,
        items: List<EditedMediaItem>,
        outputFile: File,
    ): Boolean {
        val sequence = EditedMediaItemSequence.withAudioAndVideoFrom(items)
        val composition = Composition.Builder(listOf(sequence)).build()

        val thread = HandlerThread("rv-join").apply { start() }
        val handler = Handler(thread.looper)
        val latch = CountDownLatch(1)
        val success = AtomicBoolean(false)

        handler.post {
            try {
                val transformer = Transformer.Builder(context)
                    .addListener(object : Transformer.Listener {
                        override fun onCompleted(
                            composition: Composition,
                            exportResult: ExportResult,
                        ) {
                            success.set(true)
                            latch.countDown()
                        }

                        override fun onError(
                            composition: Composition,
                            exportResult: ExportResult,
                            exportException: ExportException,
                        ) {
                            DiagLog.log("JOIN error: ${exportException.message}")
                            latch.countDown()
                        }
                    })
                    .build()
                transformer.start(composition, outputFile.absolutePath)
            } catch (error: Throwable) {
                DiagLog.log("JOIN start failed: ${error.message}")
                latch.countDown()
            }
        }

        val finished = runCatching { latch.await(JOIN_TIMEOUT_MIN, TimeUnit.MINUTES) }
            .getOrDefault(false)
        thread.quitSafely()
        return finished && success.get() && outputFile.exists() && outputFile.length() > 0L
    }

    private fun copySingle(source: File, outputFile: File): Boolean {
        return runCatching {
            if (source.absolutePath == outputFile.absolutePath) {
                outputFile.exists() && outputFile.length() > 0L
            } else {
                source.copyTo(outputFile, overwrite = true)
                outputFile.length() > 0L
            }
        }.getOrDefault(false)
    }

    private fun readInfo(file: File): SegInfo? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(file.absolutePath)
            val width = retriever.extractMetadata(
                MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH,
            )?.toIntOrNull() ?: 0
            val height = retriever.extractMetadata(
                MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT,
            )?.toIntOrNull() ?: 0
            val duration = retriever.extractMetadata(
                MediaMetadataRetriever.METADATA_KEY_DURATION,
            )?.toLongOrNull() ?: 0L
            if (width <= 0 || height <= 0) return null
            SegInfo(file, width, height, duration)
        } catch (error: Exception) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun chooseTargetSize(infos: List<SegInfo>): Pair<Int, Int> {
        var portraitMs = 0L
        var landscapeMs = 0L
        for (info in infos) {
            if (info.height >= info.width) portraitMs += info.durationMs else landscapeMs += info.durationMs
        }
        val firstPortrait = infos.first().height >= infos.first().width
        val choosePortrait = when {
            portraitMs > landscapeMs -> true
            landscapeMs > portraitMs -> false
            else -> firstPortrait
        }
        var bestWidth = 0
        var bestHeight = 0
        for (info in infos) {
            val isPortrait = info.height >= info.width
            if (isPortrait == choosePortrait && info.width * info.height > bestWidth * bestHeight) {
                bestWidth = info.width
                bestHeight = info.height
            }
        }
        if (bestWidth <= 0 || bestHeight <= 0) {
            bestWidth = infos.first().width
            bestHeight = infos.first().height
        }
        return (bestWidth / 2 * 2) to (bestHeight / 2 * 2)
    }
}
