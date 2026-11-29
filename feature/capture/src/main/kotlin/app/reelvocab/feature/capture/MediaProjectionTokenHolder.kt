package app.reelvocab.feature.capture

import android.content.Intent

object MediaProjectionTokenHolder {
    var resultCode: Int = 0
    var data: Intent? = null

    fun set(code: Int, intent: Intent?) {
        resultCode = code
        data = intent
    }

    fun hasToken(): Boolean = data != null
}
