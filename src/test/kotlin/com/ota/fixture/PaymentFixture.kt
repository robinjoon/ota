package com.ota.fixture

import com.ota.payment.domain.Payment
import com.ota.payment.domain.PaymentStatus
import java.math.BigDecimal

fun createPayment(
    bookingId: Long = 1L,
    amount: BigDecimal = BigDecimal("200000"),
    status: PaymentStatus = PaymentStatus.PENDING,
) = Payment(
    bookingId = bookingId,
    amount = amount,
    status = status,
)
