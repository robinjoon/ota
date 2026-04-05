package com.ota.search.dto

import com.ota.accommodation.domain.AccommodationType
import java.math.BigDecimal

data class SearchResult(
    val accommodationId: Long,
    val accommodationName: String,
    val accommodationType: AccommodationType,
    val region: String,
    val address: String,
    val roomId: Long,
    val roomName: String,
    val maxOccupancy: Int,
    val totalPrice: BigDecimal,
    val minAvailableCount: Int,
)
