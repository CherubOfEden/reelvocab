package app.reelvocab.feature.capture

import android.content.Intent

object MediaProjectionTokenHolder {
    @Volatile
    var resultCode: Int = 0

    @Volatile
    var data: Intent? = null

    @Synchronized
    fun set(code: Int, intent: Intent?) {
        resultCode = code
        data = intent
    }

    @Synchronized
    fun hasToken(): Boolean = data != null

    @Synchronized
    fun clear() {
        resultCode = 0
        data = null
    }
}

