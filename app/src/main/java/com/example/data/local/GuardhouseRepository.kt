package com.example.data.local

import com.example.domain.model.IranianPlate
import kotlinx.coroutines.flow.Flow

class GuardhouseRepository(private val dao: GuardhouseDao) {

  val watchlistPlates: Flow<List<WatchlistPlateEntity>> = dao.observeWatchlist()

  val trafficLogs: Flow<List<TrafficLogEntity>> = dao.observeTrafficLogs()

  suspend fun findWatchlistMatch(plate: IranianPlate): WatchlistPlateEntity? {
    if (!plate.isComplete) return null
    return dao.findWatchlistByKey(plate.canonicalKey)
  }

  suspend fun saveWatchlistPlate(
    existingId: Long? = null,
    plate: IranianPlate,
    status: WatchlistStatus,
    ownerName: String,
    unitOrDept: String,
    vehicleModel: String,
    note: String,
  ) {
    val entity =
      WatchlistPlateEntity(
        id = existingId ?: 0L,
        plateKey = plate.canonicalKey,
        leftTwoDigits = IranianPlate.toAsciiDigits(plate.leftTwoDigits),
        letterSymbol = plate.letter.symbol,
        middleThreeDigits = IranianPlate.toAsciiDigits(plate.middleThreeDigits),
        iranCode = IranianPlate.toAsciiDigits(plate.iranCode),
        status = status,
        ownerName = ownerName.trim(),
        unitOrDept = unitOrDept.trim(),
        vehicleModel = vehicleModel.trim(),
        note = note.trim(),
      )
    dao.upsertWatchlistPlate(entity)
  }

  suspend fun deleteWatchlistPlate(id: Long) {
    dao.deleteWatchlistById(id)
  }

  suspend fun logTraffic(
    plate: IranianPlate,
    direction: TrafficDirection,
    scanSource: ScanSource,
    watchlistMatch: WatchlistPlateEntity?,
    note: String,
  ) {
    val matchStatus =
      when (watchlistMatch?.status) {
        WatchlistStatus.ALLOWED -> MatchStatus.ALLOWED
        WatchlistStatus.VIP -> MatchStatus.VIP
        WatchlistStatus.ALERT -> MatchStatus.ALERT
        null -> MatchStatus.GUEST
      }
    dao.insertTrafficLog(
      TrafficLogEntity(
        plateKey = plate.canonicalKey,
        direction = direction,
        matchStatus = matchStatus,
        scanSource = scanSource,
        ownerNameSnapshot = watchlistMatch?.ownerName.orEmpty(),
        note = note.trim(),
      )
    )
  }

  suspend fun deleteTrafficLog(id: Long) {
    dao.deleteTrafficLogById(id)
  }

  suspend fun clearAllTrafficLogs() {
    dao.clearAllTrafficLogs()
  }
}
