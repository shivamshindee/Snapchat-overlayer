package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

private val Context.overlayDataStore: DataStore<Preferences> by
  preferencesDataStore(name = "ghostsnap_overlay_prefs")

class OverlayPreferencesRepository(private val context: Context) {

  private object Keys {
    val IMAGE_PATH = stringPreferencesKey("image_path")
    val IMAGE_NAME = stringPreferencesKey("image_name")
    val IMAGE_WIDTH = intPreferencesKey("image_width")
    val IMAGE_HEIGHT = intPreferencesKey("image_height")
    val OFFSET_X = floatPreferencesKey("offset_x_fraction")
    val OFFSET_Y = floatPreferencesKey("offset_y_fraction")
    val SCALE = floatPreferencesKey("scale")
    val ROTATION = floatPreferencesKey("rotation_degrees")
    val OPACITY = floatPreferencesKey("opacity")
    val IS_LOCKED = booleanPreferencesKey("is_locked")
    val IS_VISIBLE = booleanPreferencesKey("is_overlay_visible")
    val LAST_COMPOSITE_PATH = stringPreferencesKey("last_composite_path")
  }

  val settingsFlow: Flow<OverlaySettings> =
    context.overlayDataStore.data.map { prefs ->
      val rawPath = prefs[Keys.IMAGE_PATH]
      val validPath = rawPath?.takeIf { File(it).exists() }
      val rawComposite = prefs[Keys.LAST_COMPOSITE_PATH]
      val validComposite = rawComposite?.takeIf { File(it).exists() }
      OverlaySettings(
          imagePath = validPath,
          imageDisplayName = prefs[Keys.IMAGE_NAME].orEmpty(),
          imageWidth = prefs[Keys.IMAGE_WIDTH] ?: 0,
          imageHeight = prefs[Keys.IMAGE_HEIGHT] ?: 0,
          offsetXFraction = prefs[Keys.OFFSET_X] ?: 0f,
          offsetYFraction = prefs[Keys.OFFSET_Y] ?: 0f,
          scale = prefs[Keys.SCALE] ?: OverlaySettings.DEFAULT_SCALE,
          rotationDegrees = prefs[Keys.ROTATION] ?: 0f,
          opacity = prefs[Keys.OPACITY] ?: OverlaySettings.DEFAULT_OPACITY,
          isLocked = prefs[Keys.IS_LOCKED] ?: false,
          isOverlayVisible = prefs[Keys.IS_VISIBLE] ?: true,
          lastCompositePath = validComposite,
        )
        .clamped()
    }

  suspend fun saveSettings(settings: OverlaySettings) {
    val safe = settings.clamped()
    context.overlayDataStore.edit { prefs ->
      if (safe.imagePath != null) {
        prefs[Keys.IMAGE_PATH] = safe.imagePath
      } else {
        prefs.remove(Keys.IMAGE_PATH)
      }
      prefs[Keys.IMAGE_NAME] = safe.imageDisplayName
      prefs[Keys.IMAGE_WIDTH] = safe.imageWidth
      prefs[Keys.IMAGE_HEIGHT] = safe.imageHeight
      prefs[Keys.OFFSET_X] = safe.offsetXFraction
      prefs[Keys.OFFSET_Y] = safe.offsetYFraction
      prefs[Keys.SCALE] = safe.scale
      prefs[Keys.ROTATION] = safe.rotationDegrees
      prefs[Keys.OPACITY] = safe.opacity
      prefs[Keys.IS_LOCKED] = safe.isLocked
      prefs[Keys.IS_VISIBLE] = safe.isOverlayVisible
      if (safe.lastCompositePath != null) {
        prefs[Keys.LAST_COMPOSITE_PATH] = safe.lastCompositePath
      } else {
        prefs.remove(Keys.LAST_COMPOSITE_PATH)
      }
    }
  }

