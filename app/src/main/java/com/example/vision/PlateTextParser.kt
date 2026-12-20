package com.example.vision

import com.example.domain.model.IranianPlate
import com.example.domain.model.PlateLetter

data class ParsedPlateCandidate(
  val plate: IranianPlate,
  val confidence: Float,
  val rawText: String,
)

/**
 * Normalizes raw OCR text from ML Kit into structured Iranian license plate candidates.
 * Handles common Latin-to-digit OCR confusions and Persian/Arabic numerals.
 */
object PlateTextParser {

  private val validIranProvinceCodes =
    setOf(
      "10", "11", "12", "13", "14", "15", "16", "17", "18", "19",
      "20", "21", "22", "23", "24", "25", "26", "27", "28", "29",
      "30", "31", "32", "33", "34", "35", "36", "37", "38", "39",
      "40", "41", "42", "43", "44", "45", "46", "47", "48", "49",
      "50", "51", "52", "53", "54", "55", "56", "57", "58", "59",
      "60", "61", "62", "63", "64", "65", "66", "67", "68", "69",
      "70", "71", "72", "73", "74", "75", "76", "77", "78", "79",
      "80", "81", "82", "83", "84", "85", "86", "87", "88", "89",
      "90", "91", "92", "93", "94", "95", "96", "97", "98", "99",
    )

  fun parse(rawText: String): ParsedPlateCandidate? {
    if (rawText.isBlank()) return null

    // Ignore the printed "I.R. IRAN" / "IRAN" header text so "I" isn't confused with digit 1
    val cleaned =
      rawText
        .replace(Regex("""I\.?\s*R\.?\s*IRAN""", RegexOption.IGNORE_CASE), " ")
        .replace(Regex("""IRAN""", RegexOption.IGNORE_CASE), " ")
        .replace("ایران", " ")

    val detectedLetter = extractKnownLetter(cleaned)
    val mappedDigits = mapOcrConfusionsToDigits(cleaned)
    val digitOnly = mappedDigits.filter { it.isDigit() }

    if (digitOnly.length < 4) return null

    // Ideal 7-digit Iranian plate: [2 left] [3 middle] [2 iran code]
    if (digitOnly.length >= 7) {
      // Try sliding window of 7 digits prioritizing valid province codes at the end
      for (start in 0..(digitOnly.length - 7)) {
        val window = digitOnly.substring(start, start + 7)
        val left2 = window.substring(0, 2)
        val mid3 = window.substring(2, 5)
        val iran2 = window.substring(5, 7)
        if (iran2 in validIranProvinceCodes) {
          val conf = if (detectedLetter != null) 0.92f else 0.78f
          return ParsedPlateCandidate(
            plate =
              IranianPlate(
                leftTwoDigits = left2,
                letter = detectedLetter ?: PlateLetter.BE,
                middleThreeDigits = mid3,
                iranCode = iran2,
              ),
            confidence = conf,
            rawText = rawText.trim(),
          )
        }
      }
      val fallback = digitOnly.take(7)
      return ParsedPlateCandidate(
        plate =
          IranianPlate(
            leftTwoDigits = fallback.substring(0, 2),
            letter = detectedLetter ?: PlateLetter.BE,
            middleThreeDigits = fallback.substring(2, 5),
            iranCode = fallback.substring(5, 7),
          ),
        confidence = 0.65f,
        rawText = rawText.trim(),
      )
    }

    // Partial match (4-6 digits): pre-fill what was read so the guard only taps missing digits
    val left2 = digitOnly.take(2)
    val rest = digitOnly.drop(2)
    val mid3 = rest.take(3)
    val iran2 = rest.drop(3).take(2)
    return ParsedPlateCandidate(
      plate =
        IranianPlate(
          leftTwoDigits = left2,
          letter = detectedLetter ?: PlateLetter.BE,
          middleThreeDigits = mid3,
          iranCode = iran2,
        ),
      confidence = 0.45f,
      rawText = rawText.trim(),
    )
  }

  private fun extractKnownLetter(text: String): PlateLetter? {
    for (letter in PlateLetter.entries) {
      if (letter == PlateLetter.D || letter == PlateLetter.S) continue
      if (text.contains(letter.symbol)) return letter
    }
    if (text.contains("ه")) return PlateLetter.HE
    if (Regex("""\bD\b""").containsMatchIn(text)) return PlateLetter.D
    if (Regex("""\bS\b""").containsMatchIn(text)) return PlateLetter.S
    return null
  }

  private fun mapOcrConfusionsToDigits(input: String): String {
    val ascii = IranianPlate.toAsciiDigits(input)
    val sb = StringBuilder(ascii.length)
    for (ch in ascii) {
      when (ch) {
        in '0'..'9' -> sb.append(ch)
        'O', 'o', 'Q' -> sb.append('0')
        'I', 'l', '|' -> sb.append('1')
        'Z', 'z' -> sb.append('2')
        'A' -> sb.append('4')
        'S', 's' -> sb.append('5')
        'G', 'b' -> sb.append('6')
        'T' -> sb.append('7')
        'B' -> sb.append('8')
        'g', 'q' -> sb.append('9')
        else -> sb.append(' ')
      }
    }
    return sb.toString()
  }
}
