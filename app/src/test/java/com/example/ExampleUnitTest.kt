package com.example

import com.example.data.OverlaySettings
import com.example.overlay.OverlayTransformMath
import org.junit.Assert.assertEquals
import org.junit.Test

class ExampleUnitTest {

  @Test
  fun `overlay geometry and clamping behave deterministically`() {
    val settings =
      OverlaySettings(
        imagePath = "/tmp/ref.png",
        imageWidth = 1000,
        imageHeight = 2000,
        offsetXFraction = 0.25f,
        offsetYFraction = -0.25f,
        scale = 1.5f,
        rotationDegrees = 270f,
        opacity = 0.8f,
      ).clamped()

    assertEquals(-90f, settings.rotationDegrees, 0.001f)

    val geom =
      OverlayTransformMath.computeGeometry(
        canvasWidth = 1000f,
        canvasHeight = 2000f,
        imageWidth = 1000,
        imageHeight = 2000,
        settings = settings,
      )
    assertEquals(750f, geom.centerX, 0.01f)
    assertEquals(500f, geom.centerY, 0.01f)
    assertEquals(1000f * OverlaySettings.BASE_WIDTH_FRACTION * 1.5f, geom.drawWidth, 0.01f)
    assertEquals(geom.drawWidth * 2f, geom.drawHeight, 0.01f)
  }
}
