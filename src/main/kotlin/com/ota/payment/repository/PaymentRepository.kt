package com.ota.payment.repository

import com.ota.payment.domain.Payment
import org.springframework.data.jpa.repository.JpaRepository

interface PaymentRepository : JpaRepository<Payment, Long> {

    fun findByBookingId(bookingId: Long): Payment?
}
