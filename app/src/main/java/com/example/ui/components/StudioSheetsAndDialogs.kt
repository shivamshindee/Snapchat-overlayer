package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldActive
import com.example.ui.theme.GhostViolet
import com.example.ui.theme.SnapchatYellow
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PermissionsBottomSheet(
  hasOverlayPermission: Boolean,
  hasNotificationPermission: Boolean,
  isCaptureActive: Boolean,
  onGrantOverlayClick: () -> Unit,
  onGrantNotificationClick: () -> Unit,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.surface,
  ) {
    Column(
      modifier =
        Modifier
          .fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 20.dp)
          .padding(bottom = 28.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Text(
        text = "Permissions & Privacy",
        style = MaterialTheme.typography.titleLarge,
        color = MaterialTheme.colorScheme.onSurface,
      )
      Text(
        text =
          "GhostSnap Overlay requests only the permissions strictly needed for floating overlays and optional composite capture.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      PermissionExplanationRow(
        icon = Icons.Default.Layers,
        title = "Display Over Other Apps",
        description =
          "Required so your selected reference image and floating controls remain visible when you open Snapchat.",
        statusLabel = if (hasOverlayPermission) "Granted" else "Action Needed",
        isGranted = hasOverlayPermission,
        actionLabel = if (hasOverlayPermission) null else "Open Settings",
        actionTestTag = "grant_overlay_permission_button",
        onAction = onGrantOverlayClick,
      )

      PermissionExplanationRow(
        icon = Icons.Default.Notifications,
        title = "Foreground Notification",
        description =
          "Keeps the floating overlay service running reliably in Android and provides quick Show, Hide, and Stop buttons.",
        statusLabel = if (hasNotificationPermission) "Granted" else "Optional",
        isGranted = hasNotificationPermission,
        actionLabel = if (hasNotificationPermission) null else "Allow",
        actionTestTag = "grant_notification_permission_button",
        onAction = onGrantNotificationClick,
      )

      PermissionExplanationRow(
        icon = Icons.Default.PhotoLibrary,
        title = "Gallery Access (Photo Picker)",
        description =
          "Uses Android's privacy-first Photo Picker. Only the single JPG, PNG, or WEBP image you select is shared with the app.",
        statusLabel = "Zero-Permission",
        isGranted = true,
        actionLabel = null,
        actionTestTag = "photo_picker_info",
        onAction = {},
      )

      PermissionExplanationRow(
        icon = Icons.Default.CameraAlt,
        title = "Screen Capture (MediaProjection)",
        description =
          "Requested only when you activate Capture Composite to blend the underlying camera screen with your overlay.",
        statusLabel = if (isCaptureActive) "Active" else "On-Demand",
        isGranted = isCaptureActive,
        actionLabel = null,
        actionTestTag = "mediaprojection_info",
        onAction = {},
      )

      Spacer(Modifier.height(4.dp))
      Button(
        onClick = onDismiss,
        modifier = Modifier.fillMaxWidth().testTag("close_permissions_sheet_button"),
        colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan),
      ) {
        Text("Done", color = MaterialTheme.colorScheme.onPrimary)
      }
    }
  }
}

@Composable
private fun PermissionExplanationRow(
  icon: ImageVector,
  title: String,
  description: String,
  statusLabel: String,
  isGranted: Boolean,
  actionLabel: String?,
  actionTestTag: String,
  onAction: () -> Unit,
) {
  Surface(
    shape = MaterialTheme.shapes.medium,
    color = MaterialTheme.colorScheme.surfaceContainer,
    modifier =
      Modifier.fillMaxWidth().border(
        1.dp,
        MaterialTheme.colorScheme.outlineVariant,
        MaterialTheme.shapes.medium,
      ),
  ) {
    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Box(
          modifier =
            Modifier
              .size(36.dp)
              .clip(CircleShape)
              .background(
                if (isGranted) EmeraldActive.copy(alpha = 0.16f)
                else AmberWarning.copy(alpha = 0.16f)
              ),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (isGranted) EmeraldActive else AmberWarning,
            modifier = Modifier.size(18.dp),
          )
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
          )
        }
        Surface(
          shape = RoundedCornerShape(50),
          color =
            if (isGranted) EmeraldActive.copy(alpha = 0.16f)
            else AmberWarning.copy(alpha = 0.16f),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(
              imageVector = if (isGranted) Icons.Default.CheckCircle else Icons.Default.Warning,
              contentDescription = null,
              tint = if (isGranted) EmeraldActive else AmberWarning,
              modifier = Modifier.size(12.dp),
            )
            Spacer(Modifier.width(4.dp))
            Text(
              text = statusLabel,
              style = MaterialTheme.typography.labelSmall,
              color = if (isGranted) EmeraldActive else AmberWarning,
            )
          }
        }
      }
      Text(
        text = description,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      if (actionLabel != null) {
        FilledTonalButton(
          onClick = onAction,
          modifier = Modifier.testTag(actionTestTag),
        ) {
          Text(actionLabel)
        }
      }
    }
  }
}

