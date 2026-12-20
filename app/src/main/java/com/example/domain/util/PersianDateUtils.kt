package com.example.domain.util

import com.example.domain.model.IranianPlate
import java.util.Calendar
import java.util.Locale

object PersianDateUtils {

  private val persianMonths =
    arrayOf(
      "فروردین",
      "اردیبهشت",
      "خرداد",
      "تیر",
      "مرداد",
      "شهریور",
      "مهر",
      "آبان",
      "آذر",
      "دی",
      "بهمن",
      "اسفند",
    )

  fun formatJalaliDateTime(epochMillis: Long): String {
    val cal = Calendar.getInstance().apply { timeInMillis = epochMillis }
    val gy = cal.get(Calendar.YEAR)
    val gm = cal.get(Calendar.MONTH) + 1
    val gd = cal.get(Calendar.DAY_OF_MONTH)
    val hour = cal.get(Calendar.HOUR_OF_DAY)
    val minute = cal.get(Calendar.MINUTE)

    val (jy, jm, jd) = gregorianToJalali(gy, gm, gd)
    val timeStr = String.format(Locale.US, "%02d:%02d", hour, minute)
    val monthName = persianMonths.getOrElse(jm - 1) { "" }
    return IranianPlate.toPersianDigits("$jd $monthName $jy • $timeStr")
  }

  fun formatTimeOnly(epochMillis: Long): String {
    val cal = Calendar.getInstance().apply { timeInMillis = epochMillis }
    val hour = cal.get(Calendar.HOUR_OF_DAY)
    val minute = cal.get(Calendar.MINUTE)
    return IranianPlate.toPersianDigits(String.format(Locale.US, "%02d:%02d", hour, minute))
  }

  fun isToday(epochMillis: Long): Boolean {
    val now = Calendar.getInstance()
    val target = Calendar.getInstance().apply { timeInMillis = epochMillis }
    return now.get(Calendar.YEAR) == target.get(Calendar.YEAR) &&
      now.get(Calendar.DAY_OF_YEAR) == target.get(Calendar.DAY_OF_YEAR)
  }

  private fun gregorianToJalali(gy: Int, gm: Int, gd: Int): Triple<Int, Int, Int> {
    val gDaysInMonth = intArrayOf(0, 31, 59, 90, 120, 151, 181, 212, 243, 273, 304, 334)
    val gy2 = if (gm > 2) gy + 1 else gy
    var days =
      355666 +
        (365 * gy) +
        ((gy2 + 3) / 4) -
        ((gy2 + 99) / 100) +
        ((gy2 + 399) / 400) +
        gd +
        gDaysInMonth[gm - 1]
    var jy = -1595 + (33 * (days / 12053))
    days %= 12053
    jy += 4 * (days / 1461)
    days %= 1461
    if (days > 365) {
      jy += (days - 1) / 365
      days = (days - 1) % 365
    }
    val jm: Int
    val jd: Int
    if (days < 186) {
      jm = 1 + (days / 31)
      jd = 1 + (days % 31)
    } else {
      jm = 7 + ((days - 186) / 30)
      jd = 1 + ((days - 186) % 30)
    }
    return Triple(jy, jm, jd)
  }
}
