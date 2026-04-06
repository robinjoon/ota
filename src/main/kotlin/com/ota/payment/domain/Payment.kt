package com.ota.payment.domain

import com.ota.common.domain.BaseEntity
import com.ota.common.exception.InvalidStateException
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.Table
import jakarta.persistence.Version
import java.math.BigDecimal

@Entity
@Table(name = "payments")
class Payment(

    @Column(name = "booking_id", nullable = false, unique = true)
    val bookingId: Long,

    @Column(nullable = false)
    val amount: BigDecimal,

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    var status: PaymentStatus = PaymentStatus.PENDING,

) : BaseEntity() {

    @Version
    var version: Long = 0
        protected set

    fun complete() {
        if (status != PaymentStatus.PENDING) {
            throw InvalidStateException(message = "PENDING 상태에서만 완료할 수 있습니다. 현재: $status")
        }
        status = PaymentStatus.COMPLETED
    }

    fun cancel() {
        if (status != PaymentStatus.PENDING) {
            throw InvalidStateException(message = "PENDING 상태에서만 취소할 수 있습니다. 현재: $status")
        }
        status = PaymentStatus.CANCELLED
    }

    fun refund() {
        if (status != PaymentStatus.COMPLETED) {
            throw InvalidStateException(message = "COMPLETED 상태에서만 환불할 수 있습니다. 현재: $status")
        }
        status = PaymentStatus.REFUNDED
    }
}
