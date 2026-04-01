package com.ota.booking.domain

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.math.BigDecimal
import java.time.LocalDate

class BookingTest {

    @Test
    fun `CONFIRMED 상태에서 취소할 수 있다`() {
        val booking = createBooking(status = BookingStatus.CONFIRMED)

        booking.cancel()

        assertThat(booking.status).isEqualTo(BookingStatus.CANCELLED)
    }

    @Test
    fun `CANCELLED 상태에서 취소하면 예외가 발생한다`() {
        val booking = createBooking(status = BookingStatus.CANCELLED)

        assertThrows<IllegalArgumentException> { booking.cancel() }
    }

    @Test
    fun `COMPLETED 상태에서 취소하면 예외가 발생한다`() {
        val booking = createBooking(status = BookingStatus.COMPLETED)

        assertThrows<IllegalArgumentException> { booking.cancel() }
    }

    @Test
    fun `체크인 날짜가 오늘 이전이면 취소할 수 없다`() {
        val booking = createBooking(
            status = BookingStatus.CONFIRMED,
            checkIn = LocalDate.now().minusDays(1),
        )

        assertThrows<IllegalArgumentException> { booking.cancel() }
    }

    @Test
    fun `CONFIRMED 상태에서 완료할 수 있다`() {
        val booking = createBooking(status = BookingStatus.CONFIRMED)

        booking.complete()

        assertThat(booking.status).isEqualTo(BookingStatus.COMPLETED)
    }

    @Test
    fun `CANCELLED 상태에서 완료하면 예외가 발생한다`() {
        val booking = createBooking(status = BookingStatus.CANCELLED)

        assertThrows<IllegalArgumentException> { booking.complete() }
    }

    @Test
    fun `투숙 인원은 1 이상이어야 한다`() {
        assertThrows<IllegalArgumentException> {
            createBooking(guestCount = 0)
        }
    }

    @Test
    fun `체크아웃은 체크인보다 이후여야 한다`() {
        assertThrows<IllegalArgumentException> {
            createBooking(
                checkIn = LocalDate.of(2026, 4, 12),
                checkOut = LocalDate.of(2026, 4, 10),
            )
        }
    }

    private fun createBooking(
        guestId: Long = 1L,
        roomId: Long = 1L,
        accommodationId: Long = 1L,
        checkIn: LocalDate = LocalDate.now().plusDays(3),
        checkOut: LocalDate = LocalDate.now().plusDays(5),
        guestCount: Int = 2,
        totalPrice: BigDecimal = BigDecimal("200000"),
        status: BookingStatus = BookingStatus.CONFIRMED,
    ) = Booking(
        guestId = guestId,
        roomId = roomId,
        accommodationId = accommodationId,
        checkIn = checkIn,
        checkOut = checkOut,
        guestCount = guestCount,
        totalPrice = totalPrice,
        status = status,
        bookingNumber = "TEST0001",
    )
}
