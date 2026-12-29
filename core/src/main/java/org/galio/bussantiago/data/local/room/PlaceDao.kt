package org.galio.bussantiago.data.local.room

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import org.galio.bussantiago.data.local.room.entity.PlaceEntity

@Dao
internal interface PlaceDao {

  @Query("SELECT * FROM place")
  fun getAll(): List<PlaceEntity>

  @Insert
  fun insertAll(places: List<PlaceEntity>)

  @Query("DELETE FROM place")
  fun deleteAll()

  @Transaction
  fun replace(places: List<PlaceEntity>) {
    deleteAll()
    insertAll(places)
  }
}
