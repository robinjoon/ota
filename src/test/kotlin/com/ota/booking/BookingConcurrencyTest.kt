package com.ota.booking

import com.ota.accommodation.domain.Accommodation
import com.ota.accommodation.domain.AccommodationType
import com.ota.accommodation.repository.AccommodationRepository
import com.ota.booking.service.BookingService
import com.ota.booking.service.CreateBookingCommand
import com.ota.guest.domain.Guest
import com.ota.guest.repository.GuestRepository
import com.ota.inventory.domain.RoomInventory
import com.ota.inventory.repository.RoomInventoryRepository
import com.ota.partner.domain.Partner
import com.ota.partner.repository.PartnerRepository
import com.ota.rate.domain.RoomRate
import com.ota.rate.repository.RoomRateRepository
import com.ota.room.domain.BedType
import com.ota.room.domain.Room
import com.ota.room.repository.RoomRepository
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import java.math.BigDecimal
import java.time.LocalDate
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger

@SpringBootTest
class BookingConcurrencyTest {

    @Autowired lateinit var bookingService: BookingService
    @Autowired lateinit var partnerRepository: PartnerRepository
    @Autowired lateinit var accommodationRepository: AccommodationRepository
    @Autowired lateinit var roomRepository: RoomRepository
    @Autowired lateinit var roomRateRepository: RoomRateRepository
    @Autowired lateinit var roomInventoryRepository: RoomInventoryRepository
    @Autowired lateinit var guestRepository: GuestRepository

    private val checkIn = LocalDate.now().plusDays(10)
    private val checkOut = LocalDate.now().plusDays(12)

    private var roomId: Long = 0
    private val guestIds = mutableListOf<Long>()

    @BeforeEach
    fun setUp() {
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

        // 재고 1개씩만 설정 (동시 예약 충돌 유도)
        val dates = listOf(checkIn, checkIn.plusDays(1))
        dates.forEach { date ->
            roomRateRepository.save(RoomRate(roomId = room.id, date = date, price = BigDecimal("100000")))
            roomInventoryRepository.save(RoomInventory(roomId = room.id, date = date, totalCount = 1, availableCount = 1))
        }

        // 고객 10명 생성
        repeat(10) { i ->
            val guest = guestRepository.save(Guest(name = "고객$i", email = "guest$i@test.com"))
            guestIds.add(guest.id)
        }
    }

    @Test
    fun `재고 1개에 10개 동시 예약 요청 시 1개만 성공한다`() {
        // given
        val threadCount = 10
        val latch = CountDownLatch(threadCount)
        val executor = Executors.newFixedThreadPool(threadCount)
        val successCount = AtomicInteger(0)
        val failCount = AtomicInteger(0)

        // when
        repeat(threadCount) { i ->
            executor.submit {
                try {
                    bookingService.createBooking(
                        guestIds[i],
                        CreateBookingCommand(
                            roomId = roomId,
                            checkIn = checkIn,
                            checkOut = checkOut,
                            guestCount = 2,
                        ),
                    )
                    successCount.incrementAndGet()
                } catch (e: Exception) {
                    failCount.incrementAndGet()
                } finally {
                    latch.countDown()
                }
            }
        }
        latch.await()
        executor.shutdown()

        // then
        assertThat(successCount.get()).isEqualTo(1)
        assertThat(failCount.get()).isEqualTo(9)

        // 재고 검증: 두 날짜 모두 availableCount = 0
        val inventories = roomInventoryRepository.findByRoomIdAndDateRange(roomId, checkIn, checkOut)
        inventories.forEach { inventory ->
            assertThat(inventory.availableCount).isEqualTo(0)
        }
    }
}
