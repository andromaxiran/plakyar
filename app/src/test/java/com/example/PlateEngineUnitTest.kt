package com.example

import com.example.domain.model.IranianPlate
import com.example.domain.model.PlateCategory
import com.example.domain.model.PlateLetter
import com.example.domain.util.PersianDateUtils
import com.example.vision.PlateTextParser
import java.util.Calendar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlateEngineUnitTest {

  @Test
  fun parsesPersianAndLatinOcrPlateText() {
    val parsed = PlateTextParser.parse("I.R. IRAN ۱۲ ب ۳۴۵ ۶۶")
    assertNotNull(parsed)
    assertEquals("12", parsed!!.plate.leftTwoDigits)
    assertEquals(PlateLetter.BE, parsed.plate.letter)
    assertEquals("345", parsed.plate.middleThreeDigits)
    assertEquals("66", parsed.plate.iranCode)
    assertTrue(parsed.plate.isComplete)
    assertEquals("12-ب-345-66", parsed.plate.canonicalKey)
  }

  @Test
  fun parsesConfusedLatinOcrDigits() {
    val parsed = PlateTextParser.parse("IRAN l2 345 77")
    assertNotNull(parsed)
    assertEquals("12", parsed!!.plate.leftTwoDigits)
    assertEquals("345", parsed.plate.middleThreeDigits)
    assertEquals("77", parsed.plate.iranCode)
  }

  @Test
  fun canonicalKeyRoundTripPreservesCategory() {
    val original =
      IranianPlate(
        leftTwoDigits = "45",
        letter = PlateLetter.TE,
        middleThreeDigits = "678",
        iranCode = "11",
      )
    assertEquals(PlateCategory.TAXI, original.letter.category)
    val decoded = IranianPlate.fromCanonicalKey(original.canonicalKey)
    assertEquals(original, decoded)
  }

  @Test
  fun formatsJalaliDateCorrectly() {
    val cal =
      Calendar.getInstance().apply {
        set(2025, Calendar.MARCH, 21, 14, 5, 0)
      }
    val formatted = PersianDateUtils.formatJalaliDateTime(cal.timeInMillis)
    assertTrue(formatted.contains("فروردین"))
    assertTrue(formatted.contains("۱۴۰۴"))
  }
}
