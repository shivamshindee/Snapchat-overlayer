package com.example.capture

import android.app.Activity
import android.content.Context
import android.media.projection.MediaProjectionManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import com.example.overlay.OverlayStateBus

/**
 * Lightweight translucent Activity launched when the user taps Capture on the floating HUD
 * before MediaProjection consent has been granted. Requests explicit system consent and starts
 * ScreenCaptureService to capture immediately.
 */
class CaptureConsentActivity : ComponentActivity() {

  private val projectionLauncher =
    registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
      val data = result.data
      if (result.resultCode == Activity.RESULT_OK && data != null) {
        ScreenCaptureService.startWithConsent(
          context = applicationContext,
          resultCode = result.resultCode,
          data = data,
          captureImmediately = true,
        )
      } else {
        OverlayStateBus.notifyCaptureError("Screen capture consent cancelled.")
      }
      finish()
    }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    val manager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
    projectionLauncher.launch(manager.createScreenCaptureIntent())
  }
}
