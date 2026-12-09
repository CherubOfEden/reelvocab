package app.reelvocab.feature.capture.session

import android.content.Intent
import android.media.projection.MediaProjectionConfig
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.result.ActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import app.reelvocab.feature.capture.CaptureLaunch

class CapturePermissionActivity : ComponentActivity() {
    companion object {
        fun requestPermission(context: android.content.Context) {
            val intent = android.content.Intent(context, CapturePermissionActivity::class.java)
            intent.addFlags(CaptureLaunch.intentFlags)
            CaptureLaunch.logLaunch("CapturePermissionActivity", context)
            context.startActivity(intent)
        }
    }
    private val launcher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result: ActivityResult ->
        val resultCode = result.resultCode
        val data: Intent? = result.data
        if (resultCode == RESULT_OK && data != null) {
            CapturePermissionResultHolder.deliver(resultCode, data)
        } else {
            CapturePermissionResultHolder.deliver(RESULT_CANCELED, null)
        }
        finish()
        overridePendingTransition(0, 0)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val manager = getSystemService(android.media.projection.MediaProjectionManager::class.java)
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            manager.createScreenCaptureIntent(MediaProjectionConfig.createConfigForDefaultDisplay())
        } else {
            manager.createScreenCaptureIntent()
        }
        launcher.launch(intent)
    }
}

object CapturePermissionResultHolder {
    private var callback: ((Int, Intent?) -> Unit)? = null
    fun setCallback(cb: (Int, Intent?) -> Unit) {
        callback = cb
    }
    fun deliver(resultCode: Int, data: Intent?) {
        android.util.Log.d("CapturePermissionActivity", "deliver($resultCode)")
        if (resultCode == android.app.Activity.RESULT_OK && data != null) {
            // Store the token so future captures can use it without asking again
            app.reelvocab.feature.capture.MediaProjectionTokenHolder.set(resultCode, data)
        } else {
            app.reelvocab.feature.capture.MediaProjectionTokenHolder.clear()
        }
        callback?.invoke(resultCode, data)
        callback = null
    }
}