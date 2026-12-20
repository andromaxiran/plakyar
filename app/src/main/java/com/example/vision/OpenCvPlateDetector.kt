package com.example.vision

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import com.example.domain.model.IranianPlate
import com.example.domain.model.PlateCategory
import com.example.domain.model.PlateLetter
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import org.opencv.android.OpenCVLoader
import org.opencv.android.Utils
import org.opencv.core.Core
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.MatOfPoint
import org.opencv.core.MatOfPoint2f
import org.opencv.core.Point
import org.opencv.core.Rect
import org.opencv.core.Scalar
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc

/**
 * OpenCV-powered Iranian license plate localizer, deskewer, character segmenter,
 * and Persian numeral/letter recognizer.
 */
class OpenCvPlateDetector(context: Context) {

  private val appContext = context.applicationContext
  private var recognizer: PersianGlyphRecognizer? = null

  @Volatile
  private var isOpenCvReady = false

  fun ensureInitialized(): Boolean {
    if (isOpenCvReady) return true
    synchronized(this) {
      if (isOpenCvReady) return true
      val loaded = runCatching { OpenCVLoader.initLocal() }.getOrDefault(false)
      if (loaded) {
        recognizer = PersianGlyphRecognizer(appContext)
        isOpenCvReady = true
        Log.i(TAG, "OpenCV initialized via initLocal()")
      } else {
        Log.e(TAG, "OpenCVLoader.initLocal() failed")
      }
      return isOpenCvReady
    }
  }

  /**
   * Analyzes a camera frame or gallery bitmap.
   * @param sourceBitmap Input image (already upright).
   * @param restrictToCenterBand True for live camera preview (searches expanded center band around reticle); false for gallery photos.
   * @param returnCroppedPreview True when capturing/locking a frame to display the cropped plate in UI.
   */
  fun detectAndRead(
    sourceBitmap: Bitmap,
    restrictToCenterBand: Boolean,
    returnCroppedPreview: Boolean,
  ): PlateAnalysisOutput {
    if (!ensureInitialized()) {
      return PlateAnalysisOutput(candidate = null, croppedPlateBitmap = null)
    }
    val glyphRecognizer = recognizer ?: return PlateAnalysisOutput(null, null)

    val rgbaFull = Mat()
    val rgbFull = Mat()
    var searchMat: Mat? = null
    var croppedPlateMat: Mat? = null

    return try {
      Utils.bitmapToMat(sourceBitmap, rgbaFull)
      Imgproc.cvtColor(rgbaFull, rgbFull, Imgproc.COLOR_RGBA2RGB)

      // Downscale very large images for fast real-time processing while keeping plate crisp
      val working = downscaleIfNeeded(rgbFull, maxWidth = 960)
      searchMat =
        if (restrictToCenterBand) {
          val h = working.rows()
          val w = working.cols()
          val top = (h * 0.20).toInt().coerceAtLeast(0)
          val bottom = (h * 0.78).toInt().coerceAtMost(h)
          val left = (w * 0.03).toInt().coerceAtLeast(0)
          val right = (w * 0.97).toInt().coerceAtMost(w)
          Mat(working, Rect(left, top, (right - left).coerceAtLeast(32), (bottom - top).coerceAtLeast(32)))
        } else {
          working.clone()
        }

      if (working !== rgbFull) working.release()

      val located = locateBestPlateCrop(searchMat)
      croppedPlateMat = located.plateMat

      val normalizedPlate = Mat()
      Imgproc.resize(
        croppedPlateMat,
        normalizedPlate,
        Size(NORM_W.toDouble(), NORM_H.toDouble()),
        0.0,
        0.0,
        Imgproc.INTER_CUBIC,
      )

      val candidate = readNormalizedPlate(normalizedPlate, located.foundByDetector, glyphRecognizer)

      val previewBitmap =
        if (returnCroppedPreview) {
          val outBmp = Bitmap.createBitmap(NORM_W, NORM_H, Bitmap.Config.ARGB_8888)
          val rgbaOut = Mat()
          Imgproc.cvtColor(normalizedPlate, rgbaOut, Imgproc.COLOR_RGB2RGBA)
          Utils.matToBitmap(rgbaOut, outBmp)
          rgbaOut.release()
          outBmp
        } else {
          null
        }

      normalizedPlate.release()
      PlateAnalysisOutput(candidate = candidate, croppedPlateBitmap = previewBitmap)
    } catch (t: Throwable) {
      Log.e(TAG, "OpenCV plate analysis error", t)
      PlateAnalysisOutput(candidate = null, croppedPlateBitmap = null)
    } finally {
      croppedPlateMat?.release()
      searchMat?.release()
      rgbFull.release()
      rgbaFull.release()
    }
  }

