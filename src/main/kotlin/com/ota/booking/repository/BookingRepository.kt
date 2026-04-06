package com.ota.booking.repository

import com.ota.booking.domain.Booking
import com.ota.booking.domain.BookingStatus
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository
import java.time.LocalDateTime

interface BookingRepository : JpaRepository<Booking, Long> {

    fun findByGuestId(guestId: Long, pageable: Pageable): Page<Booking>

    fun findByGuestIdAndStatus(guestId: Long, status: BookingStatus, pageable: Pageable): Page<Booking>

    fun findByStatusAndCreatedAtBefore(status: BookingStatus, createdAt: LocalDateTime): List<Booking>
}
