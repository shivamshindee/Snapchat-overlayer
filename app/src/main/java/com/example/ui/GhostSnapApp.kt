package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.OverlaySettings
import com.example.overlay.OverlayTransformMath
import com.example.ui.components.CaptureConsentDialog
import com.example.ui.components.CompositePreviewDialog
import com.example.ui.components.PermissionsBottomSheet
import com.example.ui.components.PreviewStageCard
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldActive
import com.example.ui.theme.GhostViolet
import com.example.ui.theme.RoseError
import com.example.ui.theme.SnapchatYellow
import kotlin.math.roundToInt

@Composable
fun GhostSnapApp(
  uiState: GhostSnapUiState,
  onSelectImageClick: () -> Unit,
  onRemoveImageClick: () -> Unit,
  onStartOverlayClick: () -> Unit,
  onStopOverlayClick: () -> Unit,
  onToggleVisibilityClick: () -> Unit,
  onOpacityChange: (Float) -> Unit,
  onScaleChange: (Float) -> Unit,
  onStepScale: (Float) -> Unit,
  onRotationChange: (Float) -> Unit,
  onRotate90Click: () -> Unit,
  onToggleLockClick: () -> Unit,
  onResetTransformClick: () -> Unit,
  onPreviewGesture: (Float, Float, Float, Float, Float, Float) -> Unit,
  onLaunchSnapchatClick: () -> Unit,
  onCaptureCompositeClick: () -> Unit,
  onStopCaptureClick: () -> Unit,
  onArmCaptureConsent: () -> Unit,
  onCaptureNowConsent: () -> Unit,
  onDismissCaptureConsent: () -> Unit,
  onSaveCompositeToGallery: (String) -> Unit,
  onShareCompositeToSnapchat: (String) -> Unit,
  onShareCompositeGeneral: (String) -> Unit,
  onViewLastComposite: (String) -> Unit,
  onDismissCompositeDialog: () -> Unit,
  onOpenPermissionsSheet: () -> Unit,
  onDismissPermissionsSheet: () -> Unit,
  onGrantOverlayPermissionClick: () -> Unit,
  onGrantNotificationPermissionClick: () -> Unit,
  onClearFeedback: () -> Unit,
) {
  val snackbarHostState = remember { SnackbarHostState() }

  LaunchedEffect(uiState.feedback) {
    val feedback = uiState.feedback
    if (feedback != null) {
      snackbarHostState.showSnackbar(feedback.message)
      onClearFeedback()
    }
  }

  Scaffold(
    modifier = Modifier.fillMaxSize(),
    containerColor = MaterialTheme.colorScheme.background,
    contentWindowInsets = WindowInsets.safeDrawing,
    snackbarHost = {
      SnackbarHost(hostState = snackbarHostState) { data ->
        Snackbar(
          snackbarData = data,
          containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
          contentColor = MaterialTheme.colorScheme.onSurface,
          actionColor = ElectricCyan,
        )
      }
    },
  ) { innerPadding ->
    BoxWithConstraints(
      modifier = Modifier.fillMaxSize().padding(innerPadding),
      contentAlignment = Alignment.TopCenter,
    ) {
      val isWideLayout = maxWidth >= 720.dp

      Column(
        modifier =
          Modifier
            .fillMaxSize()
            .widthIn(max = 1120.dp)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        GhostSnapHeaderBar(
          hasAllCorePermissions = uiState.hasOverlayPermission,
          isOverlayRunning = uiState.isOverlayRunning,
          onPermissionsClick = onOpenPermissionsSheet,
        )

        if (isWideLayout) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.Top,
          ) {
            Column(
              modifier = Modifier.weight(1f),
              verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
              PreviewStageCard(
                settings = uiState.settings,
                isOverlayRunning = uiState.isOverlayRunning,
                onSelectImageClick = onSelectImageClick,
                onGestureTransform = onPreviewGesture,
              )
              ImageAndOverlayControlCard(
                uiState = uiState,
                onSelectImageClick = onSelectImageClick,
                onRemoveImageClick = onRemoveImageClick,
                onStartOverlayClick = onStartOverlayClick,
                onStopOverlayClick = onStopOverlayClick,
                onToggleVisibilityClick = onToggleVisibilityClick,
              )
            }
            Column(
              modifier = Modifier.weight(1f),
              verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
              TransformControlsCard(
                settings = uiState.settings,
                onOpacityChange = onOpacityChange,
                onScaleChange = onScaleChange,
                onStepScale = onStepScale,
                onRotationChange = onRotationChange,
                onRotate90Click = onRotate90Click,
                onToggleLockClick = onToggleLockClick,
                onResetTransformClick = onResetTransformClick,
              )
              SnapchatAndCaptureCard(
                uiState = uiState,
                onLaunchSnapchatClick = onLaunchSnapchatClick,
                onCaptureCompositeClick = onCaptureCompositeClick,
                onStopCaptureClick = onStopCaptureClick,
                onSaveCompositeToGallery = onSaveCompositeToGallery,
                onShareCompositeToSnapchat = onShareCompositeToSnapchat,
                onViewLastComposite = onViewLastComposite,
              )
            }
          }
        } else {
          PreviewStageCard(
            settings = uiState.settings,
            isOverlayRunning = uiState.isOverlayRunning,
            onSelectImageClick = onSelectImageClick,
            onGestureTransform = onPreviewGesture,
          )
          ImageAndOverlayControlCard(
            uiState = uiState,
            onSelectImageClick = onSelectImageClick,
            onRemoveImageClick = onRemoveImageClick,
            onStartOverlayClick = onStartOverlayClick,
            onStopOverlayClick = onStopOverlayClick,
            onToggleVisibilityClick = onToggleVisibilityClick,
          )
          TransformControlsCard(
            settings = uiState.settings,
            onOpacityChange = onOpacityChange,
            onScaleChange = onScaleChange,
            onStepScale = onStepScale,
            onRotationChange = onRotationChange,
            onRotate90Click = onRotate90Click,
            onToggleLockClick = onToggleLockClick,
            onResetTransformClick = onResetTransformClick,
          )
          SnapchatAndCaptureCard(
            uiState = uiState,
            onLaunchSnapchatClick = onLaunchSnapchatClick,
            onCaptureCompositeClick = onCaptureCompositeClick,
            onStopCaptureClick = onStopCaptureClick,
            onSaveCompositeToGallery = onSaveCompositeToGallery,
            onShareCompositeToSnapchat = onShareCompositeToSnapchat,
            onViewLastComposite = onViewLastComposite,
          )
        }

        Spacer(Modifier.height(12.dp))
      }
    }
  }

  if (uiState.showPermissionsSheet) {
    PermissionsBottomSheet(
      hasOverlayPermission = uiState.hasOverlayPermission,
      hasNotificationPermission = uiState.hasNotificationPermission,
      isCaptureActive = uiState.isCaptureActive,
      onGrantOverlayClick = onGrantOverlayPermissionClick,
      onGrantNotificationClick = onGrantNotificationPermissionClick,
      onDismiss = onDismissPermissionsSheet,
    )
  }

  if (uiState.showCaptureConsentDialog) {
    CaptureConsentDialog(
      onArmForSnapchat = onArmCaptureConsent,
      onCaptureNow = onCaptureNowConsent,
      onDismiss = onDismissCaptureConsent,
    )
  }

  val compositePath = uiState.compositeDialogPath
  if (compositePath != null) {
    CompositePreviewDialog(
      filePath = compositePath,
      isSnapchatInstalled = uiState.isSnapchatInstalled,
      onSaveToGallery = { onSaveCompositeToGallery(compositePath) },
      onShareToSnapchat = { onShareCompositeToSnapchat(compositePath) },
      onShareGeneral = { onShareCompositeGeneral(compositePath) },
      onDismiss = onDismissCompositeDialog,
    )
  }
}