  private data class LocatedPlate(
    val plateMat: Mat,
    val foundByDetector: Boolean,
  )

  private fun locateBestPlateCrop(searchRgb: Mat): LocatedPlate {
    val hsv = Mat()
    val gray = Mat()
    try {
      Imgproc.cvtColor(searchRgb, hsv, Imgproc.COLOR_RGB2HSV)
      Imgproc.cvtColor(searchRgb, gray, Imgproc.COLOR_RGB2GRAY)

      val blueCandidate = findByBlueIranStrip(searchRgb, hsv, gray)
      val edgeCandidate = findByMorphologicalEdges(searchRgb, gray)

      val winner =
        when {
          blueCandidate != null && edgeCandidate != null -> {
            if (blueCandidate.second >= edgeCandidate.second) {
              edgeCandidate.first.release()
              blueCandidate.first
            } else {
              blueCandidate.first.release()
              edgeCandidate.first
            }
          }
          blueCandidate != null -> blueCandidate.first
          edgeCandidate != null -> edgeCandidate.first
          else -> null
        }

      if (winner != null) {
        return LocatedPlate(plateMat = winner, foundByDetector = true)
      }

      // Fallback: tight center reticle region
      val w = searchRgb.cols()
      val h = searchRgb.rows()
      val cropW = (w * 0.84).toInt().coerceAtLeast(32)
      val cropH = (cropW / 4.2).toInt().coerceIn(24, h)
      val x = ((w - cropW) / 2).coerceAtLeast(0)
      val y = ((h - cropH) / 2).coerceAtLeast(0)
      val fallback = Mat(searchRgb, Rect(x, y, cropW.coerceAtMost(w - x), cropH.coerceAtMost(h - y))).clone()
      return LocatedPlate(plateMat = fallback, foundByDetector = false)
    } finally {
      gray.release()
      hsv.release()
    }
  }

  private fun findByBlueIranStrip(rgb: Mat, hsv: Mat, gray: Mat): Pair<Mat, Float>? {
    val mask = Mat()
    val closed = Mat()
    val kernel = Imgproc.getStructuringElement(Imgproc.MORPH_RECT, Size(3.0, 9.0))
    val contours = mutableListOf<MatOfPoint>()
    val hierarchy = Mat()

    return try {
      // Cobalt blue of the Iranian plate flag strip in RGB->HSV
      Core.inRange(hsv, Scalar(95.0, 65.0, 40.0), Scalar(135.0, 255.0, 255.0), mask)
      Imgproc.morphologyEx(mask, closed, Imgproc.MORPH_CLOSE, kernel)
      Imgproc.findContours(closed, contours, hierarchy, Imgproc.RETR_EXTERNAL, Imgproc.CHAIN_APPROX_SIMPLE)

      var bestCrop: Mat? = null
      var bestScore = 0f

      for (contour in contours) {
        val r = Imgproc.boundingRect(contour)
        if (r.height < 16 || r.width < 4) continue
        val stripRatio = r.height.toFloat() / r.width.toFloat()
        if (stripRatio !in 1.15f..5.2f) continue

        // Project standard Iranian plate aspect (52cm x 11cm ≈ 4.65 : 1) from blue strip
        val plateX = (r.x - r.width * 0.15f).toInt().coerceAtLeast(0)
        val plateY = (r.y - r.height * 0.08f).toInt().coerceAtLeast(0)
        val plateW = (r.height * 4.65f).toInt().coerceAtMost(rgb.cols() - plateX)
        val plateH = (r.height * 1.14f).toInt().coerceAtMost(rgb.rows() - plateY)

        if (plateW < r.width * 4 || plateH < 18) continue
        val aspect = plateW.toFloat() / plateH.toFloat()
        if (aspect !in 2.8f..5.8f) continue

        val plateRect = Rect(plateX, plateY, plateW, plateH)
        val edgeScore = computeEdgeEnergy(gray, plateRect)
        val areaBonus = (plateW * plateH).toFloat() / (rgb.cols() * rgb.rows()).toFloat()
        val score = edgeScore + (areaBonus * 2.0f) + 0.35f

        if (edgeScore > 10f && score > bestScore) {
          bestCrop?.release()
          bestCrop = Mat(rgb, plateRect).clone()
          bestScore = score
        }
      }

      if (bestCrop != null) bestCrop to bestScore else null
    } finally {
      contours.forEach { it.release() }
      hierarchy.release()
      kernel.release()
      closed.release()
      mask.release()
    }
  }

