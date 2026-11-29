package com.example.overlay

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.util.DisplayMetrics
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.capture.CaptureConsentActivity
import com.example.data.OverlaySettings
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/**
 * Foreground service displaying the user-selected translucent image overlay and a compact
 * draggable floating control HUD above other applications (such as Snapchat).
 */
class OverlayService : Service() {

  private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

  private lateinit var windowManager: WindowManager
  private lateinit var notificationManager: NotificationManager

  private var overlayCanvasView: OverlayCanvasView? = null
  private var overlayLayoutParams: WindowManager.LayoutParams? = null

  private var floatingHudView: LinearLayout? = null
  private var hudLayoutParams: WindowManager.LayoutParams? = null
  private var hudButtonsContainer: LinearLayout? = null
  private var btnToggleVisibility: ImageButton? = null
  private var btnToggleLock: ImageButton? = null
  private var btnCapture: ImageButton? = null
  private var btnCollapse: ImageButton? = null

  private var isHudCollapsed = false
  private var loadedImagePath: String? = null
  private var loadedBitmap: Bitmap? = null
  private var stateJob: Job? = null

  override fun onCreate() {
    super.onCreate()
    OverlayStateBus.ensureInitialized(this)
    windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
    notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    createNotificationChannel()
  }

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    when (intent?.action) {
      ACTION_STOP -> {
        stopSelf()
        return START_NOT_STICKY
      }
      ACTION_TOGGLE_VISIBILITY -> {
        OverlayStateBus.updateSettings(immediatePersist = true) {
          it.copy(isOverlayVisible = !it.isOverlayVisible)
        }
      }
      ACTION_TOGGLE_LOCK -> {
        OverlayStateBus.updateSettings(immediatePersist = true) {
          it.copy(isLocked = !it.isLocked)
        }
      }
    }

