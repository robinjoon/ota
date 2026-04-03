package com.ota.rate.service

import com.ota.accommodation.service.AccommodationService
import com.ota.common.exception.ForbiddenException
import com.ota.common.exception.InvalidArgumentException
import com.ota.fixture.createRoom
import com.ota.fixture.createRoomRate
import com.ota.rate.domain.RoomRate
import com.ota.rate.repository.RoomRateRepository
import com.ota.room.service.RoomService
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.InjectMocks
import org.mockito.Mock
import org.mockito.junit.jupiter.MockitoExtension
import org.mockito.kotlin.any
import org.mockito.kotlin.doThrow
import org.mockito.kotlin.eq
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import java.math.BigDecimal
import java.time.LocalDate

@ExtendWith(MockitoExtension::class)
class RoomRateServiceTest {

    @Mock
    lateinit var roomRateRepository: RoomRateRepository

    @Mock
    lateinit var roomService: RoomService

    @Mock
    lateinit var accommodationService: AccommodationService

    @InjectMocks
    lateinit var roomRateService: RoomRateService

    private val partnerId = 1L
    private val roomId = 10L
    private val accommodationId = 5L

    @Test
    fun `날짜별 요금을 일괄 설정할 수 있다 - 신규 생성`() {
        // given
        val room = createRoom(accommodationId = accommodationId)
        whenever(roomService.findById(roomId)).thenReturn(room)
        whenever(roomRateRepository.findByRoomIdAndDateRange(eq(roomId), any(), any())).thenReturn(emptyList())
        whenever(roomRateRepository.save(any<RoomRate>())).thenAnswer { it.arguments[0] }

        val command = SetRatesCommand(
            rates = mapOf(
                LocalDate.of(2026, 4, 10) to BigDecimal("100000"),
                LocalDate.of(2026, 4, 11) to BigDecimal("120000"),
                LocalDate.of(2026, 4, 12) to BigDecimal("80000"),
            ),
        )

        // when
        roomRateService.setRates(roomId, partnerId, command)

        // then
        verify(roomRateRepository, times(3)).save(any<RoomRate>())
    }

    @Test
    fun `기존 요금이 있으면 날짜별로 가격을 변경한다`() {
        // given
        val room = createRoom(accommodationId = accommodationId)
        whenever(roomService.findById(roomId)).thenReturn(room)

        val date = LocalDate.of(2026, 4, 10)
        val existingRate = createRoomRate(roomId = roomId, date = date, price = BigDecimal("80000"))
        whenever(roomRateRepository.findByRoomIdAndDateRange(eq(roomId), any(), any()))
            .thenReturn(listOf(existingRate))

        val command = SetRatesCommand(
            rates = mapOf(date to BigDecimal("120000")),
        )

        // when
        roomRateService.setRates(roomId, partnerId, command)

        // then
        assertThat(existingRate.price).isEqualByComparingTo(BigDecimal("120000"))
    }

    @Test
    fun `다른 파트너의 객실 요금을 설정하면 예외가 발생한다`() {
        // given
        val room = createRoom(accommodationId = accommodationId)
        whenever(roomService.findById(roomId)).thenReturn(room)
        doThrow(ForbiddenException(message = "자신의 숙소만 접근할 수 있습니다."))
            .whenever(accommodationService).verifyOwnership(accommodationId, partnerId)

        val command = SetRatesCommand(
            rates = mapOf(LocalDate.of(2026, 4, 10) to BigDecimal("100000")),
        )

        // when & then
        assertThrows<ForbiddenException> {
            roomRateService.setRates(roomId, partnerId, command)
        }
    }

    @Test
    fun `빈 요금 맵으로 설정하면 예외가 발생한다`() {
        // given
        val command = SetRatesCommand(rates = emptyMap())

        // when & then
        assertThrows<InvalidArgumentException> {
            roomRateService.setRates(roomId, partnerId, command)
        }
    }

    @Test
    fun `날짜 범위로 요금을 조회할 수 있다`() {
        // given
        val room = createRoom(accommodationId = accommodationId)
        whenever(roomService.findById(roomId)).thenReturn(room)

        val checkIn = LocalDate.of(2026, 4, 10)
        val checkOut = LocalDate.of(2026, 4, 13)
        val rates = listOf(
            createRoomRate(roomId = roomId, date = checkIn, price = BigDecimal("100000")),
            createRoomRate(roomId = roomId, date = checkIn.plusDays(1), price = BigDecimal("110000")),
            createRoomRate(roomId = roomId, date = checkIn.plusDays(2), price = BigDecimal("120000")),
        )
        whenever(roomRateRepository.findByRoomIdAndDateRange(roomId, checkIn, checkOut)).thenReturn(rates)

        // when
        val result = roomRateService.getRates(roomId, partnerId, GetRatesCommand(checkIn, checkOut))

        // then
        assertThat(result).hasSize(3)
    }

    @Test
    fun `다른 파트너의 객실 요금을 조회하면 예외가 발생한다`() {
        // given
        val room = createRoom(accommodationId = accommodationId)
        whenever(roomService.findById(roomId)).thenReturn(room)
        doThrow(ForbiddenException(message = "자신의 숙소만 접근할 수 있습니다."))
            .whenever(accommodationService).verifyOwnership(accommodationId, partnerId)

        // when & then
        assertThrows<ForbiddenException> {
            roomRateService.getRates(
                roomId, partnerId,
                GetRatesCommand(LocalDate.of(2026, 4, 10), LocalDate.of(2026, 4, 13)),
            )
        }
    }

    @Test
    fun `체크아웃이 체크인보다 이전이면 예외가 발생한다`() {
        // given
        val command = GetRatesCommand(
            checkIn = LocalDate.of(2026, 4, 13),
            checkOut = LocalDate.of(2026, 4, 10),
        )

        // when & then
        assertThrows<InvalidArgumentException> {
            roomRateService.getRates(roomId, partnerId, command)
        }
    }

    @Test
    fun `체크인과 체크아웃이 같으면 예외가 발생한다`() {
        // given
        val date = LocalDate.of(2026, 4, 10)
        val command = GetRatesCommand(checkIn = date, checkOut = date)

        // when & then
        assertThrows<InvalidArgumentException> {
            roomRateService.getRates(roomId, partnerId, command)
        }
    }
}
