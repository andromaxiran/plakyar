package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface GuardhouseDao {

  @Query("SELECT * FROM watchlist_plates ORDER BY createdAt DESC")
  fun observeWatchlist(): Flow<List<WatchlistPlateEntity>>

  @Query("SELECT * FROM watchlist_plates WHERE plateKey = :plateKey LIMIT 1")
  suspend fun findWatchlistByKey(plateKey: String): WatchlistPlateEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertWatchlistPlate(entity: WatchlistPlateEntity): Long

  @Update
  suspend fun updateWatchlistPlate(entity: WatchlistPlateEntity)

  @Query("DELETE FROM watchlist_plates WHERE id = :id")
  suspend fun deleteWatchlistById(id: Long)

  @Query("SELECT * FROM traffic_logs ORDER BY timestamp DESC")
  fun observeTrafficLogs(): Flow<List<TrafficLogEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertTrafficLog(entity: TrafficLogEntity): Long

  @Query("DELETE FROM traffic_logs WHERE id = :id")
  suspend fun deleteTrafficLogById(id: Long)

  @Query("DELETE FROM traffic_logs")
  suspend fun clearAllTrafficLogs()
}
