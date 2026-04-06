package com.ota.booking.domain

import com.ota.common.domain.BaseEntity
import com.ota.common.exception.InvalidArgumentException
import com.ota.common.exception.InvalidStateException
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.Index
import jakarta.persistence.Table
import java.math.BigDecimal
import java.time.LocalDate

@Entity
@Table(
    name = "bookings",
    indexes = [Index(name = "idx_booking_guest_status", columnList = "guest_id, status")],
)
class Booking(

    @Column(name = "guest_id", nullable = false)
    val guestId: Long,

    @Column(name = "room_id", nullable = false)
    val roomId: Long,

    @Column(name = "accommodation_id", nullable = false)
    val accommodationId: Long,

    @Column(nullable = false)
    val checkIn: LocalDate,

    @Column(nullable = false)
    val checkOut: LocalDate,

    @Column(nullable = false)
    val guestCount: Int,

    @Column(nullable = false)
    val totalPrice: BigDecimal,

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    var status: BookingStatus = BookingStatus.PENDING,

    @Column(nullable = false, unique = true)
    val bookingNumber: String,

) : BaseEntity() {

    init {
        if (guestCount < 1) throw InvalidArgumentException(message = "투숙 인원은 1 이상이어야 합니다.")
        if (!checkOut.isAfter(checkIn)) throw InvalidArgumentException(message = "체크아웃($checkOut)은 체크인($checkIn)보다 이후여야 합니다.")
        if (totalPrice < BigDecimal.ZERO) throw InvalidArgumentException(message = "총 금액은 0 이상이어야 합니다.")
    }

    fun confirm() {
        if (status != BookingStatus.PENDING) {
            throw InvalidStateException(message = "PENDING 상태에서만 확정할 수 있습니다. 현재: $status")
        }
        status = BookingStatus.CONFIRMED
    }

    fun cancel() {
        if (status != BookingStatus.CONFIRMED) {
            throw InvalidStateException(message = "CONFIRMED 상태에서만 취소할 수 있습니다. 현재: $status")
        }
        if (!checkIn.isAfter(LocalDate.now())) {
            throw InvalidStateException(message = "체크인 날짜 이전에만 취소할 수 있습니다.")
        }
        status = BookingStatus.CANCELLED
    }

    fun expire() {
        if (status != BookingStatus.PENDING) {
            throw InvalidStateException(message = "PENDING 상태에서만 만료할 수 있습니다. 현재: $status")
        }
        status = BookingStatus.CANCELLED
    }

    fun complete() {
        if (status != BookingStatus.CONFIRMED) {
            throw InvalidStateException(message = "CONFIRMED 상태에서만 완료할 수 있습니다. 현재: $status")
        }
        if (!checkIn.isBefore(LocalDate.now())) {
            throw InvalidStateException(message = "체크인 날짜가 경과해야 완료할 수 있습니다.")
        }
        status = BookingStatus.COMPLETED
    }
}
