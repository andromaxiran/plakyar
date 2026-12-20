package com.example.vision

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.annotation.OptIn
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageProxy
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class PlateAnalysisOutput(
  val candidate: ParsedPlateCandidate?,
  val croppedPlateBitmap: Bitmap?,
)

class OfflinePlateAnalyzer {

  private val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)

  @OptIn(ExperimentalGetImage::class)
  suspend fun analyzeImageProxy(
    imageProxy: ImageProxy,
    captureCropBitmap: Boolean,
  ): PlateAnalysisOutput {
    val bitmap =
      withContext(Dispatchers.Default) {
        val raw = imageProxy.toBitmap()
        val rotated = rotateBitmap(raw, imageProxy.imageInfo.rotationDegrees.toFloat())
        if (rotated !== raw) raw.recycle()
        val cropped = cropCenterPlateRoi(rotated)
        if (cropped !== rotated) rotated.recycle()
        cropped
      }

    val candidate = recognizeBitmapText(bitmap)
    return if (captureCropBitmap) {
      PlateAnalysisOutput(candidate = candidate, croppedPlateBitmap = bitmap)
    } else {
      bitmap.recycle()
      PlateAnalysisOutput(candidate = candidate, croppedPlateBitmap = null)
    }
  }

  suspend fun analyzeGalleryUri(context: Context, uri: Uri): PlateAnalysisOutput {
    val bitmap =
      withContext(Dispatchers.IO) {
        context.contentResolver.openInputStream(uri)?.use { stream ->
          val opts = BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.ARGB_8888 }
          val decoded = BitmapFactory.decodeStream(stream, null, opts) ?: return@use null
          scaleDownIfNeeded(decoded, maxDimension = 1440)
        }
      } ?: return PlateAnalysisOutput(candidate = null, croppedPlateBitmap = null)

    val candidate = recognizeBitmapText(bitmap)
    val previewCrop =
      withContext(Dispatchers.Default) {
        if (bitmap.width > bitmap.height * 2.2f) {
          bitmap
        } else {
          cropCenterPlateRoi(bitmap)
        }
      }
    return PlateAnalysisOutput(candidate = candidate, croppedPlateBitmap = previewCrop)
  }

  private suspend fun recognizeBitmapText(bitmap: Bitmap): ParsedPlateCandidate? =
    suspendCoroutine { cont ->
      val inputImage = InputImage.fromBitmap(bitmap, 0)
      recognizer
        .process(inputImage)
        .addOnSuccessListener { visionText ->
          // Try full block text first, then individual lines for cleanest digit sequence
          val fullCandidate = PlateTextParser.parse(visionText.text)
          val lineCandidates =
            visionText.textBlocks
              .flatMap { it.lines }
              .mapNotNull { PlateTextParser.parse(it.text) }
          val best =
            (listOfNotNull(fullCandidate) + lineCandidates).maxByOrNull { it.confidence }
          cont.resume(best)
        }
        .addOnFailureListener { cont.resume(null) }
    }

  fun close() {
    recognizer.close()
  }

  private fun rotateBitmap(source: Bitmap, degrees: Float): Bitmap {
    if (degrees == 0f) return source
    val matrix = Matrix().apply { postRotate(degrees) }
    return Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
  }

  private fun cropCenterPlateRoi(source: Bitmap): Bitmap {
    val cropWidth = (source.width * 0.86f).toInt().coerceAtLeast(64)
    val cropHeight = (cropWidth / 3.2f).toInt().coerceIn(48, source.height)
    val left = ((source.width - cropWidth) / 2).coerceAtLeast(0)
    val top = ((source.height - cropHeight) / 2).coerceAtLeast(0)
    val safeW = cropWidth.coerceAtMost(source.width - left)
    val safeH = cropHeight.coerceAtMost(source.height - top)
    return Bitmap.createBitmap(source, left, top, safeW, safeH)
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
