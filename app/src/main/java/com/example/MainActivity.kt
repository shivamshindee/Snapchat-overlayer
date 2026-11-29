package com.example

import android.Manifest
import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.capture.CompositeRenderer
import com.example.ui.GhostSnapApp
import com.example.ui.MainViewModel
import com.example.ui.theme.GhostSnapTheme

class MainActivity : ComponentActivity() {

  private val viewModel: MainViewModel by viewModels()

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      GhostSnapTheme {
        val uiState by viewModel.uiState.collectAsStateWithLifecycle()
        val lifecycleOwner = LocalLifecycleOwner.current

        DisposableEffect(lifecycleOwner) {
          val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
              viewModel.refreshEnvironmentChecks()
            }
          }
          lifecycleOwner.lifecycle.addObserver(observer)
          onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
        }

        // Zero-permission Android Photo Picker (supports JPG, PNG, WEBP)
        val photoPickerLauncher =
          rememberLauncherForActivityResult(
            contract = ActivityResultContracts.PickVisualMedia(),
            onResult = { uri ->
              if (uri != null) {
                viewModel.onImagePicked(uri)
              }
            },
          )

        // Overlay permission settings launcher
        val overlayPermissionLauncher =
          rememberLauncherForActivityResult(
            contract = ActivityResultContracts.StartActivityForResult(),
            onResult = { viewModel.refreshEnvironmentChecks() },
          )

        // Notification permission launcher (Android 13+)
        val notificationPermissionLauncher =
          rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestPermission(),
            onResult = { granted -> viewModel.onNotificationPermissionResult(granted) },
          )

        // MediaProjection screen capture consent launcher
        val mediaProjectionLauncher =
          rememberLauncherForActivityResult(
            contract = ActivityResultContracts.StartActivityForResult(),
            onResult = { result ->
              viewModel.onMediaProjectionResult(result.resultCode, result.data)
            },
          )

        val requestNotificationIfNeeded = {
          if (
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
              !uiState.hasNotificationPermission
          ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
          }
        }

        GhostSnapApp(
          uiState = uiState,
          onSelectImageClick = {
            photoPickerLauncher.launch(
              PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
          },
          onRemoveImageClick = { viewModel.removeImage() },
          onStartOverlayClick = {
            val started = viewModel.startOverlay()
            if (started) {
              requestNotificationIfNeeded()
            }
          },
          onStopOverlayClick = { viewModel.stopOverlay() },
          onToggleVisibilityClick = { viewModel.toggleOverlayVisibility() },
          onOpacityChange = { viewModel.updateOpacity(it) },
          onScaleChange = { viewModel.updateScale(it) },
          onStepScale = { viewModel.stepScale(it) },
          onRotationChange = { viewModel.updateRotation(it) },
          onRotate90Click = { viewModel.rotateBy90() },
          onToggleLockClick = { viewModel.togglePositionLock() },
          onResetTransformClick = { viewModel.resetPositionAndSize() },
          onPreviewGesture = { dx, dy, zoom, rot, w, h ->
            viewModel.applyPreviewGesture(dx, dy, zoom, rot, w, h)
          },
          onLaunchSnapchatClick = { viewModel.launchSnapchat() },
          onCaptureCompositeClick = { viewModel.onCaptureCompositeClicked() },
          onStopCaptureClick = { viewModel.stopCaptureSession() },
          onArmCaptureConsent = {
            viewModel.prepareConsentLaunch(captureImmediately = false)
            val mgr = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            mediaProjectionLauncher.launch(mgr.createScreenCaptureIntent())
          },
          onCaptureNowConsent = {
            viewModel.prepareConsentLaunch(captureImmediately = true)
            val mgr = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            mediaProjectionLauncher.launch(mgr.createScreenCaptureIntent())
          },
          onDismissCaptureConsent = { viewModel.dismissCaptureConsentDialog() },
          onSaveCompositeToGallery = { path -> viewModel.saveCompositeToGallery(path) },
          onShareCompositeToSnapchat = { path ->
            CompositeRenderer.buildShareIntent(this, path, targetSnapchat = true)?.let {
              startActivity(it)
            }
          },
          onShareCompositeGeneral = { path ->
            CompositeRenderer.buildShareIntent(this, path, targetSnapchat = false)?.let {
              startActivity(it)
            }
          },
          onViewLastComposite = { path -> viewModel.openCompositePreview(path) },
          onDismissCompositeDialog = { viewModel.dismissCompositeDialog() },
          onOpenPermissionsSheet = { viewModel.setPermissionsSheetVisible(true) },
          onDismissPermissionsSheet = { viewModel.setPermissionsSheetVisible(false) },
          onGrantOverlayPermissionClick = {
            val intent =
              Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:$packageName"),
              )
            overlayPermissionLauncher.launch(intent)
          },
          onGrantNotificationPermissionClick = {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
              notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
          },
          onClearFeedback = { viewModel.clearFeedback() },
        )
      }
    }
  }
}
