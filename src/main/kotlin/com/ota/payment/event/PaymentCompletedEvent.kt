package com.ota.payment.event

data class PaymentCompletedEvent(
    val paymentId: Long,
    val bookingId: Long,
)
