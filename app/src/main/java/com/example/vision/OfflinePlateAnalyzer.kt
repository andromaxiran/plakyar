package com.example.vision

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.annotation.OptIn
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageProxy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class PlateAnalysisOutput(
  val candidate: ParsedPlateCandidate?,
  val croppedPlateBitmap: Bitmap?,
)

class OfflinePlateAnalyzer(context: Context) {

  private val detector = OpenCvPlateDetector(context.applicationContext)

  fun warmUp() {
    detector.ensureInitialized()
  }

  /**
   * Synchronous background-thread analyzer designed to run directly on CameraX's single-thread
   * analysisExecutor so CameraX backpressure stays smooth and camera buffers close immediately.
   */
  @OptIn(ExperimentalGetImage::class)
  fun analyzeImageProxySync(
    imageProxy: ImageProxy,
    captureCropBitmap: Boolean,
  ): PlateAnalysisOutput {
    val rotated: Bitmap =
      try {
        val raw = imageProxy.toBitmap()
        val rot = rotateBitmap(raw, imageProxy.imageInfo.rotationDegrees.toFloat())
        if (rot !== raw) raw.recycle()
        rot
      } finally {
        imageProxy.close()
      }

    return try {
      detector.detectAndRead(
        sourceBitmap = rotated,
        restrictToCenterBand = true,
        returnCroppedPreview = captureCropBitmap,
      )
    } finally {
      rotated.recycle()
    }
  }

  suspend fun analyzeGalleryUri(context: Context, uri: Uri): PlateAnalysisOutput =
    withContext(Dispatchers.IO) {
      val bitmap =
        context.contentResolver.openInputStream(uri)?.use { stream ->
          val opts = BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.ARGB_8888 }
          val decoded = BitmapFactory.decodeStream(stream, null, opts) ?: return@use null
          scaleDownIfNeeded(decoded, maxDimension = 1440)
        } ?: return@withContext PlateAnalysisOutput(candidate = null, croppedPlateBitmap = null)

      try {
        withContext(Dispatchers.Default) {
          detector.detectAndRead(
            sourceBitmap = bitmap,
            restrictToCenterBand = false,
            returnCroppedPreview = true,
          )
        }
      } finally {
        bitmap.recycle()
      }
    }

  fun close() {
    detector.close()
  }

  private fun rotateBitmap(source: Bitmap, degrees: Float): Bitmap {
    if (degrees == 0f) return source
    val matrix = Matrix().apply { postRotate(degrees) }
    return Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
  }

  private fun scaleDownIfNeeded(source: Bitmap, maxDimension: Int): Bitmap {
    val largest = maxOf(source.width, source.height)
    if (largest <= maxDimension) return source
    val ratio = maxDimension.toFloat() / largest.toFloat()
    val w = (source.width * ratio).toInt().coerceAtLeast(1)
    val h = (source.height * ratio).toInt().coerceAtLeast(1)
    val scaled = Bitmap.createScaledBitmap(source, w, h, true)
    if (scaled !== source) source.recycle()
    return scaled
  }
}
