package com.hanan_bhatti.cobalt

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import com.hanan_bhatti.cobalt.util.MediaProjectionCache

class CapturePermissionActivity : ComponentActivity() {

    companion object {
        const val EXTRA_MODE = "extra_mode"
        const val EXTRA_REQUIRE_MIC = "extra_require_mic"
        const val MODE_AUDIO = "audio"
        const val MODE_SCREENSHOT = "screenshot"
        const val MODE_SCREEN_RECORD = "screen_record"

        const val ACTION_AUDIO_GRANTED = "com.hanan_bhatti.cobalt.CAPTURE_AUDIO_GRANTED"
        const val ACTION_PROJECTION_GRANTED = "com.hanan_bhatti.cobalt.CAPTURE_PROJECTION_GRANTED"
    }

    private var mode: String = MODE_AUDIO
    private var requireMic: Boolean = false

    private val audioPermLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (mode == MODE_AUDIO) {
            if (granted) {
                sendBroadcast(Intent(ACTION_AUDIO_GRANTED).setPackage(packageName))
            }
            finish()
        } else {
            launchProjectionOrFinish()
        }
    }

    private val projectionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK && result.data != null) {
            MediaProjectionCache.resultCode = result.resultCode
            MediaProjectionCache.resultData = result.data
            sendBroadcast(
                Intent(ACTION_PROJECTION_GRANTED)
                    .setPackage(packageName)
                    .putExtra(EXTRA_MODE, mode)
            )
        }
        finish()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        mode = intent.getStringExtra(EXTRA_MODE) ?: MODE_AUDIO
        requireMic = intent.getBooleanExtra(EXTRA_REQUIRE_MIC, false)

        if (mode == MODE_AUDIO) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            if (granted) {
                sendBroadcast(Intent(ACTION_AUDIO_GRANTED).setPackage(packageName))
                finish()
            } else {
                audioPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        } else if (mode == MODE_SCREEN_RECORD && requireMic) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            if (granted) {
                launchProjectionOrFinish()
            } else {
                audioPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        } else {
            launchProjectionOrFinish()
        }
    }

    private fun launchProjectionOrFinish() {
        if (MediaProjectionCache.resultData != null && MediaProjectionCache.resultCode == Activity.RESULT_OK) {
            sendBroadcast(
                Intent(ACTION_PROJECTION_GRANTED)
                    .setPackage(packageName)
                    .putExtra(EXTRA_MODE, mode)
            )
            finish()
        } else {
            val mpm = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            val captureIntent = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                val config = android.media.projection.MediaProjectionConfig.createConfigForDefaultDisplay()
                mpm.createScreenCaptureIntent(config)
            } else {
                mpm.createScreenCaptureIntent()
            }
            projectionLauncher.launch(captureIntent)
        }
    }
}
