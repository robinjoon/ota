package com.ota.booking.listener

import com.ota.booking.service.BookingService
import com.ota.payment.event.PaymentCompletedEvent
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional
import org.springframework.transaction.event.TransactionPhase
import org.springframework.transaction.event.TransactionalEventListener

@Component
class BookingEventListener(
    private val bookingService: BookingService,
) {

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    fun onPaymentCompleted(event: PaymentCompletedEvent) {
        bookingService.confirmBooking(event.bookingId)
    }
}
