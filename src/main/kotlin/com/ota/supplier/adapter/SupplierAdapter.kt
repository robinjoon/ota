package com.ota.supplier.adapter

import com.ota.accommodation.domain.AccommodationType
import com.ota.supplier.dto.SupplierProperty
import org.springframework.stereotype.Component

@Component
class SupplierAdapter {

    fun toSearchResults(properties: List<SupplierProperty>): List<SupplierSearchResult> {
        return properties.map { property ->
            SupplierSearchResult(
                accommodationId = "SUP_${property.supplierId}_${property.propertyId}",
                accommodationName = property.propertyName,
                accommodationType = mapAccommodationType(property.propertyType),
                region = property.region,
                address = property.address,
                roomName = property.roomName,
                maxOccupancy = property.maxOccupancy,
                totalPrice = property.totalPrice,
            )
        }
    }

    private fun mapAccommodationType(externalType: String): AccommodationType {
        return when (externalType.lowercase()) {
            "hotel" -> AccommodationType.HOTEL
            "pension", "villa" -> AccommodationType.PENSION
            "motel" -> AccommodationType.MOTEL
            "resort" -> AccommodationType.RESORT
            else -> AccommodationType.GUESTHOUSE
        }
    }
}

data class SupplierSearchResult(
    val accommodationId: String,
    val accommodationName: String,
    val accommodationType: AccommodationType,
    val region: String,
    val address: String,
    val roomName: String,
    val maxOccupancy: Int,
    val totalPrice: java.math.BigDecimal,
)
