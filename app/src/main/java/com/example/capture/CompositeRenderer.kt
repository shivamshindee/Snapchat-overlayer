package com.example.capture

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.example.data.OverlaySettings
import com.example.overlay.OverlayTransformMath
import java.io.File
import java.io.FileOutputStream
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object CompositeRenderer {

  private const val SNAPCHAT_PACKAGE = "com.snapchat.android"

  fun renderComposite(
    screenBitmap: Bitmap,
    overlayBitmap: Bitmap?,
    settings: OverlaySettings,
  ): Bitmap {
    val output = Bitmap.createBitmap(screenBitmap.width, screenBitmap.height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(output)
    canvas.drawBitmap(screenBitmap, 0f, 0f, null)

    if (overlayBitmap != null && settings.opacity > 0.005f) {
      val geometry =
        OverlayTransformMath.computeGeometry(
          canvasWidth = screenBitmap.width.toFloat(),
          canvasHeight = screenBitmap.height.toFloat(),
          imageWidth = overlayBitmap.width,
          imageHeight = overlayBitmap.height,
          settings = settings,
        )

      val paint =
        Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
          alpha = (geometry.alpha * 255f).roundToInt().coerceIn(0, 255)
        }

      canvas.save()
      canvas.translate(geometry.centerX, geometry.centerY)
      canvas.rotate(geometry.rotationDegrees)
      val destRect =
        RectF(
          -geometry.drawWidth / 2f,
          -geometry.drawHeight / 2f,
          geometry.drawWidth / 2f,
          geometry.drawHeight / 2f,
        )
      canvas.drawBitmap(overlayBitmap, null, destRect, paint)
      canvas.restore()
    }

    return output
  }

  suspend fun loadOverlayBitmap(imagePath: String?): Bitmap? =
    withContext(Dispatchers.IO) {
      if (imagePath.isNullOrBlank()) return@withContext null
      val file = File(imagePath)
      if (!file.exists()) return@withContext null
      BitmapFactory.decodeFile(file.absolutePath)
    }

  suspend fun saveCompositeToCache(context: Context, composite: Bitmap): Result<File> =
    withContext(Dispatchers.IO) {
      runCatching {
        val dir = File(context.cacheDir, "composites").apply { mkdirs() }
        // Keep up to the 5 most recent composites in cache
        dir.listFiles()
          ?.sortedByDescending { it.lastModified() }
          ?.drop(4)
          ?.forEach { it.delete() }
        val file = File(dir, "ghostsnap_composite_${System.currentTimeMillis()}.png")
        FileOutputStream(file).use { out ->
          if (!composite.compress(Bitmap.CompressFormat.PNG, 100, out)) {
            throw IllegalStateException("Unable to encode composite PNG")
          }
        }
        file
      }
    }

  suspend fun saveCompositeToGallery(context: Context, filePath: String): Result<Uri> =
    withContext(Dispatchers.IO) {
      runCatching {
        val sourceFile = File(filePath)
        if (!sourceFile.exists()) {
          throw IllegalStateException("Composite image not found. Capture a composite first.")
        }
        val fileName = "GhostSnap_${System.currentTimeMillis()}.png"
        val resolver = context.contentResolver

        val values =
          ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
              put(
                MediaStore.Images.Media.RELATIVE_PATH,
                "${Environment.DIRECTORY_PICTURES}/GhostSnap",
              )
              put(MediaStore.Images.Media.IS_PENDING, 1)
            }
          }

        val uri =
          resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: throw IllegalStateException("Could not create MediaStore gallery entry.")

        resolver.openOutputStream(uri)?.use { out ->
          sourceFile.inputStream().use { input -> input.copyTo(out) }
        } ?: throw IllegalStateException("Could not open gallery output stream.")

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
          values.clear()
          values.put(MediaStore.Images.Media.IS_PENDING, 0)
          resolver.update(uri, values, null, null)
        }
        uri
      }
    }

  fun isSnapchatInstalled(context: Context): Boolean {
    return context.packageManager.getLaunchIntentForPackage(SNAPCHAT_PACKAGE) != null
  }

  fun launchSnapchat(context: Context): Boolean {
    val intent = context.packageManager.getLaunchIntentForPackage(SNAPCHAT_PACKAGE) ?: return false
    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    context.startActivity(intent)
    return true
  }

  fun buildShareIntent(context: Context, filePath: String, targetSnapchat: Boolean): Intent? {
    val file = File(filePath)
    if (!file.exists()) return null
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)

    val baseIntent =
      Intent(Intent.ACTION_SEND).apply {
        type = "image/png"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
      }

    if (targetSnapchat && isSnapchatInstalled(context)) {
      val snapIntent = Intent(baseIntent).apply { setPackage(SNAPCHAT_PACKAGE) }
      if (snapIntent.resolveActivity(context.packageManager) != null) {
        return snapIntent
      }
    }

    return Intent.createChooser(baseIntent, "Share GhostSnap Composite")
  }
}
