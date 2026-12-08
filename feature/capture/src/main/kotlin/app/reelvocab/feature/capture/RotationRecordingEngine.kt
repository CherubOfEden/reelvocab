package app.reelvocab.feature.capture

import android.content.Context
import android.graphics.RectF
import android.media.projection.MediaProjection
import app.reelvocab.core.common.DiagLog
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * Records a video in one or more segment files, rolling over to a new segment
 * whenever the screen orientation changes (unless a crop is active, which is
 * tied to a single shape). At [stop] the segments are joined into [outputFile].
 *
 * This keeps the proven [MediaRecordingEngine] untouched and isolates the
 * rotation/fragmentation strategy. For non-video recordings, or while a crop
 * is active, this behaves like a single segment.
 */
class RotationRecordingEngine(
    private val context: Context,
    private val kind: RecordingKind,
    private val projection: MediaProjection?,
    private val requestedAudioSource: AudioSourceMode,
    private val outputFile: File,
    private val crop: RectF?,
    private val listener: RecordingListener,
) {
    private val dir = outputFile.parentFile ?: context.filesDir
    private val segments = mutableListOf<File>()
    private val rolloverExecutor = Executors.newSingleThreadExecutor()
    private val lock = Any()

    @Volatile private var current: MediaRecordingEngine? = null
    @Volatile private var started = false
    @Volatile private var paused = false
    @Volatile private var stopping = false

    private val cropActive: Boolean = crop != null &&
        (crop.left > 0f || crop.top > 0f || crop.right < 1f || crop.bottom < 1f)

    val activeAudioSource: AudioSourceMode
        get() = current?.activeAudioSource ?: requestedAudioSource

    fun start() {
        synchronized(lock) {
            if (started) return
            started = true
        }
        if (!startSegment()) {
            stopping = true
            return
        }
        if (kind == RecordingKind.Video && projection != null && !cropActive) {
            RotationManager.start(context) { _, _ -> onRotation() }
        }
    }

    private fun startSegment(): Boolean {
        val segmentFile = File(dir, "segment_${System.currentTimeMillis()}_${segments.size}.mp4")
        val engine = MediaRecordingEngine(
            context = context,
            kind = kind,
            projection = projection,
            requestedAudioSource = requestedAudioSource,
            outputFile = segmentFile,
            crop = null,
            listener = listener,
        )
        return try {
            engine.start()
            synchronized(lock) {
                current = engine
                segments.add(segmentFile)
            }
            true
        } catch (error: Throwable) {
            listener.onError(error)
            false
        }
    }

    private fun onRotation() {
        if (stopping || paused || kind != RecordingKind.Video || cropActive) return
        rolloverExecutor.execute {
            if (stopping || paused) return@execute
            val engine = synchronized(lock) { current } ?: return@execute
            DiagLog.log("ROTATION rollover: closing segment, starting new")
            synchronized(lock) { current = null }
            runCatching { engine.stop() }
            if (stopping) return@execute
            if (!startSegment()) {
                DiagLog.log("ROTATION rollover: failed to start new segment")
            } else if (paused) {
                synchronized(lock) { current }?.pause()
            }
        }
    }

    fun pause() {
        paused = true
        synchronized(lock) { current }?.pause()
    }

    fun resume() {
        paused = false
        synchronized(lock) { current }?.resume()
    }

    fun isPaused(): Boolean = paused

    fun stop(): Boolean {
        synchronized(lock) {
            if (stopping) return false
            stopping = true
        }
        RotationManager.stop()
        rolloverExecutor.shutdown()
        runCatching { rolloverExecutor.awaitTermination(20, TimeUnit.SECONDS) }
        val engine = synchronized(lock) {
            val e = current
            current = null
            e
        }
        runCatching { engine?.stop() }

        val files = synchronized(lock) { segments.toList() }
        if (files.isEmpty()) return false
        if (files.size == 1) {
            val only = files.first()
            val ok = copyTo(only, outputFile)
            if (ok && only.absolutePath != outputFile.absolutePath) {
                runCatching { only.delete() }
            }
            return ok
        }
        val ok = SegmentJoiner.join(context, files, outputFile)
        if (!ok) {
            DiagLog.log("ROTATION join failed; segments kept in ${dir.absolutePath}")
        }
        return ok
    }

    private fun copyTo(source: File, target: File): Boolean = runCatching {
        if (source.absolutePath != target.absolutePath) {
            source.copyTo(target, overwrite = true)
        }
        target.exists() && target.length() > 0L
    }.getOrDefault(false)
}
