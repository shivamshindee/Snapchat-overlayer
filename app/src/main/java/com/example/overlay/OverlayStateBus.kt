package com.example.overlay

import android.content.Context
import android.net.Uri
import com.example.data.OverlayPreferencesRepository
import com.example.data.OverlaySettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed class CaptureOutcome {
  data class Success(val filePath: String) : CaptureOutcome()
  data class Error(val message: String) : CaptureOutcome()
}

/**
 * Process-wide reactive coordinator shared between MainActivity/ViewModel, OverlayService,
 * and ScreenCaptureService so overlay transforms, visibility, lock state, and captures stay
 * synchronized in real time.
 */
object OverlayStateBus {

  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

  @Volatile private var repository: OverlayPreferencesRepository? = null
  private var persistJob: Job? = null

  private val _settings = MutableStateFlow(OverlaySettings())
  val settings: StateFlow<OverlaySettings> = _settings.asStateFlow()

  private val _isOverlayServiceRunning = MutableStateFlow(false)
  val isOverlayServiceRunning: StateFlow<Boolean> = _isOverlayServiceRunning.asStateFlow()

  private val _isCaptureServiceActive = MutableStateFlow(false)
  val isCaptureServiceActive: StateFlow<Boolean> = _isCaptureServiceActive.asStateFlow()

  private val _isHiddenForCapture = MutableStateFlow(false)
  val isHiddenForCapture: StateFlow<Boolean> = _isHiddenForCapture.asStateFlow()

  private val _captureEvents = MutableSharedFlow<CaptureOutcome>(extraBufferCapacity = 4)
  val captureEvents: SharedFlow<CaptureOutcome> = _captureEvents.asSharedFlow()

  private val _captureTrigger = MutableSharedFlow<Unit>(extraBufferCapacity = 2)
  val captureTrigger: SharedFlow<Unit> = _captureTrigger.asSharedFlow()

  fun ensureInitialized(context: Context) {
    if (repository != null) return
    synchronized(this) {
      if (repository != null) return
      val repo = OverlayPreferencesRepository(context.applicationContext)
      repository = repo
      scope.launch {
        repo.settingsFlow.collect { loaded ->
          _settings.value = loaded
        }
      }
    }
  }

  fun updateSettings(immediatePersist: Boolean = false, transform: (OverlaySettings) -> OverlaySettings) {
    val next = transform(_settings.value).clamped()
    _settings.value = next
    schedulePersist(next, immediate = immediatePersist)
  }

  suspend fun importImage(context: Context, uri: Uri): Result<OverlaySettings> {
    ensureInitialized(context)
    val repo = repository ?: return Result.failure(IllegalStateException("Repository unavailable"))
    val result = repo.importOverlayImage(uri)
    result.onSuccess { updated ->
      _settings.value = updated
    }
    return result
  }

  suspend fun removeImage(context: Context) {
    ensureInitialized(context)
    repository?.removeOverlayImage()
    _settings.value =
      _settings.value.copy(
        imagePath = null,
        imageDisplayName = "",
        imageWidth = 0,
        imageHeight = 0,
        offsetXFraction = 0f,
        offsetYFraction = 0f,
        scale = OverlaySettings.DEFAULT_SCALE,
        rotationDegrees = 0f,
        isLocked = false,
      )
  }

  fun setOverlayServiceRunning(running: Boolean) {
    _isOverlayServiceRunning.value = running
  }

  fun setCaptureServiceActive(active: Boolean) {
    _isCaptureServiceActive.value = active
  }

  fun setHiddenForCapture(hidden: Boolean) {
    _isHiddenForCapture.value = hidden
  }

  fun requestCompositeCapture() {
    _captureTrigger.tryEmit(Unit)
  }

  fun notifyCaptureSuccess(filePath: String) {
    updateSettings(immediatePersist = true) { it.copy(lastCompositePath = filePath) }
    _captureEvents.tryEmit(CaptureOutcome.Success(filePath))
  }

  fun notifyCaptureError(message: String) {
    _captureEvents.tryEmit(CaptureOutcome.Error(message))
  }

  private fun schedulePersist(settings: OverlaySettings, immediate: Boolean) {
    val repo = repository ?: return
    persistJob?.cancel()
    persistJob =
      scope.launch(Dispatchers.IO) {
        if (!immediate) delay(180)
        repo.saveSettings(settings)
      }
  }
}
