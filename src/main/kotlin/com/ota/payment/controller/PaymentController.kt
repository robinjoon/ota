package com.ota.payment.controller

import com.ota.common.dto.ApiResponse
import com.ota.payment.service.PaymentService
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RestController

@RestController
class PaymentController(
    private val paymentService: PaymentService,
) {

    @PostMapping("/api/payments/{bookingId}/complete")
    fun completePayment(
        @PathVariable bookingId: Long,
    ): ResponseEntity<ApiResponse<Unit>> {
        paymentService.completePayment(bookingId)
        return ResponseEntity.ok(ApiResponse.ok(Unit))
    }
}