@Composable
fun CaptureConsentDialog(
  onArmForSnapchat: () -> Unit,
  onCaptureNow: () -> Unit,
  onDismiss: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    icon = {
      Icon(
        imageVector = Icons.Default.CameraAlt,
        contentDescription = null,
        tint = GhostViolet,
      )
    },
    title = {
      Text(
        text = "Enable Composite Capture",
        style = MaterialTheme.typography.titleLarge,
      )
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text =
            "Android will ask for explicit MediaProjection screen capture consent. GhostSnap temporarily hides its floating bar for a split second, captures the screen behind it, and blends your overlay with its exact position, size, rotation, and opacity.",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Surface(
          shape = MaterialTheme.shapes.small,
          color = MaterialTheme.colorScheme.surfaceContainer,
        ) {
          Text(
            text =
              "Snapchat Note: Snapchat's native shutter button only captures Snapchat's own camera feed and will not include a separate Android overlay. Use the floating Snap button after arming capture to save a combined composite image.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(10.dp),
          )
        }
      }
    },
    confirmButton = {
      Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
        Button(
          onClick = onArmForSnapchat,
          modifier = Modifier.fillMaxWidth().testTag("arm_capture_consent_button"),
          colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan),
        ) {
          Text("Arm Floating Snap Button", color = MaterialTheme.colorScheme.onPrimary)
        }
        OutlinedButton(
          onClick = onCaptureNow,
          modifier = Modifier.fillMaxWidth().testTag("capture_now_consent_button"),
        ) {
          Text("Capture Current Screen Now")
        }
        TextButton(
          onClick = onDismiss,
          modifier = Modifier.align(Alignment.End).testTag("cancel_capture_consent_button"),
        ) {
          Text("Cancel")
        }
      }
    },
  )
}

@Composable
fun CompositePreviewDialog(
  filePath: String,
  isSnapchatInstalled: Boolean,
  onSaveToGallery: () -> Unit,
  onShareToSnapchat: () -> Unit,
  onShareGeneral: () -> Unit,
  onDismiss: () -> Unit,
) {
  Dialog(onDismissRequest = onDismiss) {
    Surface(
      shape = MaterialTheme.shapes.large,
      color = MaterialTheme.colorScheme.surfaceContainer,
      tonalElevation = 8.dp,
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(
        modifier = Modifier.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column {
            Text(
              text = "Composite Ready",
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text = "Camera screen + overlay blended",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          IconButton(
            onClick = onDismiss,
            modifier = Modifier.testTag("close_composite_dialog_button"),
          ) {
            Icon(Icons.Default.Close, contentDescription = "Close composite preview")
          }
        }

        Box(
          modifier =
            Modifier
              .fillMaxWidth()
              .heightIn(min = 200.dp, max = 340.dp)
              .clip(MaterialTheme.shapes.medium)
              .background(MaterialTheme.colorScheme.surfaceContainerLowest),
          contentAlignment = Alignment.Center,
        ) {
          AsyncImage(
            model = File(filePath),
            contentDescription = "Captured composite image preview",
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxWidth().heightIn(max = 340.dp),
          )
        }

        Button(
          onClick = onSaveToGallery,
          modifier = Modifier.fillMaxWidth().testTag("dialog_save_gallery_button"),
          colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan),
        ) {
          Icon(
            Icons.Default.SaveAlt,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.size(18.dp),
          )
          Spacer(Modifier.width(8.dp))
          Text("Save to Gallery", color = MaterialTheme.colorScheme.onPrimary)
        }

        Button(
          onClick = onShareToSnapchat,
          modifier = Modifier.fillMaxWidth().testTag("dialog_share_snapchat_button"),
          colors = ButtonDefaults.buttonColors(containerColor = SnapchatYellow),
        ) {
          Icon(
            Icons.Default.Share,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.size(18.dp),
          )
          Spacer(Modifier.width(8.dp))
          Text(
            text = if (isSnapchatInstalled) "Share to Snapchat" else "Share Composite",
            color = MaterialTheme.colorScheme.onPrimary,
          )
        }

        if (isSnapchatInstalled) {
          OutlinedButton(
            onClick = onShareGeneral,
            modifier = Modifier.fillMaxWidth().testTag("dialog_share_other_button"),
          ) {
            Text("Share via Other Apps")
          }
        }
      }
    }
  }
}
