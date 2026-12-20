package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.domain.model.IranianPlate

enum class TrafficDirection(val persianLabel: String) {
  ENTRY("ورود"),
  EXIT("خروج"),
}

enum class ScanSource(val persianLabel: String) {
  CAMERA("دوربین"),
  GALLERY("گالری"),
  MANUAL("ورود دستی"),
}

enum class MatchStatus(val persianLabel: String) {
  ALLOWED("مجاز"),
  VIP("ویژه"),
  ALERT("هشدار"),
  GUEST("مهمان / ناشناس"),
}

@Entity(tableName = "traffic_logs")
data class TrafficLogEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val plateKey: String,
  val direction: TrafficDirection,
  val matchStatus: MatchStatus,
  val scanSource: ScanSource,
  val ownerNameSnapshot: String = "",
  val note: String = "",
  val timestamp: Long = System.currentTimeMillis(),
) {
  fun toIranianPlate(): IranianPlate = IranianPlate.fromCanonicalKey(plateKey)
}
