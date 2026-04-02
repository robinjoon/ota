package com.ota.fixture

import com.ota.booking.domain.Booking
import com.ota.booking.domain.BookingStatus
import java.math.BigDecimal
import java.time.LocalDate
import java.util.UUID

fun createBooking(
    guestId: Long = 1L,
    roomId: Long = 1L,
    accommodationId: Long = 1L,
    checkIn: LocalDate = LocalDate.now().plusDays(3),
    checkOut: LocalDate = LocalDate.now().plusDays(5),
    guestCount: Int = 2,
    totalPrice: BigDecimal = BigDecimal("200000"),
    status: BookingStatus = BookingStatus.CONFIRMED,
    bookingNumber: String = UUID.randomUUID().toString().substring(0, 8).uppercase(),
) = Booking(
    guestId = guestId,
    roomId = roomId,
    accommodationId = accommodationId,
    checkIn = checkIn,
    checkOut = checkOut,
    guestCount = guestCount,
    totalPrice = totalPrice,
    status = status,
    bookingNumber = bookingNumber,
)
