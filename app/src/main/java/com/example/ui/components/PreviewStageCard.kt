package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.OverlaySettings
import com.example.overlay.OverlayTransformMath
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldActive
import java.io.File
import kotlin.math.roundToInt

/**
 * Interactive dark viewfinder stage where users can preview their selected overlay image,
 * drag/pinch/rotate directly, inspect live transform telemetry, or pick an initial image.
 */
@Composable
fun PreviewStageCard(
  settings: OverlaySettings,
  isOverlayRunning: Boolean,
  onSelectImageClick: () -> Unit,
  onGestureTransform: (panDx: Float, panDy: Float, zoom: Float, rotDelta: Float, canvasW: Float, canvasH: Float) -> Unit,
  modifier: Modifier = Modifier,
) {
  var stageSize by remember { mutableStateOf(IntSize(1, 1)) }
  val density = LocalDensity.current

  Surface(
    modifier = modifier.fillMaxWidth(),
    shape = MaterialTheme.shapes.large,
    color = MaterialTheme.colorScheme.surfaceContainer,
    tonalElevation = 4.dp,
  ) {
    Column(modifier = Modifier.padding(12.dp)) {
      BoxWithConstraints(
        modifier =
          Modifier
            .fillMaxWidth()
            .height(290.dp)
            .clip(MaterialTheme.shapes.medium)
            .clipToBounds()
            .border(
              width = 1.dp,
              color =
                if (settings.isLocked) AmberWarning.copy(alpha = 0.45f)
                else MaterialTheme.colorScheme.outline,
              shape = MaterialTheme.shapes.medium,
            )
            .onSizeChanged { stageSize = it }
            .pointerInput(settings.hasImage, settings.isLocked) {
              if (!settings.hasImage || settings.isLocked) return@pointerInput
              detectTransformGestures { _, pan, zoom, rotation ->
                onGestureTransform(
                  pan.x,
                  pan.y,
                  zoom,
                  rotation,
                  stageSize.width.toFloat(),
                  stageSize.height.toFloat(),
                )
              }
            }
      ) {
        val canvasW = with(density) { maxWidth.toPx() }
        val canvasH = with(density) { maxHeight.toPx() }

        // Luxury dark studio viewfinder backdrop
        Image(
          painter = painterResource(id = R.drawable.img_studio_backdrop_1795958701460),
          contentDescription = null,
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize(),
        )

        // Subtle dark scrim & camera rule-of-thirds reticle
        Canvas(modifier = Modifier.fillMaxSize()) {
          drawRect(
            brush =
              Brush.verticalGradient(
                colors =
                  listOf(
                    Color.Black.copy(alpha = 0.25f),
                    Color.Black.copy(alpha = 0.12f),
                    Color.Black.copy(alpha = 0.42f),
                  )
              )
          )
          val gridColor = Color.White.copy(alpha = 0.08f)
          drawLine(gridColor, Offset(size.width / 3f, 0f), Offset(size.width / 3f, size.height), 1.dp.toPx())
          drawLine(gridColor, Offset(size.width * 2f / 3f, 0f), Offset(size.width * 2f / 3f, size.height), 1.dp.toPx())
          drawLine(gridColor, Offset(0f, size.height / 3f), Offset(size.width, size.height / 3f), 1.dp.toPx())
          drawLine(gridColor, Offset(0f, size.height * 2f / 3f), Offset(size.width, size.height * 2f / 3f), 1.dp.toPx())

          // Viewfinder dashed center frame
          drawRect(
            color = ElectricCyan.copy(alpha = 0.18f),
            topLeft = Offset(size.width * 0.12f, size.height * 0.12f),
            size = androidx.compose.ui.geometry.Size(size.width * 0.76f, size.height * 0.76f),
            style =
              Stroke(
                width = 1.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f)),
              ),
          )
        }

        if (settings.hasImage && settings.imagePath != null) {
          val geom =
            OverlayTransformMath.computeGeometry(
              canvasWidth = canvasW,
              canvasHeight = canvasH,
              imageWidth = settings.imageWidth,
              imageHeight = settings.imageHeight,
              settings = settings,
            )
          val widthDp = with(density) { geom.drawWidth.toDp() }
          val heightDp = with(density) { geom.drawHeight.toDp() }
          val tx = settings.offsetXFraction * canvasW
          val ty = settings.offsetYFraction * canvasH

          Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
          ) {
            AsyncImage(
              model = File(settings.imagePath),
              contentDescription = stringResource(R.string.cd_overlay_preview),
              contentScale = ContentScale.Fit,
              modifier =
                Modifier
                  .size(width = widthDp, height = heightDp)
                  .graphicsLayer {
                    translationX = tx
                    translationY = ty
                    rotationZ = geom.rotationDegrees
                    alpha = if (settings.isOverlayVisible) geom.alpha else 0.14f
                  }
                  .then(
                    if (!settings.isLocked) {
                      Modifier.border(
                        1.5.dp,
                        ElectricCyan.copy(alpha = 0.75f),
                        RoundedCornerShape(4.dp),
                      )
                    } else {
                      Modifier
                    }
                  ),
            )
          }

          if (!settings.isOverlayVisible) {
            Surface(
              modifier = Modifier.align(Alignment.Center),
              shape = RoundedCornerShape(50),
              color = Color.Black.copy(alpha = 0.72f),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Icon(
                  imageVector = Icons.Default.VisibilityOff,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                  text = "Overlay Hidden",
                  style = MaterialTheme.typography.labelMedium,
                  color = MaterialTheme.colorScheme.onSurface,
                )
              }
            }
          }
        } else {
          // Empty state encouraging image selection
          Column(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
          ) {
            Box(
              modifier =
                Modifier
                  .size(60.dp)
                  .clip(CircleShape)
                  .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.8f)),
              contentAlignment = Alignment.Center,
            ) {
              Icon(
                imageVector = Icons.Default.AddPhotoAlternate,
                contentDescription = null,
                tint = ElectricCyan,
                modifier = Modifier.size(30.dp),
              )
            }
            Spacer(Modifier.height(12.dp))
            Text(
              text = "No Overlay Image Selected",
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.onSurface,
              textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(4.dp))
            Text(
              text = "Pick a JPG, PNG, or WEBP reference photo to float above Snapchat's live camera.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(14.dp))
            Button(
              onClick = onSelectImageClick,
              modifier = Modifier.testTag("empty_select_image_button"),
              colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan),
            ) {
              Text("Select Image", color = MaterialTheme.colorScheme.onPrimary)
            }
          }
        }

        // Top-left live status badge
        Row(
          modifier = Modifier.align(Alignment.TopStart).padding(10.dp),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Surface(
            shape = RoundedCornerShape(50),
            color = Color.Black.copy(alpha = 0.68f),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Box(
                modifier =
                  Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(if (isOverlayRunning) EmeraldActive else MaterialTheme.colorScheme.onSurfaceVariant)
              )
              Spacer(Modifier.width(6.dp))
              Text(
                text = if (isOverlayRunning) "FLOATING LIVE" else "STUDIO PREVIEW",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
              )
            }
          }

          if (settings.isLocked && settings.hasImage) {
            Surface(
              shape = RoundedCornerShape(50),
              color = AmberWarning.copy(alpha = 0.22f),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Icon(
                  imageVector = Icons.Default.Lock,
                  contentDescription = null,
                  tint = AmberWarning,
                  modifier = Modifier.size(12.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text(
                  text = "LOCKED",
                  style = MaterialTheme.typography.labelSmall,
                  color = AmberWarning,
                )
              }
            }
          }
        }

        // Bottom telemetry strip when image loaded
        if (settings.hasImage) {
          Surface(
            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(8.dp),
            shape = RoundedCornerShape(10.dp),
            color = Color.Black.copy(alpha = 0.68f),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = settings.imageDisplayName.ifBlank { "overlay.png" },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
              )
              Spacer(Modifier.width(8.dp))
              Text(
                text =
                  "α ${OverlayTransformMath.opacityPercent(settings.opacity)}%  •  ${(settings.scale * 100).roundToInt()}%  •  ${settings.rotationDegrees.roundToInt()}°",
                style = MaterialTheme.typography.labelSmall,
                color = ElectricCyan,
              )
            }
          }
        }
      }

      if (settings.hasImage) {
        Spacer(Modifier.height(8.dp))
        Text(
          text =
            if (settings.isLocked) "Position locked: unlocks required to move or resize."
            else "Tip: Drag, pinch to zoom, and twist with 2 fingers right on this preview or on the live floating overlay.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }
}
