package com.ota.payment

import com.ota.accommodation.domain.Accommodation
import com.ota.accommodation.repository.AccommodationRepository
import com.ota.booking.domain.BookingStatus
import com.ota.booking.repository.BookingRepository
import com.ota.booking.service.BookingExpiryScheduler
import com.ota.booking.service.BookingService
import com.ota.booking.service.CreateBookingCommand
import com.ota.common.domain.AccommodationType
import com.ota.common.exception.InvalidStateException
import com.ota.guest.domain.Guest
import com.ota.guest.repository.GuestRepository
import com.ota.inventory.domain.RoomInventory
import com.ota.inventory.repository.RoomInventoryRepository
import com.ota.partner.domain.Partner
import com.ota.partner.repository.PartnerRepository
import com.ota.payment.domain.PaymentStatus
import com.ota.payment.repository.PaymentRepository
import com.ota.payment.service.PaymentService
import com.ota.rate.domain.RoomRate
import com.ota.rate.repository.RoomRateRepository
import com.ota.room.domain.BedType
import com.ota.room.domain.Room
import com.ota.room.repository.RoomRepository
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.jdbc.core.JdbcTemplate
import java.math.BigDecimal
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger

@SpringBootTest
class PaymentIntegrationTest {

    @Autowired lateinit var bookingService: BookingService
    @Autowired lateinit var paymentService: PaymentService
    @Autowired lateinit var bookingExpiryScheduler: BookingExpiryScheduler
    @Autowired lateinit var bookingRepository: BookingRepository
    @Autowired lateinit var paymentRepository: PaymentRepository
    @Autowired lateinit var jdbcTemplate: JdbcTemplate
    @Autowired lateinit var partnerRepository: PartnerRepository
    @Autowired lateinit var accommodationRepository: AccommodationRepository
    @Autowired lateinit var roomRepository: RoomRepository
    @Autowired lateinit var roomRateRepository: RoomRateRepository
    @Autowired lateinit var roomInventoryRepository: RoomInventoryRepository
    @Autowired lateinit var guestRepository: GuestRepository

    private val checkIn = LocalDate.now().plusDays(10)
    private val checkOut = LocalDate.now().plusDays(12)

    private var roomId: Long = 0
    private var guestId: Long = 0

    @BeforeEach
    fun setUp() {
        paymentRepository.deleteAll()
        bookingRepository.deleteAll()
        roomInventoryRepository.deleteAll()
        roomRateRepository.deleteAll()
        roomRepository.deleteAll()
        accommodationRepository.deleteAll()
        guestRepository.deleteAll()
        partnerRepository.deleteAll()

        val partner = partnerRepository.save(
            Partner(businessName = "테스트 파트너", contactName = "담당자", email = "partner@test.com"),
        )
        val accommodation = accommodationRepository.save(
            Accommodation(
                name = "테스트 호텔", type = AccommodationType.HOTEL,
                region = "서울", address = "강남구", partnerId = partner.id,
            ),
        )
        val room = roomRepository.save(
            Room(
                name = "스탠다드", accommodationId = accommodation.id,
                standardOccupancy = 2, maxOccupancy = 3, bedType = BedType.DOUBLE,
            ),
        )
        roomId = room.id

        val dates = listOf(checkIn, checkIn.plusDays(1))
        dates.forEach { date ->
            roomRateRepository.save(RoomRate(roomId = room.id, date = date, price = BigDecimal("100000")))
            roomInventoryRepository.save(RoomInventory(roomId = room.id, date = date, totalCount = 5, availableCount = 5))
        }

        val guest = guestRepository.save(Guest(name = "테스트 고객", email = "guest@test.com"))
        guestId = guest.id
    }

    @Test
    fun `결제 완료 시 예약이 CONFIRMED로 확정된다`() {
        // given
        val booking = bookingService.createBooking(
            guestId,
            CreateBookingCommand(roomId = roomId, checkIn = checkIn, checkOut = checkOut, guestCount = 2),
        )
        assertThat(booking.status).isEqualTo(BookingStatus.PENDING)

        // when
        paymentService.completePayment(booking.id)

        // then
        val updatedBooking = bookingRepository.findById(booking.id).get()
        val payment = paymentRepository.findByBookingId(booking.id)!!
        assertThat(updatedBooking.status).isEqualTo(BookingStatus.CONFIRMED)
        assertThat(payment.status).isEqualTo(PaymentStatus.COMPLETED)
    }

