package app.reelvocab.feature.capture

import android.media.projection.MediaProjection

/**
 * Hands a freshly created [MediaProjection] from the component that received the
 * screen-capture consent (CaptureActivity) to RecordingService.
 *
 * A MediaProjection must be created where the consent result is delivered. Passing
 * the raw consent Intent across a startForegroundService() boundary can yield a
 * MediaProjection whose binder is not usable (getMediaProjection returns null). The
 * live MediaProjection object, however, is a normal in-process object and can be
 * handed over through a singleton because both sides run in the same app process.
 */
object RecordingProjectionHolder {
    @Volatile
    private var projection: MediaProjection? = null

    @Synchronized
    fun set(value: MediaProjection?) {
        // Stop and drop any stale projection before replacing it.
        runCatching { projection?.stop() }
        projection = value
    }

    @Synchronized
    fun take(): MediaProjection? {
        val current = projection
        projection = null
        return current
    }

    @Synchronized
    fun has(): Boolean = projection != null

    @Synchronized
    fun clear() {
        projection = null
    }
}
