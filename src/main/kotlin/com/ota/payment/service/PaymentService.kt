package com.ota.payment.service

import com.ota.common.exception.NotFoundException
import com.ota.payment.domain.Payment
import com.ota.payment.event.PaymentCompletedEvent
import com.ota.payment.repository.PaymentRepository
import org.springframework.context.ApplicationEventPublisher
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.math.BigDecimal

@Service
class PaymentService(
    private val paymentRepository: PaymentRepository,
    private val eventPublisher: ApplicationEventPublisher,
) {

    @Transactional
    fun createPayment(bookingId: Long, amount: BigDecimal): Payment {
        val payment = Payment(bookingId = bookingId, amount = amount)
        return paymentRepository.save(payment)
    }

    @Transactional
    fun completePayment(bookingId: Long) {
        val payment = paymentRepository.findByBookingId(bookingId)
            ?: throw NotFoundException("PAYMENT_NOT_FOUND", "결제 정보를 찾을 수 없습니다.")
        payment.complete()
        eventPublisher.publishEvent(PaymentCompletedEvent(payment.id, payment.bookingId))
    }

    @Transactional
    fun cancelPayment(bookingId: Long) {
        val payment = paymentRepository.findByBookingId(bookingId)
            ?: throw NotFoundException("PAYMENT_NOT_FOUND", "결제 정보를 찾을 수 없습니다.")
        payment.cancel()
    }

    @Transactional
    fun refund(bookingId: Long) {
        val payment = paymentRepository.findByBookingId(bookingId)
            ?: throw NotFoundException("PAYMENT_NOT_FOUND", "결제 정보를 찾을 수 없습니다.")
        payment.refund()
    }
}