@Composable
private fun GhostSnapHeaderBar(
  hasAllCorePermissions: Boolean,
  isOverlayRunning: Boolean,
  onPermissionsClick: () -> Unit,
) {
  Row(
    modifier = Modifier.fillMaxWidth().testTag("logo_header"),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
      Image(
        painter = painterResource(id = R.drawable.ghostsnap_launcher_icon_1795958686197),
        contentDescription = stringResource(R.string.cd_app_logo),
        contentScale = ContentScale.Crop,
        modifier =
          Modifier
            .size(44.dp)
            .clip(RoundedCornerShape(12.dp))
            .border(1.dp, ElectricCyan.copy(alpha = 0.4f), RoundedCornerShape(12.dp)),
      )
      Spacer(Modifier.width(12.dp))
      Column {
        Text(
          text = "GhostSnap Overlay",
          style = MaterialTheme.typography.titleLarge,
          color = MaterialTheme.colorScheme.onBackground,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text =
            if (isOverlayRunning) "Floating overlay active across apps"
            else "Floating camera reference studio",
          style = MaterialTheme.typography.bodySmall,
          color = if (isOverlayRunning) EmeraldActive else MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }

    Spacer(Modifier.width(8.dp))

    FilledTonalButton(
      onClick = onPermissionsClick,
      modifier = Modifier.testTag("permissions_button"),
      contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
      colors =
        ButtonDefaults.filledTonalButtonColors(
          containerColor =
            if (hasAllCorePermissions) MaterialTheme.colorScheme.surfaceContainerHigh
            else AmberWarning.copy(alpha = 0.16f),
        ),
    ) {
      Icon(
        imageVector = Icons.Default.Security,
        contentDescription = "Permissions",
        tint = if (hasAllCorePermissions) ElectricCyan else AmberWarning,
        modifier = Modifier.size(16.dp),
      )
      Spacer(Modifier.width(6.dp))
      Text(
        text = if (hasAllCorePermissions) "Permissions" else "Setup",
        style = MaterialTheme.typography.labelLarge,
        color = if (hasAllCorePermissions) MaterialTheme.colorScheme.onSurface else AmberWarning,
      )
    }
  }
}

@Composable
private fun ImageAndOverlayControlCard(
  uiState: GhostSnapUiState,
  onSelectImageClick: () -> Unit,
  onRemoveImageClick: () -> Unit,
  onStartOverlayClick: () -> Unit,
  onStopOverlayClick: () -> Unit,
  onToggleVisibilityClick: () -> Unit,
) {
  val hasImage = uiState.settings.hasImage

  Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = MaterialTheme.shapes.large,
    color = MaterialTheme.colorScheme.surfaceContainer,
    tonalElevation = 2.dp,
  ) {
    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
      Text(
        text = "Image & Overlay Service",
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurface,
      )

      // Image Selection / Change / Remove row
      if (!hasImage) {
        Button(
          onClick = onSelectImageClick,
          modifier = Modifier.fillMaxWidth().height(50.dp).testTag("select_image_button"),
          colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan),
        ) {
          Icon(
            Icons.Default.Image,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.size(20.dp),
          )
          Spacer(Modifier.width(8.dp))
          Text("Select Image (JPG, PNG, WEBP)", color = MaterialTheme.colorScheme.onPrimary)
        }
      } else {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          FilledTonalButton(
            onClick = onSelectImageClick,
            modifier = Modifier.weight(1f).height(48.dp).testTag("change_image_button"),
          ) {
            Icon(Icons.Default.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Change Image", maxLines = 1, overflow = TextOverflow.Ellipsis)
          }

          OutlinedButton(
            onClick = onRemoveImageClick,
            modifier = Modifier.weight(1f).height(48.dp).testTag("remove_image_button"),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = RoseError),
          ) {
            Icon(Icons.Default.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Remove Image", maxLines = 1, overflow = TextOverflow.Ellipsis)
          }
        }
      }

      // Start / Stop Floating Overlay buttons
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Button(
          onClick = onStartOverlayClick,
          enabled = hasImage && !uiState.isOverlayRunning,
          modifier = Modifier.weight(1f).height(50.dp).testTag("start_overlay_button"),
          colors =
            ButtonDefaults.buttonColors(
              containerColor = EmeraldActive,
              disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            ),
        ) {
          Icon(
            Icons.Default.PlayArrow,
            contentDescription = null,
            tint =
              if (hasImage && !uiState.isOverlayRunning) MaterialTheme.colorScheme.onPrimary
              else MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Spacer(Modifier.width(6.dp))
          Text(
            text = "Start Floating Overlay",
            color =
              if (hasImage && !uiState.isOverlayRunning) MaterialTheme.colorScheme.onPrimary
              else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }

        OutlinedButton(
          onClick = onStopOverlayClick,
          enabled = uiState.isOverlayRunning,
          modifier = Modifier.height(50.dp).testTag("stop_overlay_button"),
          colors = ButtonDefaults.outlinedButtonColors(contentColor = RoseError),
        ) {
          Icon(Icons.Default.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text("Stop Overlay")
        }
      }

      AnimatedVisibility(
        visible = uiState.isOverlayRunning,
        enter = fadeIn(),
        exit = fadeOut(),
      ) {
        FilledTonalButton(
          onClick = onToggleVisibilityClick,
          modifier = Modifier.fillMaxWidth().height(46.dp).testTag("toggle_visibility_button"),
        ) {
          Icon(
            imageVector =
              if (uiState.settings.isOverlayVisible) Icons.Default.VisibilityOff
              else Icons.Default.Visibility,
            contentDescription = null,
            tint = ElectricCyan,
            modifier = Modifier.size(18.dp),
          )
          Spacer(Modifier.width(8.dp))
          Text(
            if (uiState.settings.isOverlayVisible) "Hide Floating Image"
            else "Show Floating Image"
          )
        }
      }
    }
  }
}

