package com.example.capture

import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.Image
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.DisplayMetrics
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.overlay.OverlayStateBus
import kotlin.math.max
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Foreground service (`mediaProjection`) that holds user-consented screen capture capability
 * and renders composite images combining the underlying screen (e.g., Snapchat camera view)
 * with the positioned, scaled, rotated, and alpha-blended overlay image.
 */
class ScreenCaptureService : Service() {

  private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

  private lateinit var projectionManager: MediaProjectionManager
  private lateinit var windowManager: WindowManager
  private lateinit var notificationManager: NotificationManager

  private var mediaProjection: MediaProjection? = null
  private var virtualDisplay: VirtualDisplay? = null
  private var imageReader: ImageReader? = null

  private var captureWidth = 1080
  private var captureHeight = 1920
  private var captureDensityDpi = DisplayMetrics.DENSITY_DEFAULT

  private var triggerJob: Job? = null
  private var isCapturing = false

  private val projectionCallback =
    object : MediaProjection.Callback() {
      override fun onStop() {
        cleanupProjection()
        stopSelf()
      }

      override fun onCapturedContentResize(width: Int, height: Int) {
        if (width > 0 && height > 0 && (width != captureWidth || height != captureHeight)) {
          resizeVirtualDisplay(width, height)
        }
      }
    }

