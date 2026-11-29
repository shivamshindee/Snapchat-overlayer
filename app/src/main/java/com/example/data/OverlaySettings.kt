package com.example.data

import kotlin.math.max
import kotlin.math.min

/**
 * Persisted configuration and runtime state for the floating overlay image.
 *
 * Positions are stored as normalized fractions of the overlay canvas so transforms stay
 * proportional across the in-app preview stage, full-screen floating overlay, screen rotations,
 * and final composite rendering.
 */
data class OverlaySettings(
  val imagePath: String? = null,
  val imageDisplayName: String = "",
  val imageWidth: Int = 0,
  val imageHeight: Int = 0,
  val offsetXFraction: Float = 0f,
  val offsetYFraction: Float = 0f,
  val scale: Float = DEFAULT_SCALE,
  val rotationDegrees: Float = 0f,
  val opacity: Float = DEFAULT_OPACITY,
  val isLocked: Boolean = false,
  val isOverlayVisible: Boolean = true,
  val lastCompositePath: String? = null,
) {
  val hasImage: Boolean
    get() = !imagePath.isNullOrBlank()

  fun clamped(): OverlaySettings =
    copy(
      offsetXFraction = offsetXFraction.coerceIn(-0.48f, 0.48f),
      offsetYFraction = offsetYFraction.coerceIn(-0.48f, 0.48f),
      scale = scale.coerceIn(MIN_SCALE, MAX_SCALE),
      rotationDegrees = normalizeAngle(rotationDegrees),
      opacity = opacity.coerceIn(0f, 1f),
    )

  companion object {
    const val MIN_SCALE = 0.25f
    const val MAX_SCALE = 3.25f
    const val DEFAULT_SCALE = 1.0f
    const val DEFAULT_OPACITY = 0.75f
    const val BASE_WIDTH_FRACTION = 0.58f

    fun normalizeAngle(angle: Float): Float {
      var a = angle % 360f
      if (a > 180f) a -= 360f
      if (a < -180f) a += 360f
      return a
    }

    fun clampScale(value: Float): Float = max(MIN_SCALE, min(MAX_SCALE, value))
  }
}
