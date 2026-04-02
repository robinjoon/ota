package com.ota.booking.domain

import com.ota.common.domain.BaseEntity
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
    var status: BookingStatus = BookingStatus.CONFIRMED,

    @Column(nullable = false, unique = true)
    val bookingNumber: String,

) : BaseEntity() {

    init {
        require(guestCount >= 1) { "투숙 인원은 1 이상이어야 합니다." }
        require(checkOut.isAfter(checkIn)) { "체크아웃($checkOut)은 체크인($checkIn)보다 이후여야 합니다." }
        require(totalPrice >= BigDecimal.ZERO) { "총 금액은 0 이상이어야 합니다." }
    }

    fun cancel() {
        require(status == BookingStatus.CONFIRMED) {
            "CONFIRMED 상태에서만 취소할 수 있습니다. 현재: $status"
        }
        require(checkIn.isAfter(LocalDate.now())) {
            "체크인 날짜 이전에만 취소할 수 있습니다."
        }
        status = BookingStatus.CANCELLED
    }

    fun complete() {
        require(status == BookingStatus.CONFIRMED) {
            "CONFIRMED 상태에서만 완료할 수 있습니다. 현재: $status"
        }
        require(checkIn.isBefore(LocalDate.now())) {
            "체크인 날짜가 경과해야 완료할 수 있습니다."
        }
        status = BookingStatus.COMPLETED
    }
}
