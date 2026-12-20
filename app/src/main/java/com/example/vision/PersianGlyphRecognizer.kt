package com.example.vision

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.domain.model.PlateLetter
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sqrt
import org.opencv.android.Utils
import org.opencv.core.Core
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.MatOfPoint
import org.opencv.core.Rect
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc

data class GlyphMatch(
  val value: String,
  val score: Float,
)

/**
 * Pure-OpenCV Persian digit (۰-۹) and plate letter recognizer.
 * Generates normalized glyph templates from bundled Persian fonts and matches segmented
 * binary character patches via normalized cross-correlation, spatial zoning, and shape priors.
 */
class PersianGlyphRecognizer(context: Context) {

  private data class GlyphTemplate(
    val label: String,
    val mat: Mat, // 28x40 CV_8UC1 (0 or 255)
    val zoning: FloatArray, // 20-dim L2-normalized spatial density vector
    val aspectRatio: Float,
    val hasHole: Boolean,
  )

  private val digitTemplates = mutableListOf<GlyphTemplate>()
  private val letterTemplates = mutableListOf<GlyphTemplate>()

  init {
    val vazirTypeface = runCatching {
      ResourcesCompat.getFont(context, R.font.vazirmatn)
    }.getOrNull()

    val typefaces = buildList {
      if (vazirTypeface != null) {
        add(Typeface.create(vazirTypeface, Typeface.BOLD))
      }
      add(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD))
      add(Typeface.create(Typeface.SERIF, Typeface.BOLD))
    }

    val digits = listOf(
      "0" to "۰",
      "1" to "۱",
      "2" to "۲",
      "3" to "۳",
      "4" to "۴",
      "5" to "۵",
      "6" to "۶",
      "7" to "۷",
      "8" to "۸",
      "9" to "۹",
    )

