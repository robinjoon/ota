package com.ota.booking.event

import java.time.LocalDate

data class BookingConfirmedEvent(
    val bookingId: Long,
    val roomId: Long,
    val checkIn: LocalDate,
    val checkOut: LocalDate,
)
