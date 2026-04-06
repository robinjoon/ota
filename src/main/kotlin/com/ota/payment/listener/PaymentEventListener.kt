package com.ota.payment.listener

import com.ota.booking.event.BookingCancelledEvent
import com.ota.payment.service.PaymentService
import org.springframework.stereotype.Component
import org.springframework.transaction.event.TransactionPhase
import org.springframework.transaction.event.TransactionalEventListener

@Component
class PaymentEventListener(
    private val paymentService: PaymentService,
) {

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    fun onBookingCancelled(event: BookingCancelledEvent) {
        paymentService.refund(event.bookingId)
    }
}
