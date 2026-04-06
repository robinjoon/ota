package com.ota.booking.domain

import com.ota.common.exception.InvalidArgumentException
import com.ota.common.exception.InvalidStateException
import com.ota.fixture.createBooking
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.math.BigDecimal
import java.time.LocalDate

class BookingTest {

    @Test
    fun `CONFIRMED 상태에서 취소할 수 있다`() {
        // given
        val booking = createBooking(status = BookingStatus.CONFIRMED)

        // when
        booking.cancel()

        // then
        assertThat(booking.status).isEqualTo(BookingStatus.CANCELLED)
    }

    @Test
    fun `CANCELLED 상태에서 취소하면 예외가 발생한다`() {
        // given
        val booking = createBooking(status = BookingStatus.CANCELLED)

        // when & then
        assertThrows<InvalidStateException> { booking.cancel() }
    }

    @Test
    fun `COMPLETED 상태에서 취소하면 예외가 발생한다`() {
        // given
        val booking = createBooking(status = BookingStatus.COMPLETED)

        // when & then
        assertThrows<InvalidStateException> { booking.cancel() }
    }

    @Test
    fun `체크인 날짜가 오늘 이전이면 취소할 수 없다`() {
        // given
        val booking = createBooking(
            status = BookingStatus.CONFIRMED,
            checkIn = LocalDate.now().minusDays(1),
            checkOut = LocalDate.now().plusDays(1),
        )

        // when & then
        assertThrows<InvalidStateException> { booking.cancel() }
    }

    @Test
    fun `체크인 날짜가 경과한 CONFIRMED 예약을 완료할 수 있다`() {
        // given
        val booking = createBooking(
            status = BookingStatus.CONFIRMED,
            checkIn = LocalDate.now().minusDays(2),
            checkOut = LocalDate.now().minusDays(1),
        )

        // when
        booking.complete()

        // then
        assertThat(booking.status).isEqualTo(BookingStatus.COMPLETED)
    }

    @Test
    fun `체크인 날짜가 경과하지 않은 예약은 완료할 수 없다`() {
        // given
        val booking = createBooking(
            status = BookingStatus.CONFIRMED,
            checkIn = LocalDate.now().plusDays(3),
            checkOut = LocalDate.now().plusDays(5),
        )

        // when & then
        assertThrows<InvalidStateException> { booking.complete() }
    }

    @Test
    fun `체크인 당일에는 완료할 수 없다`() {
        // given
        val booking = createBooking(
            status = BookingStatus.CONFIRMED,
            checkIn = LocalDate.now(),
            checkOut = LocalDate.now().plusDays(2),
        )

        // when & then
        assertThrows<InvalidStateException> { booking.complete() }
    }

    @Test
    fun `CANCELLED 상태에서 완료하면 예외가 발생한다`() {
        // given
        val booking = createBooking(
            status = BookingStatus.CANCELLED,
            checkIn = LocalDate.now().minusDays(2),
            checkOut = LocalDate.now().minusDays(1),
        )

        // when & then
        assertThrows<InvalidStateException> { booking.complete() }
    }

    @Test
    fun `총 금액이 음수이면 예외가 발생한다`() {
        // when & then
        assertThrows<InvalidArgumentException> {
            createBooking(totalPrice = BigDecimal("-1000"))
        }
    }

    @Test
    fun `투숙 인원은 1 이상이어야 한다`() {
        // when & then
        assertThrows<InvalidArgumentException> {
            createBooking(guestCount = 0)
        }
    }

    @Test
    fun `체크아웃은 체크인보다 이후여야 한다`() {
        // when & then
        assertThrows<InvalidArgumentException> {
            createBooking(
                checkIn = LocalDate.of(2026, 4, 12),
                checkOut = LocalDate.of(2026, 4, 10),
            )
        }
    }

    // --- confirm ---

    @Test
    fun `PENDING 상태에서 확정할 수 있다`() {
        // given
        val booking = createBooking(status = BookingStatus.PENDING)

        // when
        booking.confirm()

        // then
        assertThat(booking.status).isEqualTo(BookingStatus.CONFIRMED)
    }

    @Test
    fun `CONFIRMED 상태에서 확정하면 예외가 발생한다`() {
        // given
        val booking = createBooking(status = BookingStatus.CONFIRMED)

        // when & then
        assertThrows<InvalidStateException> { booking.confirm() }
    }

    @Test
    fun `CANCELLED 상태에서 확정하면 예외가 발생한다`() {
        // given
        val booking = createBooking(status = BookingStatus.CANCELLED)

        // when & then
        assertThrows<InvalidStateException> { booking.confirm() }
    }

    // --- expire ---

    @Test
    fun `PENDING 상태에서 만료할 수 있다`() {
        // given
        val booking = createBooking(status = BookingStatus.PENDING)

        // when
        booking.expire()

        // then
        assertThat(booking.status).isEqualTo(BookingStatus.CANCELLED)
    }

    @Test
    fun `CONFIRMED 상태에서 만료하면 예외가 발생한다`() {
        // given
        val booking = createBooking(status = BookingStatus.CONFIRMED)

        // when & then
        assertThrows<InvalidStateException> { booking.expire() }
    }

    @Test
    fun `CANCELLED 상태에서 만료하면 예외가 발생한다`() {
        // given
        val booking = createBooking(status = BookingStatus.CANCELLED)

        // when & then
        assertThrows<InvalidStateException> { booking.expire() }
    }
}
