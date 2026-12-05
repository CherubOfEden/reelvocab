package app.reelvocab.feature.capture.session

import android.app.Activity
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import android.media.projection.MediaProjectionConfig
import androidx.activity.result.contract.ActivityResultContracts

class CapturePermissionActivity : Activity() {
    private val launcher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == RESULT_OK && result.data != null) {
            CapturePermissionResultHolder.deliver(result.resultCode, result.data!!)
        } else {
            CapturePermissionResultHolder.deliver(RESULT_CANCELED, null)
        }
        finish()
        overridePendingTransition(0, 0)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val manager = getSystemService(MediaProjectionManager::class.java)
        val intent = if (Build.VERSION.SDK_INT >= 34) {
            manager.createScreenCaptureIntent(MediaProjectionConfig.createConfigForDefaultDisplay())
        } else {
            manager.createScreenCaptureIntent()
        }
        launcher.launch(intent)
    }
}

object CapturePermissionResultHolder {
    private var callback: ((Int, Intent?) -> Unit)? = null
    fun setCallback(cb: (Int, Intent?) -> Unit) { callback = cb }
    fun deliver(resultCode: Int, data: Intent?) {
        callback?.invoke(resultCode, data)
        callback = null
    }
}