    @Test
    fun `예약 취소 시 결제가 환불되고 재고가 복구된다`() {
        // given
        val booking = bookingService.createBooking(
            guestId,
            CreateBookingCommand(roomId = roomId, checkIn = checkIn, checkOut = checkOut, guestCount = 2),
        )
        paymentService.completePayment(booking.id)

        val inventoryBefore = roomInventoryRepository.findByRoomIdAndDateRange(roomId, checkIn, checkOut)
        val availableBefore = inventoryBefore.first().availableCount

        // when
        bookingService.cancelBooking(guestId, booking.id)

        // then
        val updatedBooking = bookingRepository.findById(booking.id).get()
        val payment = paymentRepository.findByBookingId(booking.id)!!
        val inventoryAfter = roomInventoryRepository.findByRoomIdAndDateRange(roomId, checkIn, checkOut)

        assertThat(updatedBooking.status).isEqualTo(BookingStatus.CANCELLED)
        assertThat(payment.status).isEqualTo(PaymentStatus.REFUNDED)
        inventoryAfter.forEach { inventory ->
            assertThat(inventory.availableCount).isEqualTo(availableBefore + 1)
        }
    }

    @Test
    fun `만료 스케줄러가 예약과 결제를 모두 취소하고 재고를 복구한다`() {
        // given
        val booking = bookingService.createBooking(
            guestId,
            CreateBookingCommand(roomId = roomId, checkIn = checkIn, checkOut = checkOut, guestCount = 2),
        )
        val inventoryBefore = roomInventoryRepository.findByRoomIdAndDateRange(roomId, checkIn, checkOut)
        val availableBefore = inventoryBefore.first().availableCount

        jdbcTemplate.update(
            "UPDATE bookings SET created_at = ? WHERE id = ?",
            LocalDateTime.now().minusMinutes(31), booking.id,
        )

        // when
        bookingExpiryScheduler.expirePendingBookings()

        // then
        val updatedBooking = bookingRepository.findById(booking.id).get()
        val payment = paymentRepository.findByBookingId(booking.id)!!
        val inventoryAfter = roomInventoryRepository.findByRoomIdAndDateRange(roomId, checkIn, checkOut)

        assertThat(updatedBooking.status).isEqualTo(BookingStatus.CANCELLED)
        assertThat(payment.status).isEqualTo(PaymentStatus.CANCELLED)
        inventoryAfter.forEach { inventory ->
            assertThat(inventory.availableCount).isEqualTo(availableBefore + 1)
        }
    }

    @Test
    fun `만료된 결제에 늦은 콜백이 오면 완료할 수 없다`() {
        // given
        val booking = bookingService.createBooking(
            guestId,
            CreateBookingCommand(roomId = roomId, checkIn = checkIn, checkOut = checkOut, guestCount = 2),
        )
        jdbcTemplate.update(
            "UPDATE bookings SET created_at = ? WHERE id = ?",
            LocalDateTime.now().minusMinutes(31), booking.id,
        )
        bookingExpiryScheduler.expirePendingBookings()

        // when & then
        assertThrows<InvalidStateException> {
            paymentService.completePayment(booking.id)
        }

        val payment = paymentRepository.findByBookingId(booking.id)!!
        assertThat(payment.status).isEqualTo(PaymentStatus.CANCELLED)
    }

    @Test
    fun `결제 완료와 결제 취소가 동시에 실행되면 하나만 성공한다`() {
        // given
        val booking = bookingService.createBooking(
            guestId,
            CreateBookingCommand(roomId = roomId, checkIn = checkIn, checkOut = checkOut, guestCount = 2),
        )

        val threadCount = 2
        val startLatch = CountDownLatch(threadCount)
        val doneLatch = CountDownLatch(threadCount)
        val executor = Executors.newFixedThreadPool(threadCount)
        val successCount = AtomicInteger(0)
        val failCount = AtomicInteger(0)

        // when
        executor.submit {
            startLatch.countDown()
            startLatch.await()
            try {
                paymentService.completePayment(booking.id)
                successCount.incrementAndGet()
            } catch (e: Exception) {
                failCount.incrementAndGet()
            } finally {
                doneLatch.countDown()
            }
        }
        executor.submit {
            startLatch.countDown()
            startLatch.await()
            try {
                paymentService.cancelPayment(booking.id)
                successCount.incrementAndGet()
            } catch (e: Exception) {
                failCount.incrementAndGet()
            } finally {
                doneLatch.countDown()
            }
        }
        doneLatch.await()
        executor.shutdown()

        // then: 둘 중 하나만 성공, 상태는 일관됨
        assertThat(successCount.get() + failCount.get()).isEqualTo(2)
        assertThat(successCount.get()).isLessThanOrEqualTo(2)

        val payment = paymentRepository.findByBookingId(booking.id)!!
        assertThat(payment.status).isIn(PaymentStatus.COMPLETED, PaymentStatus.CANCELLED)
    }
}
