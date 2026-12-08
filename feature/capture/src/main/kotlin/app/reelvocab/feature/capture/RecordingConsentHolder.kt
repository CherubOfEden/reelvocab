package app.reelvocab.feature.capture

import android.content.Intent

/**
 * Hands the screen-capture consent (resultCode + data) from CaptureActivity to
 * RecordingService through a process-global static instead of an Intent extra.
 *
 * Passing the consent Intent as an extra across a startForegroundService() boundary
 * routes it through the system server; the MediaProjection binder inside it does not
 * survive, so RecordingService.manager.getMediaProjection(resultCode, data) returns null.
 * CaptureSessionService already hands consent this way (MediaProjectionTokenHolder) and
 * its getMediaProjection() works, so mirror that for recordings.
 */
object RecordingConsentHolder {
    @Volatile
    private var resultCode: Int = 0

    @Volatile
    private var data: Intent? = null

    @Synchronized
    fun set(code: Int, intent: Intent) {
        resultCode = code
        data = intent
    }

    @Synchronized
    fun take(): Pair<Int, Intent>? {
        val intent = data
        val code = resultCode
        data = null
        resultCode = 0
        return if (intent != null) code to intent else null
    }

    @Synchronized
    fun has(): Boolean = data != null

    @Synchronized
    fun clear() {
        data = null
        resultCode = 0
    }
}
