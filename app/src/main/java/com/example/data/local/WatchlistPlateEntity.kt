package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.domain.model.IranianPlate

enum class WatchlistStatus(val persianLabel: String) {
  ALLOWED("مجاز"),
  VIP("ویژه"),
  ALERT("هشدار / مسدود"),
}

@Entity(
  tableName = "watchlist_plates",
  indices = [Index(value = ["plateKey"], unique = true)],
)
data class WatchlistPlateEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val plateKey: String,
  val leftTwoDigits: String,
  val letterSymbol: String,
  val middleThreeDigits: String,
  val iranCode: String,
  val status: WatchlistStatus,
  val ownerName: String,
  val unitOrDept: String,
  val vehicleModel: String,
  val note: String,
  val createdAt: Long = System.currentTimeMillis(),
) {
  fun toIranianPlate(): IranianPlate =
    IranianPlate.fromCanonicalKey(plateKey)
}
