package com.ota.supplier.dto

import java.math.BigDecimal

data class SupplierSearchResponse(
    val properties: List<SupplierProperty>,
)

data class SupplierProperty(
    val supplierId: String,
    val propertyId: String,
    val propertyName: String,
    val propertyType: String,
    val region: String,
    val address: String,
    val roomName: String,
    val maxOccupancy: Int,
    val totalPrice: BigDecimal,
)