@Composable
private fun TransformControlsCard(
  settings: OverlaySettings,
  onOpacityChange: (Float) -> Unit,
  onScaleChange: (Float) -> Unit,
  onStepScale: (Float) -> Unit,
  onRotationChange: (Float) -> Unit,
  onRotate90Click: () -> Unit,
  onToggleLockClick: () -> Unit,
  onResetTransformClick: () -> Unit,
) {
  val enabled = settings.hasImage
  val transformUnlocked = enabled && !settings.isLocked

  Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = MaterialTheme.shapes.large,
    color = MaterialTheme.colorScheme.surfaceContainer,
    tonalElevation = 2.dp,
  ) {
    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "Overlay Controls",
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          FilledTonalButton(
            onClick = onToggleLockClick,
            enabled = enabled,
            modifier = Modifier.testTag("position_lock_button"),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            colors =
              ButtonDefaults.filledTonalButtonColors(
                containerColor =
                  if (settings.isLocked) AmberWarning.copy(alpha = 0.2f)
                  else MaterialTheme.colorScheme.surfaceContainerHigh,
              ),
          ) {
            Icon(
              imageVector = if (settings.isLocked) Icons.Default.Lock else Icons.Default.LockOpen,
              contentDescription = null,
              tint = if (settings.isLocked) AmberWarning else ElectricCyan,
              modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
              text = if (settings.isLocked) "Unlock" else "Lock Pos",
              color = if (settings.isLocked) AmberWarning else MaterialTheme.colorScheme.onSurface,
              style = MaterialTheme.typography.labelLarge,
            )
          }

          OutlinedButton(
            onClick = onResetTransformClick,
            enabled = enabled,
            modifier = Modifier.testTag("reset_transform_button"),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
          ) {
            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("Reset")
          }
        }
      }

      // Opacity Slider (0% to 100%)
      Column {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(
            text = "Opacity",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text = "${OverlayTransformMath.opacityPercent(settings.opacity)}%",
            style = MaterialTheme.typography.labelMedium,
            color = ElectricCyan,
          )
        }
        Slider(
          value = settings.opacity,
          onValueChange = onOpacityChange,
          valueRange = 0f..1f,
          enabled = enabled,
          modifier = Modifier.fillMaxWidth().testTag("opacity_slider"),
          colors =
            SliderDefaults.colors(
              thumbColor = ElectricCyan,
              activeTrackColor = ElectricCyan,
            ),
        )
      }

      // Image Size Controls (Scale Slider + -/+ steppers)
      Column {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "Image Size",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
              onClick = { onStepScale(-0.1f) },
              enabled = transformUnlocked,
              modifier = Modifier.size(40.dp).testTag("scale_decrease_button"),
            ) {
              Icon(Icons.Default.Remove, contentDescription = "Decrease size")
            }
            Text(
              text = "${(settings.scale * 100).roundToInt()}%",
              style = MaterialTheme.typography.labelMedium,
              color = GhostViolet,
            )
            IconButton(
              onClick = { onStepScale(0.1f) },
              enabled = transformUnlocked,
              modifier = Modifier.size(40.dp).testTag("scale_increase_button"),
            ) {
              Icon(Icons.Default.Add, contentDescription = "Increase size")
            }
          }
        }
        Slider(
          value = settings.scale,
          onValueChange = onScaleChange,
          valueRange = OverlaySettings.MIN_SCALE..OverlaySettings.MAX_SCALE,
          enabled = transformUnlocked,
          modifier = Modifier.fillMaxWidth().testTag("scale_slider"),
          colors =
            SliderDefaults.colors(
              thumbColor = GhostViolet,
              activeTrackColor = GhostViolet,
            ),
        )
      }

      // Rotation Controls
      Column {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "Rotation",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
              text = "${settings.rotationDegrees.roundToInt()}°",
              style = MaterialTheme.typography.labelMedium,
              color = ElectricCyan,
            )
            Spacer(Modifier.width(8.dp))
            TextButton(
              onClick = onRotate90Click,
              enabled = transformUnlocked,
              modifier = Modifier.testTag("rotate_90_button"),
              contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
            ) {
              Icon(
                Icons.Default.RotateRight,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
              )
              Spacer(Modifier.width(4.dp))
              Text("+90°")
            }
          }
        }
        Slider(
          value = settings.rotationDegrees,
          onValueChange = onRotationChange,
          valueRange = -180f..180f,
          enabled = transformUnlocked,
          modifier = Modifier.fillMaxWidth().testTag("rotation_slider"),
          colors =
            SliderDefaults.colors(
              thumbColor = ElectricCyan,
              activeTrackColor = ElectricCyan,
            ),
        )
      }
    }
  }
}

