package org.galio.bussantiago.data.entity

internal data class PlaceResponse(
  val id: Int,
  val nombre: String,
  val direccion: String?,
  val imagen: String?,
  val coordenadas: CoordinatesEntity
)
