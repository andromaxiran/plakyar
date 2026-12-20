package com.example.domain.model

import androidx.compose.ui.graphics.Color

enum class PlateCategory(
  val persianLabel: String,
  val backgroundColor: Color,
  val contentColor: Color,
) {
  PERSONAL(
    persianLabel = "شخصی",
    backgroundColor = Color(0xFFF8FAFC),
    contentColor = Color(0xFF0F172A),
  ),
  TAXI(
    persianLabel = "تاکسی",
    backgroundColor = Color(0xFFFACC15),
    contentColor = Color(0xFF111827),
  ),
  PUBLIC(
    persianLabel = "عمومی",
    backgroundColor = Color(0xFFFACC15),
    contentColor = Color(0xFF111827),
  ),
  GOVERNMENT(
    persianLabel = "دولتی",
    backgroundColor = Color(0xFFDC2626),
    contentColor = Color(0xFFFFFFFF),
  ),
  POLICE(
    persianLabel = "انتظامی",
    backgroundColor = Color(0xFF15803D),
    contentColor = Color(0xFFFFFFFF),
  ),
  MILITARY(
    persianLabel = "نظامی",
    backgroundColor = Color(0xFF166534),
    contentColor = Color(0xFFFFFFFF),
  ),
  SEPAH(
    persianLabel = "سپاه",
    backgroundColor = Color(0xFF14532D),
    contentColor = Color(0xFFFFFFFF),
  ),
  DIPLOMATIC(
    persianLabel = "دیپلماتیک / سرویس",
    backgroundColor = Color(0xFF1D4ED8),
    contentColor = Color(0xFFFFFFFF),
  ),
  AGRICULTURAL(
    persianLabel = "کشاورزی / عمرانی",
    backgroundColor = Color(0xFFFACC15),
    contentColor = Color(0xFF111827),
  ),
  DISABLED(
    persianLabel = "جانبازان و معلولین",
    backgroundColor = Color(0xFFF8FAFC),
    contentColor = Color(0xFF0F172A),
  ),
}

enum class PlateLetter(
  val symbol: String,
  val displayLabel: String,
  val category: PlateCategory,
) {
  ALEF("الف", "الف (دولتی)", PlateCategory.GOVERNMENT),
  BE("ب", "ب", PlateCategory.PERSONAL),
  PE("پ", "پ (انتظامی)", PlateCategory.POLICE),
  TE("ت", "ت (تاکسی)", PlateCategory.TAXI),
  SE("ث", "ث (سپاه)", PlateCategory.SEPAH),
  JIM("ج", "ج", PlateCategory.PERSONAL),
  DAL("د", "د", PlateCategory.PERSONAL),
  ZHE("ژ", "ژ (معلولین)", PlateCategory.DISABLED),
  SIN("س", "س", PlateCategory.PERSONAL),
  SHIN("ش", "ش (ارتش)", PlateCategory.MILITARY),
  SAD("ص", "ص", PlateCategory.PERSONAL),
  TA("ط", "ط", PlateCategory.PERSONAL),
  EYN("ع", "ع (عمومی)", PlateCategory.PUBLIC),
  FE("ف", "ف (ستاد کل)", PlateCategory.MILITARY),
  GHAF("ق", "ق", PlateCategory.PERSONAL),
  KAF("ک", "ک (کشاورزی)", PlateCategory.AGRICULTURAL),
  GAF("گ", "گ (گذرموقت)", PlateCategory.PERSONAL),
  LAM("ل", "ل", PlateCategory.PERSONAL),
  MIM("م", "م", PlateCategory.PERSONAL),
  NUN("ن", "ن", PlateCategory.PERSONAL),
  VAV("و", "و", PlateCategory.PERSONAL),
  HE("هـ", "هـ", PlateCategory.PERSONAL),
  YE("ی", "ی", PlateCategory.PERSONAL),
  D("D", "D (دیپلمات)", PlateCategory.DIPLOMATIC),
  S("S", "S (سرویس)", PlateCategory.DIPLOMATIC);

  companion object {
    fun fromSymbol(symbol: String): PlateLetter {
      val trimmed = symbol.trim()
      return entries.firstOrNull {
        it.symbol == trimmed ||
          (trimmed == "ه" && it == HE) ||
          (trimmed.equals("D", ignoreCase = true) && it == D) ||
          (trimmed.equals("S", ignoreCase = true) && it == S)
      } ?: BE
    }
  }
}

data class IranianPlate(
  val leftTwoDigits: String = "",
  val letter: PlateLetter = PlateLetter.BE,
  val middleThreeDigits: String = "",
  val iranCode: String = "",
) {
  val isComplete: Boolean
    get() =
      leftTwoDigits.length == 2 &&
        middleThreeDigits.length == 3 &&
        iranCode.length == 2 &&
        leftTwoDigits.all { it.isDigit() } &&
        middleThreeDigits.all { it.isDigit() } &&
        iranCode.all { it.isDigit() }

  /** Canonical ASCII key used for exact indexing and matching in Room. */
  val canonicalKey: String
    get() {
      val l2 = toAsciiDigits(leftTwoDigits).padEnd(2, '_')
      val m3 = toAsciiDigits(middleThreeDigits).padEnd(3, '_')
      val i2 = toAsciiDigits(iranCode).padEnd(2, '_')
      return "$l2-${letter.symbol}-$m3-$i2"
    }

  /** Human-readable Persian representation. */
  val formattedPersian: String
    get() =
      "${toPersianDigits(leftTwoDigits.ifEmpty { "--" })} ${letter.symbol} ${toPersianDigits(middleThreeDigits.ifEmpty { "---" })} | ایران ${toPersianDigits(iranCode.ifEmpty { "--" })}"

  companion object {
    private val persianDigits = charArrayOf('۰', '۱', '۲', '۳', '۴', '۵', '۶', '۷', '۸', '۹')

    fun toPersianDigits(input: String): String {
      val sb = StringBuilder(input.length)
      for (ch in input) {
        when (ch) {
          in '0'..'9' -> sb.append(persianDigits[ch - '0'])
          in '٠'..'٩' -> sb.append(persianDigits[ch - '٠'])
          else -> sb.append(ch)
        }
      }
      return sb.toString()
    }

    fun toAsciiDigits(input: String): String {
      val sb = StringBuilder(input.length)
      for (ch in input) {
        when (ch) {
          in '۰'..'۹' -> sb.append(('0'.code + (ch - '۰')).toChar())
          in '٠'..'٩' -> sb.append(('0'.code + (ch - '٠')).toChar())
          else -> sb.append(ch)
        }
      }
      return sb.toString()
    }

    fun fromCanonicalKey(key: String): IranianPlate {
      val parts = key.split("-")
      if (parts.size != 4) return IranianPlate()
      return IranianPlate(
        leftTwoDigits = parts[0].replace("_", ""),
        letter = PlateLetter.fromSymbol(parts[1]),
        middleThreeDigits = parts[2].replace("_", ""),
        iranCode = parts[3].replace("_", ""),
      )
    }
  }
}