@Composable
private fun SnapchatAndCaptureCard(
  uiState: GhostSnapUiState,
  onLaunchSnapchatClick: () -> Unit,
  onCaptureCompositeClick: () -> Unit,
  onStopCaptureClick: () -> Unit,
  onSaveCompositeToGallery: (String) -> Unit,
  onShareCompositeToSnapchat: (String) -> Unit,
  onViewLastComposite: (String) -> Unit,
) {
  val lastComposite = uiState.settings.lastCompositePath

  Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = MaterialTheme.shapes.large,
    color = MaterialTheme.colorScheme.surfaceContainer,
    tonalElevation = 2.dp,
  ) {
    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "Snapchat & Composite Capture",
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onSurface,
        )
        if (uiState.isCaptureActive) {
          Surface(
            shape = RoundedCornerShape(50),
            color = EmeraldActive.copy(alpha = 0.16f),
          ) {
            Text(
              text = "CAPTURE ARMED",
              style = MaterialTheme.typography.labelSmall,
              color = EmeraldActive,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            )
          }
        }
      }

      // Snapchat Launch Shortcut
      Button(
        onClick = onLaunchSnapchatClick,
        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("launch_snapchat_button"),
        colors = ButtonDefaults.buttonColors(containerColor = SnapchatYellow),
      ) {
        Icon(
          imageVector = Icons.AutoMirrored.Filled.OpenInNew,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.onPrimary,
          modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(
          text =
            if (uiState.isSnapchatInstalled) "Open Snapchat Camera"
            else "Open Snapchat (Not Installed)",
          color = MaterialTheme.colorScheme.onPrimary,
        )
      }

      // Capture Composite + Share buttons
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        FilledTonalButton(
          onClick = onCaptureCompositeClick,
          modifier = Modifier.weight(1f).height(50.dp).testTag("capture_composite_button"),
          colors =
            ButtonDefaults.filledTonalButtonColors(
              containerColor = MaterialTheme.colorScheme.secondaryContainer,
            ),
        ) {
          Icon(
            Icons.Default.CameraAlt,
            contentDescription = null,
            tint = GhostViolet,
            modifier = Modifier.size(18.dp),
          )
          Spacer(Modifier.width(6.dp))
          Text(
            text = if (uiState.isCaptureActive) "Snap Composite" else "Capture Composite",
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }

        FilledTonalButton(
          onClick = {
            if (lastComposite != null) {
              onShareCompositeToSnapchat(lastComposite)
            } else {
              onCaptureCompositeClick()
            }
          },
          modifier = Modifier.weight(1f).height(50.dp).testTag("share_composite_button"),
        ) {
          Icon(
            Icons.Default.Share,
            contentDescription = null,
            tint = ElectricCyan,
            modifier = Modifier.size(18.dp),
          )
          Spacer(Modifier.width(6.dp))
          Text(
            text = if (uiState.isSnapchatInstalled) "Share to Snap" else "Share",
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }

      if (uiState.isCaptureActive) {
        OutlinedButton(
          onClick = onStopCaptureClick,
          modifier = Modifier.fillMaxWidth().testTag("stop_capture_session_button"),
        ) {
          Text("Disarm Screen Capture Session")
        }
      }

      if (lastComposite != null) {
        Surface(
          shape = MaterialTheme.shapes.medium,
          color = MaterialTheme.colorScheme.surfaceContainerHigh,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
              Box(
                modifier =
                  Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(ElectricCyan.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
              ) {
                Icon(
                  Icons.Default.Layers,
                  contentDescription = null,
                  tint = ElectricCyan,
                  modifier = Modifier.size(16.dp),
                )
              }
              Spacer(Modifier.width(10.dp))
              Column {
                Text(
                  text = "Latest Composite Ready",
                  style = MaterialTheme.typography.titleSmall,
                  color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                  text = "Tap to preview, save, or share",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
            Row {
              IconButton(
                onClick = { onSaveCompositeToGallery(lastComposite) },
                modifier = Modifier.testTag("quick_save_gallery_button"),
              ) {
                Icon(
                  Icons.Default.SaveAlt,
                  contentDescription = "Save composite to Gallery",
                  tint = ElectricCyan,
                )
              }
              TextButton(
                onClick = { onViewLastComposite(lastComposite) },
                modifier = Modifier.testTag("view_last_composite_button"),
              ) {
                Text("Preview")
              }
            }
          }
        }
      }

      // Honest transparency disclosure about Snapchat's native shutter
      Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        modifier =
          Modifier.fillMaxWidth().border(
            1.dp,
            MaterialTheme.colorScheme.outlineVariant,
            MaterialTheme.shapes.small,
          ),
      ) {
        Row(
          modifier = Modifier.padding(10.dp),
          verticalAlignment = Alignment.Top,
        ) {
          Icon(
            imageVector = Icons.Default.Info,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(16.dp).padding(top = 2.dp),
          )
          Spacer(Modifier.width(8.dp))
          Text(
            text =
              "Snapchat Compatibility: GhostSnap floats cleanly above Snapchat without modifying Snapchat files. Snapchat's own shutter button captures only its camera feed and may not include a separate Android overlay—use Capture Composite to save or share a combined photo.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }
  }
}
