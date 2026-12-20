package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
  entities = [WatchlistPlateEntity::class, TrafficLogEntity::class],
  version = 1,
  exportSchema = false,
)
abstract class PelakYarDatabase : RoomDatabase() {
  abstract fun guardhouseDao(): GuardhouseDao

  companion object {
    @Volatile
    private var INSTANCE: PelakYarDatabase? = null

    fun getInstance(context: Context): PelakYarDatabase {
      return INSTANCE ?: synchronized(this) {
        INSTANCE ?: Room.databaseBuilder(
          context.applicationContext,
          PelakYarDatabase::class.java,
          "pelakyar_guardhouse.db",
        ).build().also { INSTANCE = it }
      }
    }
  }
}