  private fun findByMorphologicalEdges(rgb: Mat, gray: Mat): Pair<Mat, Float>? {
    val blurred = Mat()
    val sobelX = Mat()
    val absSobel = Mat()
    val thresh = Mat()
    val closed = Mat()
    val kernel = Imgproc.getStructuringElement(Imgproc.MORPH_RECT, Size(21.0, 5.0))
    val contours = mutableListOf<MatOfPoint>()
    val hierarchy = Mat()

    return try {
      Imgproc.GaussianBlur(gray, blurred, Size(3.0, 3.0), 0.0)
      Imgproc.Sobel(blurred, sobelX, CvType.CV_16S, 1, 0, 3, 1.0, 0.0, Core.BORDER_DEFAULT)
      Core.convertScaleAbs(sobelX, absSobel)
      Imgproc.threshold(absSobel, thresh, 0.0, 255.0, Imgproc.THRESH_BINARY or Imgproc.THRESH_OTSU)
      Imgproc.morphologyEx(thresh, closed, Imgproc.MORPH_CLOSE, kernel)

      Imgproc.findContours(closed, contours, hierarchy, Imgproc.RETR_EXTERNAL, Imgproc.CHAIN_APPROX_SIMPLE)

      val minPlateWidth = rgb.cols() * 0.18f
      val minArea = (rgb.cols() * rgb.rows()) * 0.006f
      var bestCrop: Mat? = null
      var bestScore = 0f

      for (contour in contours) {
        val contour2f = MatOfPoint2f(*contour.toArray())
        val rotatedRect = Imgproc.minAreaRect(contour2f)
        contour2f.release()

        var rw = rotatedRect.size.width.toFloat()
        var rh = rotatedRect.size.height.toFloat()
        var angle = rotatedRect.angle.toFloat()
        if (rw < rh) {
          val tmp = rw
          rw = rh
          rh = tmp
          angle += 90f
        }
        if (rw < minPlateWidth || rh < 16f || rw * rh < minArea) continue
        if (abs(angle) > 20f) continue

        val aspect = rw / rh
        if (aspect !in 2.4f..6.4f) continue

        val cropped = extractDeskewedRect(rgb, rotatedRect.center, rw, rh, angle) ?: continue
        val charQuality = estimateCharacterRichness(cropped)
        if (charQuality > 0.25f) {
          val aspectFit = 1f - (abs(aspect - 4.5f) / 4.5f).coerceIn(0f, 1f)
          val score = (charQuality * 40f) + (aspectFit * 15f)
          if (score > bestScore) {
            bestCrop?.release()
            bestCrop = cropped
            bestScore = score
          } else {
            cropped.release()
          }
        } else {
          cropped.release()
        }
      }

      if (bestCrop != null) bestCrop to bestScore else null
    } finally {
      contours.forEach { it.release() }
      hierarchy.release()
      kernel.release()
      closed.release()
      thresh.release()
      absSobel.release()
      sobelX.release()
      blurred.release()
    }
  }

  private fun extractDeskewedRect(
    src: Mat,
    center: Point,
    width: Float,
    height: Float,
    angleDeg: Float,
  ): Mat? {
    return if (abs(angleDeg) < 2.5f) {
      val x = (center.x - width / 2f).toInt().coerceAtLeast(0)
      val y = (center.y - height / 2f).toInt().coerceAtLeast(0)
      val w = width.toInt().coerceAtMost(src.cols() - x)
      val h = height.toInt().coerceAtMost(src.rows() - y)
      if (w < 24 || h < 14) null else Mat(src, Rect(x, y, w, h)).clone()
    } else {
      val rotMat = Imgproc.getRotationMatrix2D(center, angleDeg.toDouble(), 1.0)
      val rotated = Mat()
      val cropped = Mat()
      try {
        Imgproc.warpAffine(src, rotated, rotMat, src.size(), Imgproc.INTER_CUBIC)
        Imgproc.getRectSubPix(rotated, Size(width.toDouble(), height.toDouble()), center, cropped)
        if (cropped.cols() < 24 || cropped.rows() < 14) {
          cropped.release()
          null
        } else {
          cropped
        }
      } finally {
        rotated.release()
        rotMat.release()
      }
    }
  }

