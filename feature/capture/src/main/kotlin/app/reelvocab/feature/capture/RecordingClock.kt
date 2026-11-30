package app.reelvocab.feature.capture

import android.os.SystemClock
import android.util.Log

/**
 * Centralized clock for tracking recording elapsed time.
 * Properly handles pause/resume cycles to ensure accurate timing.
 */
class RecordingClock {
    private var accumulatedMs = 0L
    private var segmentStart = 0L
    var running = false
        private set

    fun start() {
        accumulatedMs = 0L
        segmentStart = SystemClock.elapsedRealtime()
        running = true
    }

    fun pause() {
        if (running) {
            accumulatedMs += SystemClock.elapsedRealtime() - segmentStart
            running = false
            Log.d("RecordingClock", "paused value=${elapsedMs()}")
        }
    }

    fun resume() {
        if (!running) {
            segmentStart = SystemClock.elapsedRealtime()
            running = true
            Log.d("RecordingClock", "resumed value=${elapsedMs()}")
        }
    }

    fun elapsedMs(): Long {
        return accumulatedMs + if (running) {
            SystemClock.elapsedRealtime() - segmentStart
        } else {
            0L
        }
    }
}