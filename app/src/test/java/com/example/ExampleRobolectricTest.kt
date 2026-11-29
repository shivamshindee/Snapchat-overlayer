package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.capture.CompositeRenderer
import com.example.data.OverlaySettings
import com.example.overlay.OverlayTransformMath
import com.example.ui.GhostSnapApp
import com.example.ui.GhostSnapUiState
import com.example.ui.theme.GhostSnapTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ExampleRobolectricTest {

  @get:Rule val composeTestRule = createComposeRule()

  @Test
  fun `app name matches GhostSnap Overlay`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("GhostSnap Overlay", appName)
  }

  @Test
  fun `gesture transforms respect lock and reset cleanly`() {
    val initial = OverlaySettings(imagePath = "/tmp/test.png", isLocked = false)
    val moved =
      OverlayTransformMath.applyGestureDelta(
        current = initial,
        panDeltaX = 100f,
        panDeltaY = -200f,
        zoomFactor = 1.5f,
        rotationDeltaDegrees = 45f,
        canvasWidth = 1000f,
        canvasHeight = 2000f,
      )
    assertEquals(0.1f, moved.offsetXFraction, 0.001f)
    assertEquals(-0.1f, moved.offsetYFraction, 0.001f)
    assertEquals(1.5f, moved.scale, 0.001f)
    assertEquals(45f, moved.rotationDegrees, 0.001f)

    val locked = moved.copy(isLocked = true)
    val ignoredWhenLocked =
      OverlayTransformMath.applyGestureDelta(
        current = locked,
        panDeltaX = 250f,
        panDeltaY = 250f,
        zoomFactor = 2.0f,
        rotationDeltaDegrees = 90f,
        canvasWidth = 1000f,
        canvasHeight = 2000f,
      )
    assertEquals(locked, ignoredWhenLocked)

    val reset = OverlayTransformMath.resetPositionAndSize(moved)
    assertEquals(0f, reset.offsetXFraction, 0.001f)
    assertEquals(0f, reset.offsetYFraction, 0.001f)
    assertEquals(OverlaySettings.DEFAULT_SCALE, reset.scale, 0.001f)
    assertEquals(0f, reset.rotationDegrees, 0.001f)
  }

  @Test
  @GraphicsMode(GraphicsMode.Mode.NATIVE)
  fun `composite renderer blends overlay onto screen bitmap`() {
    val screen = Bitmap.createBitmap(200, 400, Bitmap.Config.ARGB_8888).apply {
      eraseColor(Color.BLACK)
    }
    val overlay = Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888).apply {
      eraseColor(Color.CYAN)
    }
    val settings =
      OverlaySettings(
        imagePath = "/tmp/overlay.png",
        imageWidth = 100,
        imageHeight = 100,
        opacity = 0.5f,
      )

    val composite = CompositeRenderer.renderComposite(screen, overlay, settings)
    assertEquals(200, composite.width)
    assertEquals(400, composite.height)
    // Center pixel should be blended cyan over black (non-black)
    val centerPixel = composite.getPixel(100, 200)
    assertNotEquals(Color.BLACK, centerPixel)
  }

  @Test
  @Config(qualifiers = "w360dp-h780dp")
  fun `compact phone layout shows core GhostSnap controls`() {
    var selectClicked = false
    composeTestRule.setContent {
      GhostSnapTheme {
        GhostSnapApp(
          uiState = GhostSnapUiState(),
          onSelectImageClick = { selectClicked = true },
          onRemoveImageClick = {},
          onStartOverlayClick = {},
          onStopOverlayClick = {},
          onToggleVisibilityClick = {},
          onOpacityChange = {},
          onScaleChange = {},
          onStepScale = {},
          onRotationChange = {},
          onRotate90Click = {},
          onToggleLockClick = {},
          onResetTransformClick = {},
          onPreviewGesture = { _, _, _, _, _, _ -> },
          onLaunchSnapchatClick = {},
          onCaptureCompositeClick = {},
          onStopCaptureClick = {},
          onArmCaptureConsent = {},
          onCaptureNowConsent = {},
          onDismissCaptureConsent = {},
          onSaveCompositeToGallery = {},
          onShareCompositeToSnapchat = {},
          onShareCompositeGeneral = {},
          onViewLastComposite = {},
          onDismissCompositeDialog = {},
          onOpenPermissionsSheet = {},
          onDismissPermissionsSheet = {},
          onGrantOverlayPermissionClick = {},
          onGrantNotificationPermissionClick = {},
          onClearFeedback = {},
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("logo_header").assertIsDisplayed()
    composeTestRule.onNodeWithTag("select_image_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("select_image_button").performClick()
    assertEquals(true, selectClicked)
  }

  @Test
  @Config(qualifiers = "w840dp-h900dp")
  fun `tablet wide layout displays two-pane controls without clipping`() {
    composeTestRule.setContent {
      GhostSnapTheme {
        GhostSnapApp(
          uiState =
            GhostSnapUiState(
              settings =
                OverlaySettings(
                  imagePath = "/tmp/sample.png",
                  imageDisplayName = "pose_ref.png",
                  imageWidth = 512,
                  imageHeight = 512,
                )
            ),
          onSelectImageClick = {},
          onRemoveImageClick = {},
          onStartOverlayClick = {},
          onStopOverlayClick = {},
          onToggleVisibilityClick = {},
          onOpacityChange = {},
          onScaleChange = {},
          onStepScale = {},
          onRotationChange = {},
          onRotate90Click = {},
          onToggleLockClick = {},
          onResetTransformClick = {},
          onPreviewGesture = { _, _, _, _, _, _ -> },
          onLaunchSnapchatClick = {},
          onCaptureCompositeClick = {},
          onStopCaptureClick = {},
          onArmCaptureConsent = {},
          onCaptureNowConsent = {},
          onDismissCaptureConsent = {},
          onSaveCompositeToGallery = {},
          onShareCompositeToSnapchat = {},
          onShareCompositeGeneral = {},
          onViewLastComposite = {},
          onDismissCompositeDialog = {},
          onOpenPermissionsSheet = {},
          onDismissPermissionsSheet = {},
          onGrantOverlayPermissionClick = {},
          onGrantNotificationPermissionClick = {},
          onClearFeedback = {},
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("change_image_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("remove_image_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("opacity_slider").assertIsDisplayed()
    composeTestRule.onNodeWithTag("launch_snapchat_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("capture_composite_button").assertIsDisplayed()
  }
}
