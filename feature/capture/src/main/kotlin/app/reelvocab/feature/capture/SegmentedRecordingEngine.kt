package app.reelvocab.feature.capture

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.RectF
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.MediaRecorder
import android.media.projection.MediaProjection
import android.os.Build
import android.view.Surface
import androidx.core.content.ContextCompat
import java.io.File
import java.io.IOException

class SegmentedRecordingEngine(
    private val context: Context,
    private val projection: MediaProjection?,
    private val requestedAudioSource: AudioSourceMode,
    private val crop: RectF?,
    private val outputDir: File,
    private val listener: RecordingListener,
) {
    private val segments = mutableListOf<File>()
    private var currentRecorder: MediaRecorder? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var surface: Surface? = null
    private var started = false
    private var paused = false
    private var segmentIndex = 0

    val segmentFiles: List<File> get() = segments

    fun start(): Boolean {
        if (started) return false
        started = true
        return startNewSegment()
    }

    private fun startNewSegment(): Boolean {
        try {
            val file = File(outputDir, "segment_${System.currentTimeMillis()}_$segmentIndex.mp4")
            segmentIndex++

            val recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }

            var hasMic = false
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                if (requestedAudioSource != AudioSourceMode.Internal) {
                    recorder.setAudioSource(MediaRecorder.AudioSource.MIC)
                    hasMic = true
                }
            }

            if (projection != null) {
                recorder.setVideoSource(MediaRecorder.VideoSource.SURFACE)
            }

            if (hasMic) {
                recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                recorder.setAudioEncodingBitRate(128_000)
                recorder.setAudioSamplingRate(44_100)
            } else {
                recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            }

            if (projection != null) {
                recorder.setVideoEncoder(MediaRecorder.VideoEncoder.H264)
                recorder.setVideoEncodingBitRate(6_000_000)
                recorder.setVideoFrameRate(30)
                val metrics = context.resources.displayMetrics
                val width = ((metrics.widthPixels / 16) * 16).coerceAtLeast(16)
                val height = ((metrics.heightPixels / 16) * 16).coerceAtLeast(16)
                recorder.setVideoSize(width, height)
            }

            recorder.setOutputFile(file.absolutePath)
            recorder.prepare()
            
            val surf = recorder.surface
            surface = surf
            currentRecorder = recorder
            recorder.start()

            if (projection != null && virtualDisplay == null) {
                val metrics = context.resources.displayMetrics
                val width = ((metrics.widthPixels / 16) * 16).coerceAtLeast(16)
                val height = ((metrics.heightPixels / 16) * 16).coerceAtLeast(16)
                virtualDisplay = projection.createVirtualDisplay(
                    "reelvocab-segment",
                    width,
                    height,
                    metrics.densityDpi,
                    DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                    surf,
                    null,
                    null,
                )
            } else if (virtualDisplay != null) {
                virtualDisplay?.surface = surf
            }

            segments.add(file)
            return true
        } catch (e: Exception) {
            listener.onError(e)
            return false
        }
    }

    fun pause() {
        if (!started || paused) return
        paused = true
        stopCurrentRecorder(dropSegment = false)
    }

    fun resume(): Boolean {
        if (!started || !paused) return false
        paused = false
        return startNewSegment()
    }

    fun stop(): Boolean {
        if (!started) return false
        started = false
        stopCurrentRecorder(dropSegment = true)
        virtualDisplay?.release()
        virtualDisplay = null
        return true
    }

    private fun stopCurrentRecorder(dropSegment: Boolean) {
        val rec = currentRecorder ?: return
        currentRecorder = null
        try {
            rec.stop()
            rec.release()
        } catch (e: Exception) {
            // Segment might be too short or failed
            if (dropSegment && segments.isNotEmpty()) {
                runCatching { segments.last().delete() }
                if (segments.isNotEmpty()) segments.removeAt(segments.size - 1)
            }
        }
    }

    fun isPaused(): Boolean = paused
}
