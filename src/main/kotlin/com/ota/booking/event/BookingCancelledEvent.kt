package com.ota.booking.event

import java.time.LocalDate

data class BookingCancelledEvent(
    val bookingId: Long,
    val roomId: Long,
    val checkIn: LocalDate,
    val checkOut: LocalDate,
)
