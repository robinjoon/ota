package com.ota.supplier.client

import com.ota.supplier.dto.SupplierSearchResponse
import java.time.LocalDate

interface SupplierClient {

    fun searchProperties(
        checkIn: LocalDate,
        checkOut: LocalDate,
        region: String?,
        guestCount: Int?,
    ): SupplierSearchResponse
}
