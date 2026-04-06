package com.ota.supplier.client

import com.ota.supplier.dto.SupplierProperty
import com.ota.supplier.dto.SupplierSearchResponse
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component
import java.math.BigDecimal
import java.time.LocalDate
import java.time.temporal.ChronoUnit

@Component
class MockSupplierClient : SupplierClient {

    private val log = LoggerFactory.getLogger(javaClass)

    override fun searchProperties(
        checkIn: LocalDate,
        checkOut: LocalDate,
        region: String?,
        guestCount: Int?,
    ): SupplierSearchResponse {
        log.info("Mock Supplier 검색: checkIn={}, checkOut={}, region={}, guestCount={}", checkIn, checkOut, region, guestCount)
        val nights = ChronoUnit.DAYS.between(checkIn, checkOut)

        val properties = listOf(
            SupplierProperty(
                supplierId = "vendorA",
                propertyId = "P001",
                propertyName = "Supplier 호텔 A",
                propertyType = "hotel",
                region = region ?: "서울",
                address = "Supplier 주소 A",
                roomName = "Deluxe Room",
                maxOccupancy = 3,
                totalPrice = BigDecimal("90000").multiply(BigDecimal(nights)),
            ),
            SupplierProperty(
                supplierId = "vendorA",
                propertyId = "P002",
                propertyName = "Supplier 펜션 B",
                propertyType = "pension",
                region = region ?: "제주",
                address = "Supplier 주소 B",
                roomName = "Standard Room",
                maxOccupancy = 4,
                totalPrice = BigDecimal("75000").multiply(BigDecimal(nights)),
            ),
        )

        val filtered = properties.filter { property ->
            (region == null || property.region == region) &&
                (guestCount == null || property.maxOccupancy >= guestCount)
        }

        return SupplierSearchResponse(properties = filtered)
    }
}