  private fun computeEdgeEnergy(gray: Mat, rect: Rect): Float {
    val roi = Mat(gray, rect)
    val sobel = Mat()
    val absMat = Mat()
    return try {
      Imgproc.Sobel(roi, sobel, CvType.CV_16S, 1, 0)
      Core.convertScaleAbs(sobel, absMat)
      Core.mean(absMat).`val`[0].toFloat()
    } finally {
      absMat.release()
      sobel.release()
      roi.release()
    }
  }

  private fun estimateCharacterRichness(plateRgb: Mat): Float {
    val gray = Mat()
    val bin = Mat()
    val contours = mutableListOf<MatOfPoint>()
    val hierarchy = Mat()
    return try {
      Imgproc.cvtColor(plateRgb, gray, Imgproc.COLOR_RGB2GRAY)
      Imgproc.threshold(gray, bin, 0.0, 255.0, Imgproc.THRESH_BINARY_INV or Imgproc.THRESH_OTSU)
      Imgproc.findContours(bin, contours, hierarchy, Imgproc.RETR_EXTERNAL, Imgproc.CHAIN_APPROX_SIMPLE)
      val minH = plateRgb.rows() * 0.25f
      val maxH = plateRgb.rows() * 0.90f
      val charLike =
        contours.count { c ->
          val r = Imgproc.boundingRect(c)
          r.height >= minH && r.height <= maxH && r.width in 3..(plateRgb.cols() / 5)
        }
      (charLike / 8f).coerceIn(0f, 1.2f)
    } finally {
      contours.forEach { it.release() }
      hierarchy.release()
      bin.release()
      gray.release()
    }
  }

