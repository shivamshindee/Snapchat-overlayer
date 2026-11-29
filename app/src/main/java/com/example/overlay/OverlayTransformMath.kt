package com.example.overlay

import com.example.data.OverlaySettings
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Pure geometry and gesture transform calculations shared across the in-app preview stage,
 * full-screen WindowManager overlay, and final composite bitmap renderer.
 */
object OverlayTransformMath {

  data class OverlayGeometry(
    val centerX: Float,
    val centerY: Float,
    val drawWidth: Float,
    val drawHeight: Float,
    val rotationDegrees: Float,
    val alpha: Float,
  )

  fun computeGeometry(
    canvasWidth: Float,
    canvasHeight: Float,
    imageWidth: Int,
    imageHeight: Int,
    settings: OverlaySettings,
  ): OverlayGeometry {
    val safeCanvasW = max(1f, canvasWidth)
    val safeCanvasH = max(1f, canvasHeight)
    val safeImgW = max(1, imageWidth).toFloat()
    val safeImgH = max(1, imageHeight).toFloat()
    val aspectRatio = safeImgH / safeImgW

    val drawW = safeCanvasW * OverlaySettings.BASE_WIDTH_FRACTION * settings.scale
    val drawH = drawW * aspectRatio

    val centerX = (safeCanvasW / 2f) + (settings.offsetXFraction * safeCanvasW)
    val centerY = (safeCanvasH / 2f) + (settings.offsetYFraction * safeCanvasH)

    return OverlayGeometry(
      centerX = centerX,
      centerY = centerY,
      drawWidth = drawW,
      drawHeight = drawH,
      rotationDegrees = settings.rotationDegrees,
      alpha = settings.opacity.coerceIn(0f, 1f),
    )
  }

  fun applyGestureDelta(
    current: OverlaySettings,
    panDeltaX: Float,
    panDeltaY: Float,
    zoomFactor: Float,
    rotationDeltaDegrees: Float,
    canvasWidth: Float,
    canvasHeight: Float,
  ): OverlaySettings {
    if (current.isLocked) return current
    val safeW = max(1f, canvasWidth)
    val safeH = max(1f, canvasHeight)

    val nextOffsetX = current.offsetXFraction + (panDeltaX / safeW)
    val nextOffsetY = current.offsetYFraction + (panDeltaY / safeH)
    val nextScale = OverlaySettings.clampScale(current.scale * zoomFactor)
    val nextRotation = OverlaySettings.normalizeAngle(current.rotationDegrees + rotationDeltaDegrees)

    return current
      .copy(
        offsetXFraction = nextOffsetX,
        offsetYFraction = nextOffsetY,
        scale = nextScale,
        rotationDegrees = nextRotation,
      )
      .clamped()
  }

  fun resetPositionAndSize(current: OverlaySettings): OverlaySettings {
    return current.copy(
      offsetXFraction = 0f,
      offsetYFraction = 0f,
      scale = OverlaySettings.DEFAULT_SCALE,
      rotationDegrees = 0f,
    )
  }

  fun opacityPercent(opacity: Float): Int = (opacity.coerceIn(0f, 1f) * 100f).roundToInt()
}
