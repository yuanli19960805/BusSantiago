package org.galio.bussantiago.core.model

data class Place(
  val id: Int,
  val name: String,
  val address: String?,
  val imageId: String?,
  val coordinates: Coordinates
)
