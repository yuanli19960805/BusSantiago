package org.galio.bussantiago.data.local.room

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import org.galio.bussantiago.data.local.room.entity.BusStopEntity
import org.galio.bussantiago.data.local.room.entity.LineDetailsEntity
import org.galio.bussantiago.data.local.room.entity.LineEntity
import org.galio.bussantiago.data.local.room.entity.PlaceEntity
import org.galio.bussantiago.data.local.room.entity.RecentStopEntity

@Database(
  entities = [
    BusStopEntity::class,
    LineEntity::class,
    LineDetailsEntity::class,
    RecentStopEntity::class,
    PlaceEntity::class
  ],
  version = 3,
  exportSchema = false
)
internal abstract class BusSantiagoDatabase : RoomDatabase() {
  abstract fun busStopDao(): BusStopDao
  abstract fun lineDao(): LineDao
  abstract fun lineDetailsDao(): LineDetailsDao
  abstract fun recentStopDao(): RecentStopDao
  abstract fun placeDao(): PlaceDao

  companion object {
    val MIGRATION_1_2 = object : Migration(1, 2) {
      override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
          "CREATE TABLE recent_stop (code TEXT NOT NULL PRIMARY KEY, selectedAt INTEGER NOT NULL)"
        )
      }
    }

    val MIGRATION_2_3 = object : Migration(2, 3) {
      override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
          """CREATE TABLE place (id INTEGER NOT NULL PRIMARY KEY, name TEXT NOT NULL,
             address TEXT, imageId TEXT, latitude REAL NOT NULL, longitude REAL NOT NULL,
             updatedAt INTEGER NOT NULL)"""
        )
      }
    }
  }
}
