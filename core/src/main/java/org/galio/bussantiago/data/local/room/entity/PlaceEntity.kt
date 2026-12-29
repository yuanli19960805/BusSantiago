package org.galio.bussantiago.data.local.room.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "place")
internal data class PlaceEntity(
  @PrimaryKey val id: Int,
  val name: String,
  val address: String?,
  val imageId: String?,
  val latitude: Double,
  val longitude: Double,
  val updatedAt: Long
)