  private fun readNormalizedPlate(
    plateRgb: Mat,
    foundByDetector: Boolean,
    glyphRecognizer: PersianGlyphRecognizer,
  ): ParsedPlateCandidate? {
    val plateColorCategory = detectPlateColorCategory(plateRgb)
    val isDarkPlate =
      plateColorCategory == PlateCategory.GOVERNMENT ||
        plateColorCategory == PlateCategory.POLICE ||
        plateColorCategory == PlateCategory.MILITARY ||
        plateColorCategory == PlateCategory.SEPAH ||
        plateColorCategory == PlateCategory.DIPLOMATIC

    val gray = Mat()
    val claheOut = Mat()
    val binary = Mat()
    val openKernel = Imgproc.getStructuringElement(Imgproc.MORPH_RECT, Size(2.0, 2.0))

    try {
      Imgproc.cvtColor(plateRgb, gray, Imgproc.COLOR_RGB2GRAY)
      val clahe = Imgproc.createCLAHE(2.4, Size(8.0, 8.0))
      clahe.apply(gray, claheOut)

      val threshType = if (isDarkPlate) Imgproc.THRESH_BINARY else Imgproc.THRESH_BINARY_INV
      Imgproc.adaptiveThreshold(
        claheOut,
        binary,
        255.0,
        Imgproc.ADAPTIVE_THRESH_GAUSSIAN_C,
        threshType,
        25,
        9.0,
      )
      Imgproc.morphologyEx(binary, binary, Imgproc.MORPH_OPEN, openKernel)

      // Clear blue strip (left 11%), top/bottom plate borders, and "ایران" header above Iran code
      Imgproc.rectangle(binary, Point(0.0, 0.0), Point(NORM_W * 0.11, NORM_H.toDouble()), Scalar(0.0), -1)
      Imgproc.rectangle(binary, Point(0.0, 0.0), Point(NORM_W.toDouble(), NORM_H * 0.06), Scalar(0.0), -1)
      Imgproc.rectangle(binary, Point(0.0, NORM_H * 0.94), Point(NORM_W.toDouble(), NORM_H.toDouble()), Scalar(0.0), -1)
      Imgproc.rectangle(binary, Point(NORM_W * 0.78, 0.0), Point(NORM_W.toDouble(), NORM_H * 0.31), Scalar(0.0), -1)

      val glyphRects = extractAndSortGlyphRects(binary)
      if (glyphRects.size < 4) {
        return null
      }

      // Map segmented glyphs to standard Iranian plate horizontal zones
      val leftDigits = StringBuilder()
      val middleDigits = StringBuilder()
      val iranDigits = StringBuilder()
      var letterCandidate: PlateLetter? = null
      var totalScore = 0f
      var recognizedCount = 0

      // Find best candidate inside letter zone (xCenter in 33%..53%)
      val letterZoneIndex =
        glyphRects.indices
          .filter { idx ->
            val cx = glyphRects[idx].x + glyphRects[idx].width / 2f
            cx in (NORM_W * 0.31f)..(NORM_W * 0.54f)
          }
          .maxByOrNull { idx -> glyphRects[idx].width * glyphRects[idx].height }

      for ((index, rect) in glyphRects.withIndex()) {
        val patch = Mat(binary, rect)
        val cx = rect.x + rect.width / 2f
        val aspect = rect.width.toFloat() / max(1, rect.height).toFloat()

        if (index == letterZoneIndex) {
          val letterMatch = glyphRecognizer.recognizeLetter(patch)
          letterCandidate = PlateLetter.fromSymbol(letterMatch.value)
          totalScore += letterMatch.score
          recognizedCount++
        } else {
          val digitMatch = glyphRecognizer.recognizeDigit(patch, aspect)
          totalScore += digitMatch.score
          recognizedCount++
          when {
            cx < NORM_W * 0.34f && leftDigits.length < 2 -> leftDigits.append(digitMatch.value)
            cx < NORM_W * 0.79f && middleDigits.length < 3 -> middleDigits.append(digitMatch.value)
            cx >= NORM_W * 0.78f && iranDigits.length < 2 -> iranDigits.append(digitMatch.value)
            leftDigits.length < 2 -> leftDigits.append(digitMatch.value)
            middleDigits.length < 3 -> middleDigits.append(digitMatch.value)
            iranDigits.length < 2 -> iranDigits.append(digitMatch.value)
          }
        }
        patch.release()
      }

      val digitTotal = leftDigits.length + middleDigits.length + iranDigits.length
      if (digitTotal < 4) return null

      // Align letter with detected plate category if color clearly indicates Taxi/Gov/Police
      val finalLetter =
        when {
          plateColorCategory == PlateCategory.TAXI &&
            letterCandidate?.category != PlateCategory.TAXI &&
            letterCandidate?.category != PlateCategory.PUBLIC -> PlateLetter.TE
          plateColorCategory == PlateCategory.GOVERNMENT -> PlateLetter.ALEF
          plateColorCategory == PlateCategory.POLICE -> PlateLetter.PE
          else -> letterCandidate ?: PlateLetter.BE
        }

      val plate =
        IranianPlate(
          leftTwoDigits = leftDigits.toString(),
          letter = finalLetter,
          middleThreeDigits = middleDigits.toString(),
          iranCode = iranDigits.toString(),
        )

      val avgConfidence = if (recognizedCount > 0) totalScore / recognizedCount else 0f
      val baseConfidence =
        (avgConfidence * 0.7f) +
          (digitTotal / 7f) * 0.25f +
          (if (foundByDetector) 0.1f else 0f)

      return ParsedPlateCandidate(
        plate = plate,
        confidence = baseConfidence.coerceIn(0f, 0.99f),
        rawText = plate.canonicalKey,
      )
    } finally {
      openKernel.release()
      binary.release()
      claheOut.release()
      gray.release()
    }
  }

