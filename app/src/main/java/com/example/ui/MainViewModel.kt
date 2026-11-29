package com.example.ui

import android.Manifest
import android.app.Activity
import android.app.Application
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.capture.CompositeRenderer
import com.example.capture.ScreenCaptureService
import com.example.data.OverlaySettings
import com.example.overlay.CaptureOutcome
import com.example.overlay.OverlayService
import com.example.overlay.OverlayStateBus
import com.example.overlay.OverlayTransformMath
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class UiFeedback(
  val message: String,
  val isError: Boolean = false,
)

data class GhostSnapUiState(
  val settings: OverlaySettings = OverlaySettings(),
  val isOverlayRunning: Boolean = false,
  val isCaptureActive: Boolean = false,
  val hasOverlayPermission: Boolean = false,
  val hasNotificationPermission: Boolean = true,
  val isSnapchatInstalled: Boolean = false,
  val isBusy: Boolean = false,
  val showPermissionsSheet: Boolean = false,
  val showCaptureConsentDialog: Boolean = false,
  val compositeDialogPath: String? = null,
  val feedback: UiFeedback? = null,
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

  private val appContext = application.applicationContext

  private val _uiState = MutableStateFlow(GhostSnapUiState())
  val uiState: StateFlow<GhostSnapUiState> = _uiState.asStateFlow()

  private var captureImmediatelyAfterConsent = false

  init {
    OverlayStateBus.ensureInitialized(appContext)
    refreshEnvironmentChecks()

    viewModelScope.launch {
      combine(
        OverlayStateBus.settings,
        OverlayStateBus.isOverlayServiceRunning,
        OverlayStateBus.isCaptureServiceActive,
      ) { settings, overlayRunning, captureActive ->
        Triple(settings, overlayRunning, captureActive)
      }.collect { (settings, overlayRunning, captureActive) ->
        _uiState.update { state ->
          state.copy(
            settings = settings,
            isOverlayRunning = overlayRunning,
            isCaptureActive = captureActive,
          )
        }
      }
    }

    viewModelScope.launch {
      OverlayStateBus.captureEvents.collect { outcome ->
        when (outcome) {
          is CaptureOutcome.Success -> {
            _uiState.update {
              it.copy(
                compositeDialogPath = outcome.filePath,
                feedback = UiFeedback("Composite captured! Save to Gallery or share to Snapchat."),
              )
            }
          }
          is CaptureOutcome.Error -> {
            _uiState.update {
              it.copy(feedback = UiFeedback(outcome.message, isError = true))
            }
          }
        }
      }
    }
  }

  fun refreshEnvironmentChecks() {
    val canDraw = Settings.canDrawOverlays(appContext)
    val notifGranted =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        ContextCompat.checkSelfPermission(appContext, Manifest.permission.POST_NOTIFICATIONS) ==
          PackageManager.PERMISSION_GRANTED
      } else {
        true
      }
    val snapInstalled = CompositeRenderer.isSnapchatInstalled(appContext)

    _uiState.update {
      it.copy(
        hasOverlayPermission = canDraw,
        hasNotificationPermission = notifGranted,
        isSnapchatInstalled = snapInstalled,
      )
    }
  }

  fun onImagePicked(uri: Uri) {
    viewModelScope.launch {
      _uiState.update { it.copy(isBusy = true) }
      val result = OverlayStateBus.importImage(appContext, uri)
      result
        .onSuccess { imported ->
          _uiState.update {
            it.copy(
              isBusy = false,
              feedback = UiFeedback("Loaded ${imported.imageDisplayName}"),
            )
          }
        }
        .onFailure { err ->
          _uiState.update {
            it.copy(
              isBusy = false,
              feedback = UiFeedback(err.message ?: "Could not load image.", isError = true),
            )
          }
        }
    }
  }

  fun removeImage() {
    viewModelScope.launch {
      if (_uiState.value.isOverlayRunning) {
        OverlayService.stop(appContext)
      }
      OverlayStateBus.removeImage(appContext)
      _uiState.update { it.copy(feedback = UiFeedback("Overlay image removed.")) }
    }
  }

  fun startOverlay(): Boolean {
    refreshEnvironmentChecks()
    val state = _uiState.value
    if (!state.settings.hasImage) {
      _uiState.update {
        it.copy(feedback = UiFeedback("Select an image first before starting the overlay.", isError = true))
      }
      return false
    }
    if (!state.hasOverlayPermission) {
      _uiState.update {
        it.copy(
          showPermissionsSheet = true,
          feedback = UiFeedback("Grant 'Display over other apps' permission to float over Snapchat.", isError = true),
        )
      }
      return false
    }

    OverlayStateBus.updateSettings(immediatePersist = true) { it.copy(isOverlayVisible = true) }
    OverlayService.start(appContext)
    _uiState.update {
      it.copy(feedback = UiFeedback("Floating overlay started. Open Snapchat to align your shot."))
    }
    return true
  }

  fun stopOverlay() {
    OverlayService.stop(appContext)
    _uiState.update { it.copy(feedback = UiFeedback("Floating overlay stopped.")) }
  }

  fun toggleOverlayVisibility() {
    OverlayStateBus.updateSettings(immediatePersist = true) {
      it.copy(isOverlayVisible = !it.isOverlayVisible)
    }
  }

  fun togglePositionLock() {
    val nowLocked = !_uiState.value.settings.isLocked
    OverlayStateBus.updateSettings(immediatePersist = true) { it.copy(isLocked = nowLocked) }
    _uiState.update {
      it.copy(
        feedback =
          UiFeedback(
            if (nowLocked) "Position locked — touches pass straight through to Snapchat."
            else "Position unlocked — drag, pinch, or rotate the overlay."
          )
      )
    }
  }

  fun updateOpacity(opacity: Float) {
    OverlayStateBus.updateSettings { it.copy(opacity = opacity) }
  }

  fun updateScale(scale: Float) {
    if (_uiState.value.settings.isLocked) {
      notifyLockedHint()
      return
    }
    OverlayStateBus.updateSettings { it.copy(scale = scale) }
  }

  fun stepScale(delta: Float) {
    if (_uiState.value.settings.isLocked) {
      notifyLockedHint()
      return
    }
    OverlayStateBus.updateSettings(immediatePersist = true) { current ->
      current.copy(scale = OverlaySettings.clampScale(current.scale + delta))
    }
  }

  fun updateRotation(degrees: Float) {
    if (_uiState.value.settings.isLocked) {
      notifyLockedHint()
      return
    }
    OverlayStateBus.updateSettings { it.copy(rotationDegrees = degrees) }
  }

  fun rotateBy90() {
    if (_uiState.value.settings.isLocked) {
      notifyLockedHint()
      return
    }
    OverlayStateBus.updateSettings(immediatePersist = true) { current ->
      current.copy(rotationDegrees = OverlaySettings.normalizeAngle(current.rotationDegrees + 90f))
    }
  }

  fun resetPositionAndSize() {
    OverlayStateBus.updateSettings(immediatePersist = true) { current ->
      OverlayTransformMath.resetPositionAndSize(current)
    }
    _uiState.update { it.copy(feedback = UiFeedback("Position, size, and rotation reset.")) }
  }

  fun applyPreviewGesture(
    panDeltaX: Float,
    panDeltaY: Float,
    zoomFactor: Float,
    rotationDeltaDegrees: Float,
    canvasWidth: Float,
    canvasHeight: Float,
  ) {
    if (_uiState.value.settings.isLocked) return
    OverlayStateBus.updateSettings { current ->
      OverlayTransformMath.applyGestureDelta(
        current = current,
        panDeltaX = panDeltaX,
        panDeltaY = panDeltaY,
        zoomFactor = zoomFactor,
        rotationDeltaDegrees = rotationDeltaDegrees,
        canvasWidth = canvasWidth,
        canvasHeight = canvasHeight,
      )
    }
  }

  fun launchSnapchat() {
    val launched = CompositeRenderer.launchSnapchat(appContext)
    if (!launched) {
      _uiState.update {
        it.copy(
          isSnapchatInstalled = false,
          feedback =
            UiFeedback(
              "Snapchat is not installed on this device. You can still test the floating overlay over any app.",
              isError = true,
            ),
        )
      }
    }
  }

  fun onCaptureCompositeClicked() {
    if (_uiState.value.isCaptureActive) {
      OverlayStateBus.requestCompositeCapture()
    } else {
      _uiState.update { it.copy(showCaptureConsentDialog = true) }
    }
  }

  fun dismissCaptureConsentDialog() {
    _uiState.update { it.copy(showCaptureConsentDialog = false) }
  }

  fun prepareConsentLaunch(captureImmediately: Boolean) {
    captureImmediatelyAfterConsent = captureImmediately
    _uiState.update { it.copy(showCaptureConsentDialog = false) }
  }

  fun onMediaProjectionResult(resultCode: Int, data: Intent?) {
    if (resultCode != Activity.RESULT_OK || data == null) {
      _uiState.update {
        it.copy(feedback = UiFeedback("Screen capture consent was cancelled.", isError = true))
      }
      return
    }
    ScreenCaptureService.startWithConsent(
      context = appContext,
      resultCode = resultCode,
      data = data,
      captureImmediately = captureImmediatelyAfterConsent,
    )
    if (!captureImmediatelyAfterConsent) {
      _uiState.update {
        it.copy(
          feedback =
            UiFeedback(
              "Composite capture armed! Open Snapchat and tap the camera icon on the floating bar."
            )
        )
      }
    }
  }

  fun stopCaptureSession() {
    ScreenCaptureService.stop(appContext)
    _uiState.update { it.copy(feedback = UiFeedback("Screen capture session stopped.")) }
  }

  fun saveCompositeToGallery(filePath: String) {
    viewModelScope.launch {
      _uiState.update { it.copy(isBusy = true) }
      val result = CompositeRenderer.saveCompositeToGallery(appContext, filePath)
      result
        .onSuccess {
          _uiState.update {
            it.copy(
              isBusy = false,
              feedback = UiFeedback("Saved composite to Gallery (Pictures/GhostSnap)."),
            )
          }
        }
        .onFailure { err ->
          _uiState.update {
            it.copy(
              isBusy = false,
              feedback = UiFeedback(err.message ?: "Failed to save to Gallery.", isError = true),
            )
          }
        }
    }
  }

  fun openCompositePreview(filePath: String) {
    _uiState.update { it.copy(compositeDialogPath = filePath) }
  }

  fun dismissCompositeDialog() {
    _uiState.update { it.copy(compositeDialogPath = null) }
  }

  fun setPermissionsSheetVisible(visible: Boolean) {
    if (visible) refreshEnvironmentChecks()
    _uiState.update { it.copy(showPermissionsSheet = visible) }
  }

  fun onNotificationPermissionResult(granted: Boolean) {
    refreshEnvironmentChecks()
    _uiState.update {
      it.copy(
        feedback =
          UiFeedback(
            if (granted) "Notification permission granted for overlay controls."
            else "Notifications denied — overlay still works, but status bar controls won't appear.",
            isError = !granted,
          )
      )
    }
  }

  fun clearFeedback() {
    _uiState.update { it.copy(feedback = null) }
  }

  private fun notifyLockedHint() {
    _uiState.update {
      it.copy(feedback = UiFeedback("Position is locked. Unlock first to resize or rotate."))
    }
  }
}