    val dilateKernel = Imgproc.getStructuringElement(Imgproc.MORPH_RECT, Size(2.0, 2.0))
    try {
      for ((ascii, persianChar) in digits) {
        for (tf in typefaces) {
          renderGlyphToNormalizedMat(persianChar, tf)?.let { (baseMat, aspect) ->
            digitTemplates += buildTemplate(ascii, baseMat, aspect)
            // Morphological bold variant for glare/blur robustness
            val dilated = Mat()
            Imgproc.dilate(baseMat, dilated, dilateKernel)
            digitTemplates += buildTemplate(ascii, dilated, aspect)
          }
        }
      }

      // Common Iranian plate letters
      val plateLetters = listOf(
        PlateLetter.ALEF,
        PlateLetter.BE,
        PlateLetter.PE,
        PlateLetter.TE,
        PlateLetter.SE,
        PlateLetter.JIM,
        PlateLetter.DAL,
        PlateLetter.SIN,
        PlateLetter.SHIN,
        PlateLetter.SAD,
        PlateLetter.TA,
        PlateLetter.EYN,
        PlateLetter.FE,
        PlateLetter.GHAF,
        PlateLetter.KAF,
        PlateLetter.GAF,
        PlateLetter.LAM,
        PlateLetter.MIM,
        PlateLetter.NUN,
        PlateLetter.VAV,
        PlateLetter.HE,
        PlateLetter.YE,
      )

      for (letter in plateLetters) {
        val glyphText = if (letter == PlateLetter.HE) "ه" else letter.symbol
        for (tf in typefaces.take(2)) {
          renderGlyphToNormalizedMat(glyphText, tf)?.let { (baseMat, aspect) ->
            letterTemplates += buildTemplate(letter.symbol, baseMat, aspect)
          }
        }
      }
    } finally {
      dilateKernel.release()
    }
  }

  fun recognizeDigit(binaryPatch: Mat, rawAspectRatio: Float): GlyphMatch {
    val norm = normalizePatch(binaryPatch)
    val zoning = computeZoning(norm)
    val hasHole = detectClosedLoop(norm)
    val topBottomRatio = computeTopBottomInkRatio(norm)
    val fillRatio = Core.countNonZero(norm).toFloat() / (TEMPLATE_W * TEMPLATE_H).toFloat()

    // Fast structural override for very thin '1' or tiny dot '0'
    val bestByScore = mutableMapOf<String, Float>()
    val resultMat = Mat(1, 1, CvType.CV_32FC1)
    try {
      for (tpl in digitTemplates) {
        Imgproc.matchTemplate(norm, tpl.mat, resultMat, Imgproc.TM_CCOEFF_NORMED)
        val ncc = ((resultMat.get(0, 0)?.get(0)?.toFloat() ?: 0f) + 1f) * 0.5f
        val zoneSim = cosineSimilarity(zoning, tpl.zoning)
        var score = (ncc * 0.62f) + (zoneSim * 0.38f)

        // Domain-specific shape priors for Iranian plate numerals
        when (tpl.label) {
          "1" -> {
            if (rawAspectRatio < 0.45f) score += 0.16f
            else if (rawAspectRatio > 0.68f) score -= 0.15f
          }
          "0" -> {
            if (fillRatio > 0.55f && rawAspectRatio > 0.6f) score += 0.08f
            if (rawAspectRatio < 0.42f) score -= 0.15f
          }
          "7" -> {
            if (topBottomRatio > 1.25f) score += 0.14f
            else if (topBottomRatio < 0.85f) score -= 0.18f
          }
          "8" -> {
            if (topBottomRatio < 0.82f) score += 0.14f
            else if (topBottomRatio > 1.22f) score -= 0.18f
          }
          "5" -> {
            if (hasHole && topBottomRatio < 1.15f) score += 0.12f
          }
          "9" -> {
            if (hasHole && topBottomRatio > 1.05f) score += 0.12f
          }
        }

        val prev = bestByScore[tpl.label] ?: Float.NEGATIVE_INFINITY
        if (score > prev) bestByScore[tpl.label] = score
      }
    } finally {
      resultMat.release()
      norm.release()
    }

    val winner = bestByScore.maxByOrNull { it.value }
    return GlyphMatch(
      value = winner?.key ?: "1",
      score = (winner?.value ?: 0f).coerceIn(0f, 1f),
    )
  }

  fun recognizeLetter(binaryPatch: Mat): GlyphMatch {
    val norm = normalizePatch(binaryPatch)
    val zoning = computeZoning(norm)
    val bestByScore = mutableMapOf<String, Float>()
    val resultMat = Mat(1, 1, CvType.CV_32FC1)
    try {
      for (tpl in letterTemplates) {
        Imgproc.matchTemplate(norm, tpl.mat, resultMat, Imgproc.TM_CCOEFF_NORMED)
        val ncc = ((resultMat.get(0, 0)?.get(0)?.toFloat() ?: 0f) + 1f) * 0.5f
        val zoneSim = cosineSimilarity(zoning, tpl.zoning)
        val score = (ncc * 0.6f) + (zoneSim * 0.4f)
        val prev = bestByScore[tpl.label] ?: Float.NEGATIVE_INFINITY
        if (score > prev) bestByScore[tpl.label] = score
      }
    } finally {
      resultMat.release()
      norm.release()
    }
    val winner = bestByScore.maxByOrNull { it.value }
    return GlyphMatch(
      value = winner?.key ?: PlateLetter.BE.symbol,
      score = (winner?.value ?: 0f).coerceIn(0f, 1f),
    )
  }

  fun release() {
    digitTemplates.forEach { it.mat.release() }
    letterTemplates.forEach { it.mat.release() }
    digitTemplates.clear()
    letterTemplates.clear()
  }

  private fun buildTemplate(label: String, mat: Mat, aspectRatio: Float): GlyphTemplate {
    return GlyphTemplate(
      label = label,
      mat = mat,
      zoning = computeZoning(mat),
      aspectRatio = aspectRatio,
      hasHole = detectClosedLoop(mat),
    )
  }

  private fun renderGlyphToNormalizedMat(text: String, typeface: Typeface): Pair<Mat, Float>? {
    val canvasSize = 96
    val bmp = Bitmap.createBitmap(canvasSize, canvasSize, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    canvas.drawColor(Color.BLACK)

    val paint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 68f
        this.typeface = typeface
        textAlign = Paint.Align.CENTER
      }
    val fm = paint.fontMetrics
    val baseline = (canvasSize / 2f) - ((fm.ascent + fm.descent) / 2f)
    canvas.drawText(text, canvasSize / 2f, baseline, paint)

    val rgba = Mat()
    val gray = Mat()
    val bin = Mat()
    val points = MatOfPoint()
    return try {
      Utils.bitmapToMat(bmp, rgba)
      Imgproc.cvtColor(rgba, gray, Imgproc.COLOR_RGBA2GRAY)
      Imgproc.threshold(gray, bin, 90.0, 255.0, Imgproc.THRESH_BINARY)
      Core.findNonZero(bin, points)
      if (points.empty()) return null
      val box: Rect = Imgproc.boundingRect(points)
      if (box.width <= 2 || box.height <= 2) return null

      val cropped = Mat(bin, box)
      val aspect = box.width.toFloat() / max(1, box.height).toFloat()
      val resized = normalizePatch(cropped)
      cropped.release()
      resized to aspect
    } finally {
      points.release()
      bin.release()
      gray.release()
      rgba.release()
      bmp.recycle()
    }
  }

  private fun normalizePatch(patch: Mat): Mat {
    val padded = Mat.zeros(TEMPLATE_H, TEMPLATE_W, CvType.CV_8UC1)
    val srcW = patch.cols().coerceAtLeast(1)
    val srcH = patch.rows().coerceAtLeast(1)
    val scale = minOf((TEMPLATE_W - 4).toFloat() / srcW, (TEMPLATE_H - 4).toFloat() / srcH)
    val targetW = (srcW * scale).toInt().coerceIn(1, TEMPLATE_W - 2)
    val targetH = (srcH * scale).toInt().coerceIn(1, TEMPLATE_H - 2)

    val resized = Mat()
    val bin = Mat()
    try {
      Imgproc.resize(patch, resized, Size(targetW.toDouble(), targetH.toDouble()), 0.0, 0.0, Imgproc.INTER_AREA)
      Imgproc.threshold(resized, bin, 127.0, 255.0, Imgproc.THRESH_BINARY)
      val offsetX = (TEMPLATE_W - targetW) / 2
      val offsetY = (TEMPLATE_H - targetH) / 2
      val roi = padded.submat(offsetY, offsetY + targetH, offsetX, offsetX + targetW)
      bin.copyTo(roi)
      roi.release()
    } finally {
      bin.release()
      resized.release()
    }
    return padded
  }

  private fun computeZoning(norm: Mat): FloatArray {
    val cols = 4
    val rows = 5
    val cellW = TEMPLATE_W / cols
    val cellH = TEMPLATE_H / rows
    val vec = FloatArray(cols * rows)
    var normSq = 0f

    for (r in 0 until rows) {
      for (c in 0 until cols) {
        val cell = norm.submat(r * cellH, (r + 1) * cellH, c * cellW, (c + 1) * cellW)
        val count = Core.countNonZero(cell).toFloat()
        cell.release()
        val v = count / (cellW * cellH).toFloat()
        vec[r * cols + c] = v
        normSq += v * v
      }
    }
    val mag = sqrt(normSq.toDouble()).toFloat()
    if (mag > 1e-5f) {
      for (i in vec.indices) vec[i] /= mag
    }
    return vec
  }

  private fun detectClosedLoop(norm: Mat): Boolean {
    val contours = mutableListOf<MatOfPoint>()
    val hierarchy = Mat()
    return try {
      Imgproc.findContours(norm.clone(), contours, hierarchy, Imgproc.RETR_CCOMP, Imgproc.CHAIN_APPROX_SIMPLE)
      if (hierarchy.empty()) return false
      // Any contour with a parent (hierarchy[3] != -1) is an interior hole
      for (i in 0 until hierarchy.cols()) {
        val h = hierarchy.get(0, i)
        if (h != null && h[3] >= 0) {
          val area = Imgproc.contourArea(contours[i])
          if (area >= 12.0) return true
        }
      }
      false
    } finally {
      contours.forEach { it.release() }
      hierarchy.release()
    }
  }

  private fun computeTopBottomInkRatio(norm: Mat): Float {
    val mid = TEMPLATE_H / 2
    val top = norm.submat(0, mid, 0, TEMPLATE_W)
    val bottom = norm.submat(mid, TEMPLATE_H, 0, TEMPLATE_W)
    val topInk = Core.countNonZero(top).toFloat() + 1f
    val bottomInk = Core.countNonZero(bottom).toFloat() + 1f
    top.release()
    bottom.release()
    return topInk / bottomInk
  }

  private fun cosineSimilarity(a: FloatArray, b: FloatArray): Float {
    var dot = 0f
    for (i in a.indices) dot += a[i] * b[i]
    return dot.coerceIn(0f, 1f)
  }

  companion object {
    private const val TEMPLATE_W = 28
    private const val TEMPLATE_H = 40
  }
}
