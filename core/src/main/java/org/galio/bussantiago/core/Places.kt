package org.galio.bussantiago.core

import org.galio.bussantiago.core.model.Place

interface Places {
  fun getAll(): Result<List<Place>>
  fun getImage(imageId: String): Result<ByteArray>
}
