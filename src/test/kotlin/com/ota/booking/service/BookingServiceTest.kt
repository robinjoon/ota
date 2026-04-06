package com.ota.booking.service

import com.ota.booking.domain.Booking
import com.ota.booking.domain.BookingStatus
import com.ota.booking.repository.BookingRepository
import com.ota.common.exception.ForbiddenException
import com.ota.common.exception.NotFoundException
import com.ota.fixture.createBooking
import com.ota.guest.service.GuestService
import com.ota.inventory.service.InventoryService
import com.ota.payment.service.PaymentService
import com.ota.rate.service.RoomRateService
import com.ota.room.service.RoomService
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.InjectMocks
import org.mockito.Mock
import org.mockito.junit.jupiter.MockitoExtension
import org.mockito.kotlin.any
import org.mockito.kotlin.argThat
import org.mockito.kotlin.doThrow
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import org.springframework.context.ApplicationEventPublisher
import java.math.BigDecimal
import java.time.LocalDate
import java.util.Optional

@ExtendWith(MockitoExtension::class)
class BookingServiceTest {

    @Mock lateinit var bookingRepository: BookingRepository
    @Mock lateinit var inventoryService: InventoryService
    @Mock lateinit var guestService: GuestService
    @Mock lateinit var roomService: RoomService
    @Mock lateinit var roomRateService: RoomRateService
    @Mock lateinit var paymentService: PaymentService
    @Mock lateinit var eventPublisher: ApplicationEventPublisher

    @InjectMocks
    lateinit var bookingService: BookingService

    private val guestId = 1L
    private val roomId = 10L
    private val accommodationId = 5L
    private val checkIn = LocalDate.now().plusDays(3)
    private val checkOut = LocalDate.now().plusDays(5)

    // --- 예약 생성 ---

    @Test
    fun `예약을 생성하면 PENDING 상태로 저장되고 결제가 생성된다`() {
        // given
        whenever(roomService.getAccommodationId(roomId)).thenReturn(accommodationId)
        whenever(roomRateService.calculateTotalPrice(roomId, checkIn, checkOut)).thenReturn(BigDecimal("220000"))
        whenever(bookingRepository.save(any<Booking>())).thenAnswer { it.arguments[0] }

        val command = CreateBookingCommand(roomId = roomId, checkIn = checkIn, checkOut = checkOut, guestCount = 2)

        // when
        val booking = bookingService.createBooking(guestId, command)

        // then
        verify(guestService).verifyExists(guestId)
        verify(inventoryService).decreaseStock(roomId, checkIn, checkOut)
        verify(bookingRepository).save(any())
        verify(paymentService).createPayment(booking.id, BigDecimal("220000"))
        assertThat(booking.totalPrice).isEqualByComparingTo(BigDecimal("220000"))
        assertThat(booking.status).isEqualTo(BookingStatus.PENDING)
    }

    @Test
    fun `존재하지 않는 고객으로 예약하면 예외가 발생한다`() {
        // given
        doThrow(NotFoundException("GUEST_NOT_FOUND", "고객을 찾을 수 없습니다."))
            .whenever(guestService).verifyExists(999L)

        val command = CreateBookingCommand(roomId = roomId, checkIn = checkIn, checkOut = checkOut, guestCount = 2)

        // when & then
        assertThrows<NotFoundException> {
            bookingService.createBooking(999L, command)
        }
    }

    @Test
    fun `존재하지 않는 객실로 예약하면 예외가 발생한다`() {
        // given
        doThrow(NotFoundException("ROOM_NOT_FOUND", "객실을 찾을 수 없습니다."))
            .whenever(roomService).getAccommodationId(999L)

        val command = CreateBookingCommand(roomId = 999L, checkIn = checkIn, checkOut = checkOut, guestCount = 2)

        // when & then
        assertThrows<NotFoundException> {
            bookingService.createBooking(guestId, command)
        }
    }

    // --- 예약 확정 ---

    @Test
    fun `PENDING 예약을 확정하면 CONFIRMED로 변경되고 이벤트가 발행된다`() {
        // given
        val booking = createBooking(
            status = BookingStatus.PENDING,
            roomId = roomId,
            checkIn = checkIn,
            checkOut = checkOut,
        )
        whenever(bookingRepository.findById(1L)).thenReturn(Optional.of(booking))

        // when
        bookingService.confirmBooking(1L)

        // then
        assertThat(booking.status).isEqualTo(BookingStatus.CONFIRMED)
        verify(eventPublisher).publishEvent(argThat<Any> { this is com.ota.booking.event.BookingConfirmedEvent })
    }

    // --- 예약 취소 ---

    @Test
    fun `예약을 취소하면 상태가 변경되고 재고가 복구되고 이벤트가 발행된다`() {
        // given
        val booking = createBooking(guestId = guestId, roomId = roomId, checkIn = checkIn, checkOut = checkOut)
        whenever(bookingRepository.findById(1L)).thenReturn(Optional.of(booking))

        // when
        bookingService.cancelBooking(guestId, 1L)

        // then
        assertThat(booking.status).isEqualTo(BookingStatus.CANCELLED)
        verify(inventoryService).restoreStock(roomId, checkIn, checkOut)
        verify(eventPublisher).publishEvent(argThat<Any> { this is com.ota.booking.event.BookingCancelledEvent })
    }

    @Test
    fun `다른 고객의 예약을 취소하면 예외가 발생한다`() {
        // given
        val booking = createBooking(guestId = 1L)
        whenever(bookingRepository.findById(1L)).thenReturn(Optional.of(booking))

        // when & then
        assertThrows<ForbiddenException> {
            bookingService.cancelBooking(999L, 1L)
        }
    }

    @Test
    fun `존재하지 않는 예약을 취소하면 예외가 발생한다`() {
        // given
        whenever(bookingRepository.findById(999L)).thenReturn(Optional.empty())

        // when & then
        assertThrows<NotFoundException> {
            bookingService.cancelBooking(guestId, 999L)
        }
    }

    // --- 예약 조회 ---

    @Test
    fun `예약 ID로 조회할 수 있다`() {
        // given
        val booking = createBooking(guestId = guestId)
        whenever(bookingRepository.findById(1L)).thenReturn(Optional.of(booking))

        // when
        val result = bookingService.findById(1L)

        // then
        assertThat(result.guestId).isEqualTo(guestId)
    }

    @Test
    fun `존재하지 않는 예약을 조회하면 예외가 발생한다`() {
        // given
        whenever(bookingRepository.findById(999L)).thenReturn(Optional.empty())

        // when & then
        assertThrows<NotFoundException> {
            bookingService.findById(999L)
        }
    }
}
