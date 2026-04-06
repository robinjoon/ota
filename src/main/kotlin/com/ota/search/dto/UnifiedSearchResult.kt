package com.ota.search.dto

import com.ota.accommodation.domain.AccommodationType
import com.ota.supplier.adapter.SupplierSearchResult
import java.math.BigDecimal

data class UnifiedSearchResult(
    val accommodationId: String,
    val accommodationName: String,
    val accommodationType: AccommodationType,
    val region: String,
    val address: String,
    val roomName: String,
    val maxOccupancy: Int,
    val totalPrice: BigDecimal,
    val source: SearchSource,
) {
    companion object {
        fun fromLocal(result: SearchResult) = UnifiedSearchResult(
            accommodationId = result.accommodationId.toString(),
            accommodationName = result.accommodationName,
            accommodationType = result.accommodationType,
            region = result.region,
            address = result.address,
            roomName = result.roomName,
            maxOccupancy = result.maxOccupancy,
            totalPrice = result.totalPrice,
            source = SearchSource.LOCAL,
        )

        fun fromSupplier(result: SupplierSearchResult) = UnifiedSearchResult(
            accommodationId = result.accommodationId,
            accommodationName = result.accommodationName,
            accommodationType = result.accommodationType,
            region = result.region,
            address = result.address,
            roomName = result.roomName,
            maxOccupancy = result.maxOccupancy,
            totalPrice = result.totalPrice,
            source = SearchSource.SUPPLIER,
        )
    }
}