  override fun onCreate() {
    super.onCreate()
    OverlayStateBus.ensureInitialized(this)
    projectionManager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
    windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
    notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    createNotificationChannel()
  }

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    when (intent?.action) {
      ACTION_STOP -> {
        cleanupProjection()
        stopSelf()
        return START_NOT_STICKY
      }
      ACTION_INIT_PROJECTION -> {
        val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, Activity.RESULT_CANCELED)
        val resultData =
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(EXTRA_RESULT_DATA, Intent::class.java)
          } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(EXTRA_RESULT_DATA)
          }
        val captureImmediately = intent.getBooleanExtra(EXTRA_CAPTURE_IMMEDIATELY, false)

        if (resultCode != Activity.RESULT_OK || resultData == null) {
          OverlayStateBus.notifyCaptureError("Screen capture permission was not granted.")
          stopSelf()
          return START_NOT_STICKY
        }

        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
          startForeground(
            NOTIFICATION_ID,
            notification,
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION,
          )
        } else {
          startForeground(NOTIFICATION_ID, notification)
        }

        setupProjection(resultCode, resultData)
        listenForCaptureTriggers()

        if (captureImmediately) {
          serviceScope.launch {
            delay(250)
            performCompositeCapture()
          }
        }
      }
    }
    return START_NOT_STICKY
  }

  override fun onBind(intent: Intent?): IBinder? = null

  override fun onDestroy() {
    triggerJob?.cancel()
    serviceScope.cancel()
    cleanupProjection()
    super.onDestroy()
  }

  private fun setupProjection(resultCode: Int, resultData: Intent) {
    cleanupProjection()

    val projection = projectionManager.getMediaProjection(resultCode, resultData)
    if (projection == null) {
      OverlayStateBus.notifyCaptureError("Unable to initialize MediaProjection session.")
      stopSelf()
      return
    }
    mediaProjection = projection
    projection.registerCallback(projectionCallback, Handler(Looper.getMainLooper()))

    val metrics = currentWindowBounds()
    captureWidth = metrics.first
    captureHeight = metrics.second
    captureDensityDpi = resources.displayMetrics.densityDpi

    imageReader =
      ImageReader.newInstance(captureWidth, captureHeight, PixelFormat.RGBA_8888, 2)
    virtualDisplay =
      projection.createVirtualDisplay(
        "GhostSnapCapture",
        captureWidth,
        captureHeight,
        captureDensityDpi,
        DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
        imageReader?.surface,
        null,
        null,
      )
    OverlayStateBus.setCaptureServiceActive(true)
  }

  private fun resizeVirtualDisplay(newWidth: Int, newHeight: Int) {
    captureWidth = newWidth
    captureHeight = newHeight
    val oldReader = imageReader
    val newReader = ImageReader.newInstance(newWidth, newHeight, PixelFormat.RGBA_8888, 2)
    imageReader = newReader
    virtualDisplay?.resize(newWidth, newHeight, captureDensityDpi)
    virtualDisplay?.surface = newReader.surface
    oldReader?.close()
  }

  private fun listenForCaptureTriggers() {
    if (triggerJob != null) return
    triggerJob =
      serviceScope.launch {
        OverlayStateBus.captureTrigger.collect {
          performCompositeCapture()
        }
      }
  }

  private suspend fun performCompositeCapture() {
    if (isCapturing) return
    val reader = imageReader
    if (reader == null || mediaProjection == null) {
      OverlayStateBus.notifyCaptureError("Screen capture session is not active.")
      return
    }

    isCapturing = true
    try {
      // Temporarily hide GhostSnap overlay + HUD so underlying camera screen is captured cleanly
      OverlayStateBus.setHiddenForCapture(true)
      // Drain any stale frame before waiting for fresh SurfaceFlinger composition
      drainBufferedFrames(reader)
      delay(220)

      val screenBitmap = acquireScreenBitmap(reader)
      OverlayStateBus.setHiddenForCapture(false)

      if (screenBitmap == null) {
        OverlayStateBus.notifyCaptureError(
          "Could not capture a screen frame. Try again while the target screen is visible."
        )
        return
      }

      val settings = OverlayStateBus.settings.value
      val overlayBitmap = CompositeRenderer.loadOverlayBitmap(settings.imagePath)

      val composite =
        withContext(Dispatchers.Default) {
          CompositeRenderer.renderComposite(screenBitmap, overlayBitmap, settings)
        }
      screenBitmap.recycle()
      overlayBitmap?.recycle()

      val savedFile = CompositeRenderer.saveCompositeToCache(this, composite)
      composite.recycle()

      savedFile
        .onSuccess { file -> OverlayStateBus.notifyCaptureSuccess(file.absolutePath) }
        .onFailure { err ->
          OverlayStateBus.notifyCaptureError(err.message ?: "Failed to save composite image.")
        }
    } finally {
      OverlayStateBus.setHiddenForCapture(false)
      isCapturing = false
    }
  }

  private fun drainBufferedFrames(reader: ImageReader) {
    var drained = 0
    while (drained < 4) {
      val img = runCatching { reader.acquireLatestImage() }.getOrNull() ?: break
      img.close()
      drained++
    }
  }

  private suspend fun acquireScreenBitmap(reader: ImageReader): Bitmap? {
    repeat(10) {
      val image: Image? = runCatching { reader.acquireLatestImage() }.getOrNull()
      if (image != null) {
        val bmp = imageToBitmap(image)
        image.close()
        if (bmp != null) return bmp
      }
      delay(50)
    }
    return null
  }

  private fun imageToBitmap(image: Image): Bitmap? {
    val plane = image.planes.firstOrNull() ?: return null
    val buffer = plane.buffer
    val pixelStride = plane.pixelStride
    val rowStride = plane.rowStride
    val rowPadding = rowStride - pixelStride * image.width
    val rawWidth = image.width + rowPadding / pixelStride
    val paddedBitmap = Bitmap.createBitmap(rawWidth, image.height, Bitmap.Config.ARGB_8888)
    paddedBitmap.copyPixelsFromBuffer(buffer)
    return if (rawWidth == image.width) {
      paddedBitmap
    } else {
      val cropped = Bitmap.createBitmap(paddedBitmap, 0, 0, image.width, image.height)
      paddedBitmap.recycle()
      cropped
    }
  }

  private fun cleanupProjection() {
    OverlayStateBus.setCaptureServiceActive(false)
    OverlayStateBus.setHiddenForCapture(false)
    virtualDisplay?.release()
    virtualDisplay = null
    imageReader?.close()
    imageReader = null
    mediaProjection?.unregisterCallback(projectionCallback)
    mediaProjection?.stop()
    mediaProjection = null
  }

  private fun currentWindowBounds(): Pair<Int, Int> {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
      val bounds = windowManager.maximumWindowMetrics.bounds
      Pair(max(1, bounds.width()), max(1, bounds.height()))
    } else {
      val metrics = DisplayMetrics()
      @Suppress("DEPRECATION")
      windowManager.defaultDisplay.getRealMetrics(metrics)
      Pair(max(1, metrics.widthPixels), max(1, metrics.heightPixels))
    }
  }

  private fun createNotificationChannel() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val channel =
        NotificationChannel(
            CHANNEL_ID,
            getString(R.string.channel_capture_name),
            NotificationManager.IMPORTANCE_LOW,
          )
          .apply { description = getString(R.string.channel_capture_desc) }
      notificationManager.createNotificationChannel(channel)
    }
  }

  private fun buildNotification(): Notification {
    val openIntent =
      PendingIntent.getActivity(
        this,
        20,
        Intent(this, MainActivity::class.java),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
      )
    val stopIntent =
      PendingIntent.getService(
        this,
        21,
        Intent(this, ScreenCaptureService::class.java).apply { action = ACTION_STOP },
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
      )

    return NotificationCompat.Builder(this, CHANNEL_ID)
      .setSmallIcon(R.drawable.ic_hud_camera)
      .setContentTitle(getString(R.string.notif_capture_title))
      .setContentText(getString(R.string.notif_capture_text))
      .setContentIntent(openIntent)
      .setOngoing(true)
      .addAction(0, getString(R.string.notif_action_stop), stopIntent)
      .build()
  }

  companion object {
    private const val CHANNEL_ID = "ghostsnap_capture_channel"
    private const val NOTIFICATION_ID = 1002

    const val ACTION_INIT_PROJECTION = "com.example.capture.ACTION_INIT_PROJECTION"
    const val ACTION_STOP = "com.example.capture.ACTION_STOP"
    const val EXTRA_RESULT_CODE = "extra_result_code"
    const val EXTRA_RESULT_DATA = "extra_result_data"
    const val EXTRA_CAPTURE_IMMEDIATELY = "extra_capture_immediately"

    fun startWithConsent(
      context: Context,
      resultCode: Int,
      data: Intent,
      captureImmediately: Boolean,
    ) {
      val intent =
        Intent(context, ScreenCaptureService::class.java).apply {
          action = ACTION_INIT_PROJECTION
          putExtra(EXTRA_RESULT_CODE, resultCode)
          putExtra(EXTRA_RESULT_DATA, data)
          putExtra(EXTRA_CAPTURE_IMMEDIATELY, captureImmediately)
        }
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        context.startForegroundService(intent)
      } else {
        context.startService(intent)
      }
    }

    fun stop(context: Context) {
      context.stopService(Intent(context, ScreenCaptureService::class.java))
    }
  }
}