  private fun extractAndSortGlyphRects(binary: Mat): List<Rect> {
    val contours = mutableListOf<MatOfPoint>()
    val hierarchy = Mat()
    return try {
      Imgproc.findContours(binary.clone(), contours, hierarchy, Imgproc.RETR_EXTERNAL, Imgproc.CHAIN_APPROX_SIMPLE)

      val rawRects =
        contours
          .map { Imgproc.boundingRect(it) }
          .filter { r ->
            r.height in 14..(NORM_H * 0.88).toInt() &&
              r.width in 4..(NORM_W * 0.24).toInt() &&
              r.width * r.height >= 70
          }
          .sortedBy { it.x }

      // Separate tiny diacritic dots (نقاط حروف) from standalone digits like '۰'
      val mainGlyphs = mutableListOf<Rect>()
      val dots = mutableListOf<Rect>()
      for (r in rawRects) {
        val cy = r.y + r.height / 2f
        val isExtremeVertical = cy < NORM_H * 0.30f || cy > NORM_H * 0.72f
        if (r.height < NORM_H * 0.19f && r.width < 16 && isExtremeVertical) {
          dots += r
        } else {
          mainGlyphs += r
        }
      }

      // Merge each diacritic dot only if it sits directly above/below a nearby main glyph
      val merged = mainGlyphs.map { Rect(it.x, it.y, it.width, it.height) }.toMutableList()
      for (dot in dots) {
        val dotCx = dot.x + dot.width / 2f
        val targetIdx =
          merged.indices.minByOrNull { idx ->
            val g = merged[idx]
            val gCx = g.x + g.width / 2f
            abs(dotCx - gCx)
          }
        if (targetIdx != null) {
          val g = merged[targetIdx]
          val gCx = g.x + g.width / 2f
          if (abs(dotCx - gCx) <= 16f) {
            val minX = min(g.x, dot.x)
            val minY = min(g.y, dot.y)
            val maxX = max(g.x + g.width, dot.x + dot.width)
            val maxY = max(g.y + g.height, dot.y + dot.height)
            merged[targetIdx] = Rect(minX, minY, maxX - minX, maxY - minY)
          }
        }
      }

      // Split touching adjacent digits in digit zones using vertical projection valley
      val splitResults = mutableListOf<Rect>()
      for (r in merged.sortedBy { it.x }) {
        val cx = r.x + r.width / 2f
        val inLetterZone = cx in (NORM_W * 0.34f)..(NORM_W * 0.52f)
        if (!inLetterZone && r.width > r.height * 1.15f && r.width >= 38) {
          val splitX = findSplitColumn(binary, r)
          if (splitX in (r.x + 8)..(r.x + r.width - 8)) {
            splitResults += Rect(r.x, r.y, splitX - r.x, r.height)
            splitResults += Rect(splitX, r.y, (r.x + r.width) - splitX, r.height)
          } else {
            splitResults += r
          }
        } else {
          splitResults += r
        }
      }

      splitResults.sortedBy { it.x }
    } finally {
      contours.forEach { it.release() }
      hierarchy.release()
    }
  }

  private fun findSplitColumn(binary: Mat, rect: Rect): Int {
    val sub = Mat(binary, rect)
    val startCol = (rect.width * 0.25).toInt()
    val endCol = (rect.width * 0.75).toInt()
    var bestCol = rect.width / 2
    var minInk = Int.MAX_VALUE
    for (col in startCol until endCol) {
      val colMat = sub.col(col)
      val ink = Core.countNonZero(colMat)
      colMat.release()
      if (ink < minInk) {
        minInk = ink
        bestCol = col
      }
    }
    sub.release()
    return rect.x + bestCol
  }

  private fun detectPlateColorCategory(plateRgb: Mat): PlateCategory {
    val sampleRect =
      Rect(
        (plateRgb.cols() * 0.16).toInt(),
        (plateRgb.rows() * 0.15).toInt(),
        (plateRgb.cols() * 0.60).toInt().coerceAtLeast(10),
        (plateRgb.rows() * 0.70).toInt().coerceAtLeast(10),
      )
    val sampleRgb = Mat(plateRgb, sampleRect)
    val sampleHsv = Mat()
    return try {
      Imgproc.cvtColor(sampleRgb, sampleHsv, Imgproc.COLOR_RGB2HSV)
      val mean = Core.mean(sampleHsv).`val`
      val h = mean[0]
      val s = mean[1]
      val v = mean[2]
      when {
        s < 55 && v > 110 -> PlateCategory.PERSONAL
        s >= 75 && h in 16.0..38.0 && v > 90 -> PlateCategory.TAXI
        s >= 75 && (h < 12.0 || h > 165.0) -> PlateCategory.GOVERNMENT
        s >= 65 && h in 42.0..85.0 -> PlateCategory.POLICE
        s >= 75 && h in 96.0..134.0 && v < 150 -> PlateCategory.DIPLOMATIC
        else -> PlateCategory.PERSONAL
      }
    } finally {
      sampleHsv.release()
      sampleRgb.release()
    }
  }

  private fun downscaleIfNeeded(src: Mat, maxWidth: Int): Mat {
    if (src.cols() <= maxWidth) return src
    val ratio = maxWidth.toDouble() / src.cols().toDouble()
    val resized = Mat()
    Imgproc.resize(
      src,
      resized,
      Size(maxWidth.toDouble(), (src.rows() * ratio).coerceAtLeast(32.0)),
      0.0,
      0.0,
      Imgproc.INTER_AREA,
    )
    return resized
  }

  fun close() {
    recognizer?.release()
    recognizer = null
  }

  companion object {
    private const val TAG = "OpenCvPlateDetector"
    private const val NORM_W = 480
    private const val NORM_H = 104
  }
}