    val notification = buildNotification(OverlayStateBus.settings.value)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
      startForeground(
        NOTIFICATION_ID,
        notification,
        ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
      )
    } else {
      startForeground(NOTIFICATION_ID, notification)
    }

    ensureWindowsAttached()
    OverlayStateBus.setOverlayServiceRunning(true)
    observeState()
    return START_STICKY
  }

  override fun onBind(intent: Intent?): IBinder? = null

  override fun onDestroy() {
    stateJob?.cancel()
    serviceScope.cancel()
    OverlayStateBus.setOverlayServiceRunning(false)
    removeWindows()
    loadedBitmap?.recycle()
    loadedBitmap = null
    super.onDestroy()
  }

  private fun observeState() {
    if (stateJob != null) return
    stateJob =
      serviceScope.launch {
        combine(
          OverlayStateBus.settings,
          OverlayStateBus.isHiddenForCapture,
          OverlayStateBus.isCaptureServiceActive,
        ) { settings, hiddenForCapture, captureActive ->
          Triple(settings, hiddenForCapture, captureActive)
        }.collect { (settings, hiddenForCapture, captureActive) ->
          applyStateToWindows(settings, hiddenForCapture, captureActive)
        }
      }
  }

  private fun applyStateToWindows(
    settings: OverlaySettings,
    hiddenForCapture: Boolean,
    captureActive: Boolean,
  ) {
    // Load or clear bitmap if path changed
    if (settings.imagePath != loadedImagePath) {
      loadedBitmap?.recycle()
      loadedBitmap = settings.imagePath?.let { BitmapFactory.decodeFile(it) }
      loadedImagePath = settings.imagePath
    }

    val overlayView = overlayCanvasView
    val overlayParams = overlayLayoutParams
    if (overlayView != null && overlayParams != null) {
      val shouldShowOverlay =
        settings.hasImage && settings.isOverlayVisible && !hiddenForCapture && loadedBitmap != null
      overlayView.visibility = if (shouldShowOverlay) View.VISIBLE else View.GONE

      val screenSize = currentDisplaySize()
      val bitmap = loadedBitmap
      if (shouldShowOverlay && bitmap != null) {
        val geometry =
          OverlayTransformMath.computeGeometry(
            canvasWidth = screenSize.first.toFloat(),
            canvasHeight = screenSize.second.toFloat(),
            imageWidth = bitmap.width,
            imageHeight = bitmap.height,
            settings = settings,
          )
        overlayView.updateRenderState(bitmap, geometry, settings.isLocked)

        val rad = Math.toRadians(geometry.rotationDegrees.toDouble())
        val absCos = abs(cos(rad)).toFloat()
        val absSin = abs(sin(rad)).toFloat()
        val boundingW = (geometry.drawWidth * absCos + geometry.drawHeight * absSin).roundToInt()
        val boundingH = (geometry.drawWidth * absSin + geometry.drawHeight * absCos).roundToInt()
        val pad = dp(24)
        val winW = max(dp(120), boundingW + pad)
        val winH = max(dp(120), boundingH + pad)

        overlayParams.width = winW
        overlayParams.height = winH
        overlayParams.x = (geometry.centerX - winW / 2f).roundToInt()
        overlayParams.y = (geometry.centerY - winH / 2f).roundToInt()
        overlayParams.flags = buildOverlayFlags(isTouchable = !settings.isLocked)
        runCatching { windowManager.updateViewLayout(overlayView, overlayParams) }
      } else {
        overlayParams.flags = buildOverlayFlags(isTouchable = false)
        runCatching { windowManager.updateViewLayout(overlayView, overlayParams) }
      }
      overlayView.invalidate()
    }

    // Update Floating HUD
    val hud = floatingHudView
    if (hud != null) {
      hud.visibility = if (hiddenForCapture) View.INVISIBLE else View.VISIBLE
      updateHudIcons(settings, captureActive)
    }

    notificationManager.notify(NOTIFICATION_ID, buildNotification(settings))
  }

  private fun ensureWindowsAttached() {
    if (overlayCanvasView == null) {
      val view =
        OverlayCanvasView(this) { panDx, panDy, zoom, rotDelta ->
          val screen = currentDisplaySize()
          OverlayStateBus.updateSettings { current ->
            OverlayTransformMath.applyGestureDelta(
              current = current,
              panDeltaX = panDx,
              panDeltaY = panDy,
              zoomFactor = zoom,
              rotationDeltaDegrees = rotDelta,
              canvasWidth = screen.first.toFloat(),
              canvasHeight = screen.second.toFloat(),
            )
          }
        }
      val params =
        WindowManager.LayoutParams(
          dp(200),
          dp(200),
          overlayWindowType(),
          buildOverlayFlags(isTouchable = true),
          PixelFormat.TRANSLUCENT,
        ).apply {
          gravity = Gravity.TOP or Gravity.START
          x = 100
          y = 300
        }
      overlayCanvasView = view
      overlayLayoutParams = params
      runCatching { windowManager.addView(view, params) }
    }

    if (floatingHudView == null) {
      val hud = createFloatingHudView()
      val screen = currentDisplaySize()
      val params =
        WindowManager.LayoutParams(
          WindowManager.LayoutParams.WRAP_CONTENT,
          WindowManager.LayoutParams.WRAP_CONTENT,
          overlayWindowType(),
          WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
          PixelFormat.TRANSLUCENT,
        ).apply {
          gravity = Gravity.TOP or Gravity.START
          x = max(dp(12), screen.first - dp(290))
          y = dp(96)
        }
      floatingHudView = hud
      hudLayoutParams = params
      runCatching { windowManager.addView(hud, params) }
    }
  }

  private fun removeWindows() {
    overlayCanvasView?.let { runCatching { windowManager.removeView(it) } }
    overlayCanvasView = null
    overlayLayoutParams = null

    floatingHudView?.let { runCatching { windowManager.removeView(it) } }
    floatingHudView = null
    hudLayoutParams = null
  }

  private fun createFloatingHudView(): LinearLayout {
    val bgDrawable =
      GradientDrawable().apply {
        setColor(Color.parseColor("#E810141E"))
        cornerRadius = dp(26).toFloat()
        setStroke(dp(1), Color.parseColor("#6622D3EE"))
      }

    val root =
      LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        background = bgDrawable
        setPadding(dp(8), dp(6), dp(8), dp(6))
        elevation = dp(8).toFloat()
      }

    // Drag handle / collapse toggle
    val dragHandle =
      ImageButton(this).apply {
        setImageResource(R.drawable.ic_hud_drag)
        contentDescription = getString(R.string.cd_floating_hud_drag)
        background = createRoundRippleBg(Color.parseColor("#1E2638"))
        scaleType = ImageView.ScaleType.CENTER_INSIDE
        val size = dp(38)
        layoutParams = LinearLayout.LayoutParams(size, size)
        setOnTouchListener(createHudDragTouchListener())
      }
    root.addView(dragHandle)

    val buttonsRow =
      LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
      }
    hudButtonsContainer = buttonsRow

    val visibilityBtn =
      createHudButton(R.drawable.ic_hud_eye_on, R.string.cd_floating_toggle_visibility) {
        OverlayStateBus.updateSettings(immediatePersist = true) {
          it.copy(isOverlayVisible = !it.isOverlayVisible)
        }
      }
    btnToggleVisibility = visibilityBtn
    buttonsRow.addView(visibilityBtn)

    val lockBtn =
      createHudButton(R.drawable.ic_hud_unlock, R.string.cd_floating_toggle_lock) {
        OverlayStateBus.updateSettings(immediatePersist = true) {
          it.copy(isLocked = !it.isLocked)
        }
      }
    btnToggleLock = lockBtn
    buttonsRow.addView(lockBtn)

    val captureBtn =
      createHudButton(R.drawable.ic_hud_camera, R.string.cd_floating_capture) {
        if (OverlayStateBus.isCaptureServiceActive.value) {
          OverlayStateBus.requestCompositeCapture()
        } else {
          val consentIntent =
            Intent(this, CaptureConsentActivity::class.java).apply {
              addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
          startActivity(consentIntent)
        }
      }
    btnCapture = captureBtn
    buttonsRow.addView(captureBtn)

    val openAppBtn =
      createHudButton(R.drawable.ic_hud_open_app, R.string.cd_floating_open_app) {
        val openIntent =
          Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
          }
        startActivity(openIntent)
      }
    buttonsRow.addView(openAppBtn)

    val stopBtn =
      createHudButton(R.drawable.ic_hud_close, R.string.cd_floating_stop) {
        stopSelf()
      }
    buttonsRow.addView(stopBtn)

    root.addView(buttonsRow)

    val collapseBtn =
      createHudButton(R.drawable.ic_hud_collapse, R.string.cd_floating_hud_drag) {
        isHudCollapsed = !isHudCollapsed
        buttonsRow.visibility = if (isHudCollapsed) View.GONE else View.VISIBLE
        btnCollapse?.setImageResource(
          if (isHudCollapsed) R.drawable.ic_hud_expand else R.drawable.ic_hud_collapse
        )
      }
    btnCollapse = collapseBtn
    root.addView(collapseBtn)

    return root
  }

  private fun createHudButton(iconRes: Int, cdRes: Int, onClick: () -> Unit): ImageButton {
    return ImageButton(this).apply {
      setImageResource(iconRes)
      contentDescription = getString(cdRes)
      background = createRoundRippleBg(Color.TRANSPARENT)
      scaleType = ImageView.ScaleType.CENTER_INSIDE
      val size = dp(40)
      layoutParams =
        LinearLayout.LayoutParams(size, size).apply {
          marginStart = dp(2)
        }
      setOnClickListener { onClick() }
    }
  }

  private fun createRoundRippleBg(fillColor: Int): GradientDrawable {
    return GradientDrawable().apply {
      shape = GradientDrawable.OVAL
      setColor(fillColor)
    }
  }

  private fun updateHudIcons(settings: OverlaySettings, captureActive: Boolean) {
    btnToggleVisibility?.apply {
      setImageResource(
        if (settings.isOverlayVisible) R.drawable.ic_hud_eye_on else R.drawable.ic_hud_eye_off
      )
      setColorFilter(
        if (settings.isOverlayVisible) Color.parseColor("#22D3EE")
        else Color.parseColor("#94A3B8")
      )
    }

    btnToggleLock?.apply {
      setImageResource(if (settings.isLocked) R.drawable.ic_hud_lock else R.drawable.ic_hud_unlock)
      setColorFilter(
        if (settings.isLocked) Color.parseColor("#FBBF24") else Color.parseColor("#F1F5F9")
      )
    }

    btnCapture?.apply {
      setColorFilter(
        if (captureActive) Color.parseColor("#34D399") else Color.parseColor("#A78BFA")
      )
    }
  }

  private fun createHudDragTouchListener(): View.OnTouchListener {
    var startX = 0
    var startY = 0
    var touchStartX = 0f
    var touchStartY = 0f
    return View.OnTouchListener { _, event ->
      val params = hudLayoutParams ?: return@OnTouchListener false
      val hud = floatingHudView ?: return@OnTouchListener false
      when (event.actionMasked) {
        MotionEvent.ACTION_DOWN -> {
          startX = params.x
          startY = params.y
          touchStartX = event.rawX
          touchStartY = event.rawY
          true
        }
        MotionEvent.ACTION_MOVE -> {
          params.x = startX + (event.rawX - touchStartX).roundToInt()
          params.y = startY + (event.rawY - touchStartY).roundToInt()
          runCatching { windowManager.updateViewLayout(hud, params) }
          true
        }
        else -> false
      }
    }
  }

  private fun buildOverlayFlags(isTouchable: Boolean): Int {
    var flags =
      WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
        WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
    if (!isTouchable) {
      flags = flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
    }
    return flags
  }

  private fun overlayWindowType(): Int {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
    } else {
      @Suppress("DEPRECATION")
      WindowManager.LayoutParams.TYPE_PHONE
    }
  }

  private fun currentDisplaySize(): Pair<Int, Int> {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
      val bounds = windowManager.currentWindowMetrics.bounds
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
            getString(R.string.channel_overlay_name),
            NotificationManager.IMPORTANCE_LOW,
          )
          .apply { description = getString(R.string.channel_overlay_desc) }
      notificationManager.createNotificationChannel(channel)
    }
  }

  private fun buildNotification(settings: OverlaySettings): Notification {
    val openIntent =
      PendingIntent.getActivity(
        this,
        10,
        Intent(this, MainActivity::class.java),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
      )

    val toggleIntent =
      PendingIntent.getService(
        this,
        11,
        Intent(this, OverlayService::class.java).apply { action = ACTION_TOGGLE_VISIBILITY },
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
      )

    val stopIntent =
      PendingIntent.getService(
        this,
        12,
        Intent(this, OverlayService::class.java).apply { action = ACTION_STOP },
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
      )

    val toggleLabel =
      if (settings.isOverlayVisible) getString(R.string.notif_action_hide)
      else getString(R.string.notif_action_show)

    val statusText =
      if (settings.isOverlayVisible) getString(R.string.notif_overlay_visible)
      else getString(R.string.notif_overlay_hidden)

    return NotificationCompat.Builder(this, CHANNEL_ID)
      .setSmallIcon(R.drawable.ic_hud_camera)
      .setContentTitle(getString(R.string.notif_overlay_title))
      .setContentText(statusText)
      .setContentIntent(openIntent)
      .setOngoing(true)
      .addAction(0, toggleLabel, toggleIntent)
      .addAction(0, getString(R.string.notif_action_stop), stopIntent)
      .build()
  }

  private fun dp(value: Int): Int {
    return TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP,
        value.toFloat(),
        resources.displayMetrics,
      )
      .roundToInt()
  }

  /**
   * Custom View rendering the floating overlay bitmap with real-time 1-finger drag and
   * 2-finger pinch-zoom + rotation gestures using raw screen coordinates.
   */
  private class OverlayCanvasView(
    context: Context,
    private val onTransformDelta: (panDx: Float, panDy: Float, zoom: Float, rotDelta: Float) -> Unit,
  ) : View(context) {

    private var bitmap: Bitmap? = null
    private var geometry: OverlayTransformMath.OverlayGeometry? = null
    private var isLocked: Boolean = false

    private val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val borderPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3f
        color = Color.parseColor("#AA22D3EE")
        pathEffect = DashPathEffect(floatArrayOf(14f, 10f), 0f)
      }
    private val drawRect = RectF()

    private var prevRawX = 0f
    private var prevRawY = 0f
    private var prevSpan = 0f
    private var prevAngle = 0f
    private var activePointerCount = 0
    private val tempLoc = IntArray(2)

    fun updateRenderState(
      bmp: Bitmap,
      geom: OverlayTransformMath.OverlayGeometry,
      locked: Boolean,
    ) {
      bitmap = bmp
      geometry = geom
      isLocked = locked
      invalidate()
    }

    override fun onDraw(canvas: Canvas) {
      super.onDraw(canvas)
      val bmp = bitmap ?: return
      val geom = geometry ?: return

      bitmapPaint.alpha = (geom.alpha * 255f).roundToInt().coerceIn(0, 255)

      val cx = width / 2f
      val cy = height / 2f
      drawRect.set(
        -geom.drawWidth / 2f,
        -geom.drawHeight / 2f,
        geom.drawWidth / 2f,
        geom.drawHeight / 2f,
      )

      canvas.save()
      canvas.translate(cx, cy)
      canvas.rotate(geom.rotationDegrees)
      canvas.drawBitmap(bmp, null, drawRect, bitmapPaint)
      if (!isLocked) {
        canvas.drawRect(drawRect, borderPaint)
      }
      canvas.restore()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
      if (isLocked) return false

      getLocationOnScreen(tempLoc)
      val winLeft = tempLoc[0].toFloat()
      val winTop = tempLoc[1].toFloat()

      when (event.actionMasked) {
        MotionEvent.ACTION_DOWN -> {
          activePointerCount = 1
          prevRawX = event.rawX
          prevRawY = event.rawY
          return true
        }
        MotionEvent.ACTION_POINTER_DOWN -> {
          activePointerCount = event.pointerCount
          if (event.pointerCount >= 2) {
            updateTwoFingerBaseline(event, winLeft, winTop)
          }
          return true
        }
        MotionEvent.ACTION_MOVE -> {
          if (event.pointerCount == 1 && activePointerCount == 1) {
            val dx = event.rawX - prevRawX
            val dy = event.rawY - prevRawY
            prevRawX = event.rawX
            prevRawY = event.rawY
            if (abs(dx) > 0.2f || abs(dy) > 0.2f) {
              onTransformDelta(dx, dy, 1f, 0f)
            }
          } else if (event.pointerCount >= 2) {
            val x0 = event.getX(0) + winLeft
            val y0 = event.getY(0) + winTop
            val x1 = event.getX(1) + winLeft
            val y1 = event.getY(1) + winTop
            val cx = (x0 + x1) / 2f
            val cy = (y0 + y1) / 2f
            val span = hypot((x1 - x0).toDouble(), (y1 - y0).toDouble()).toFloat()
            val angle =
              Math.toDegrees(atan2((y1 - y0).toDouble(), (x1 - x0).toDouble())).toFloat()

            val dx = cx - prevRawX
            val dy = cy - prevRawY
            val zoom = if (prevSpan > 10f && span > 10f) span / prevSpan else 1f
            var rotDelta = angle - prevAngle
            if (rotDelta > 180f) rotDelta -= 360f
            if (rotDelta < -180f) rotDelta += 360f

            prevRawX = cx
            prevRawY = cy
            prevSpan = span
            prevAngle = angle

            onTransformDelta(dx, dy, zoom, rotDelta)
          }
          return true
        }
        MotionEvent.ACTION_POINTER_UP -> {
          activePointerCount = event.pointerCount - 1
          if (activePointerCount == 1) {
            val remainingIndex = if (event.actionIndex == 0) 1 else 0
            prevRawX = event.getX(remainingIndex) + winLeft
            prevRawY = event.getY(remainingIndex) + winTop
          }
          return true
        }
        MotionEvent.ACTION_UP,
        MotionEvent.ACTION_CANCEL -> {
          activePointerCount = 0
          return true
        }
      }
      return super.onTouchEvent(event)
    }

    private fun updateTwoFingerBaseline(event: MotionEvent, winLeft: Float, winTop: Float) {
      val x0 = event.getX(0) + winLeft
      val y0 = event.getY(0) + winTop
      val x1 = event.getX(1) + winLeft
      val y1 = event.getY(1) + winTop
      prevRawX = (x0 + x1) / 2f
      prevRawY = (y0 + y1) / 2f
      prevSpan = hypot((x1 - x0).toDouble(), (y1 - y0).toDouble()).toFloat()
      prevAngle = Math.toDegrees(atan2((y1 - y0).toDouble(), (x1 - x0).toDouble())).toFloat()
    }
  }

  companion object {
    private const val CHANNEL_ID = "ghostsnap_overlay_channel"
    private const val NOTIFICATION_ID = 1001

    const val ACTION_START = "com.example.overlay.ACTION_START"
    const val ACTION_STOP = "com.example.overlay.ACTION_STOP"
    const val ACTION_TOGGLE_VISIBILITY = "com.example.overlay.ACTION_TOGGLE_VISIBILITY"
    const val ACTION_TOGGLE_LOCK = "com.example.overlay.ACTION_TOGGLE_LOCK"

    fun start(context: Context) {
      val intent = Intent(context, OverlayService::class.java).apply { action = ACTION_START }
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        context.startForegroundService(intent)
      } else {
        context.startService(intent)
      }
    }

    fun stop(context: Context) {
      context.stopService(Intent(context, OverlayService::class.java))
    }
  }
}