  suspend fun importOverlayImage(uri: Uri): Result<OverlaySettings> =
    withContext(Dispatchers.IO) {
      runCatching {
        val mimeType = context.contentResolver.getType(uri)?.lowercase().orEmpty()
        val supportedMimes = setOf("image/jpeg", "image/jpg", "image/png", "image/webp")
        val displayName = queryDisplayName(uri) ?: "overlay_image.png"
        val ext = displayName.substringAfterLast('.', "").lowercase()
        val supportedExts = setOf("jpg", "jpeg", "png", "webp")
        if (mimeType.isNotEmpty() && mimeType !in supportedMimes && ext !in supportedExts) {
          throw IllegalArgumentException("Unsupported format. Please select JPG, PNG, or WEBP.")
        }

        val decoded = decodeBitmapFromUri(uri, maxDimension = 2048)
          ?: throw IllegalStateException("Could not decode the selected image.")

        val assetDir = File(context.filesDir, "overlay_assets").apply { mkdirs() }
        assetDir.listFiles()?.forEach { it.delete() }
        val targetFile = File(assetDir, "active_overlay_${System.currentTimeMillis()}.png")

        FileOutputStream(targetFile).use { out ->
          // Save lossless PNG internally so PNG/WEBP transparency and orientation are preserved
          if (!decoded.compress(Bitmap.CompressFormat.PNG, 100, out)) {
            throw IllegalStateException("Failed to persist overlay image.")
          }
        }

        val width = decoded.width
        val height = decoded.height
        decoded.recycle()

        val updated =
          OverlaySettings(
            imagePath = targetFile.absolutePath,
            imageDisplayName = displayName,
            imageWidth = width,
            imageHeight = height,
            offsetXFraction = 0f,
            offsetYFraction = 0f,
            scale = OverlaySettings.DEFAULT_SCALE,
            rotationDegrees = 0f,
            opacity = OverlaySettings.DEFAULT_OPACITY,
            isLocked = false,
            isOverlayVisible = true,
          )
        saveSettings(updated)
        updated
      }
    }

  suspend fun removeOverlayImage() {
    withContext(Dispatchers.IO) {
      val assetDir = File(context.filesDir, "overlay_assets")
      assetDir.listFiles()?.forEach { it.delete() }
    }
    context.overlayDataStore.edit { prefs ->
      prefs.remove(Keys.IMAGE_PATH)
      prefs.remove(Keys.IMAGE_NAME)
      prefs.remove(Keys.IMAGE_WIDTH)
      prefs.remove(Keys.IMAGE_HEIGHT)
      prefs[Keys.OFFSET_X] = 0f
      prefs[Keys.OFFSET_Y] = 0f
      prefs[Keys.SCALE] = OverlaySettings.DEFAULT_SCALE
      prefs[Keys.ROTATION] = 0f
      prefs[Keys.IS_LOCKED] = false
    }
  }

  private fun queryDisplayName(uri: Uri): String? {
    return runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
          ?.use { cursor ->
            if (cursor.moveToFirst()) {
              val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
              if (idx >= 0) cursor.getString(idx) else null
            } else null
          }
      }
      .getOrNull()
  }

  private fun decodeBitmapFromUri(uri: Uri, maxDimension: Int): Bitmap? {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
      val source = ImageDecoder.createSource(context.contentResolver, uri)
      ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        val w = info.size.width
        val h = info.size.height
        val longest = max(w, h)
        if (longest > maxDimension && longest > 0) {
          val ratio = maxDimension.toFloat() / longest.toFloat()
          decoder.setTargetSize(
            max(1, (w * ratio).roundToInt()),
            max(1, (h * ratio).roundToInt()),
          )
        }
      }
    } else {
      val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
      context.contentResolver.openInputStream(uri)?.use { stream ->
        BitmapFactory.decodeStream(stream, null, bounds)
      }
      val longest = max(bounds.outWidth, bounds.outHeight)
      var sampleSize = 1
      while (longest / sampleSize > maxDimension) {
        sampleSize *= 2
      }
      val decodeOpts =
        BitmapFactory.Options().apply {
          inSampleSize = sampleSize
          inPreferredConfig = Bitmap.Config.ARGB_8888
        }
      context.contentResolver.openInputStream(uri)?.use { stream ->
        BitmapFactory.decodeStream(stream, null, decodeOpts)
      }
    }
  }
}
