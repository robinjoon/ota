package com.ota.inventory.service

import com.ota.accommodation.service.AccommodationService
import com.ota.common.exception.ForbiddenException
import com.ota.common.exception.InvalidArgumentException
import com.ota.fixture.createInventory
import com.ota.fixture.createRoom
import com.ota.inventory.domain.RoomInventory
import com.ota.inventory.repository.RoomInventoryRepository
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
import java.time.LocalDate

@ExtendWith(MockitoExtension::class)
class InventoryServiceTest {

    @Mock
    lateinit var roomInventoryRepository: RoomInventoryRepository

    @Mock
    lateinit var roomService: RoomService

    @Mock
    lateinit var accommodationService: AccommodationService

    @InjectMocks
    lateinit var inventoryService: InventoryService

    private val partnerId = 1L
    private val roomId = 10L
    private val accommodationId = 5L

    @Test
    fun `날짜별 재고를 일괄 설정할 수 있다 - 신규 생성`() {
        // given
        val room = createRoom(accommodationId = accommodationId)
        whenever(roomService.findById(roomId)).thenReturn(room)
        whenever(roomInventoryRepository.findByRoomIdAndDateIn(eq(roomId), any()))
            .thenReturn(emptyList())
        whenever(roomInventoryRepository.save(any<RoomInventory>())).thenAnswer { it.arguments[0] }

        val command = SetInventoryCommand(
            inventories = mapOf(
                LocalDate.of(2026, 4, 10) to 5,
                LocalDate.of(2026, 4, 11) to 3,
                LocalDate.of(2026, 4, 12) to 5,
            ),
        )

        // when
        val result = inventoryService.setInventory(roomId, partnerId, command)

        // then
        assertThat(result).hasSize(3)
        verify(roomInventoryRepository, times(3)).save(any<RoomInventory>())
    }

    @Test
    fun `기존 재고가 있으면 기예약 수량을 보존하며 갱신한다`() {
        // given
        val room = createRoom(accommodationId = accommodationId)
        whenever(roomService.findById(roomId)).thenReturn(room)

        val date = LocalDate.of(2026, 4, 10)
        val existing = createInventory(roomId = roomId, date = date, totalCount = 5, availableCount = 3) // 2개 예약됨
        whenever(roomInventoryRepository.findByRoomIdAndDateIn(eq(roomId), any()))
            .thenReturn(listOf(existing))

        val command = SetInventoryCommand(inventories = mapOf(date to 10))

        // when
        val result = inventoryService.setInventory(roomId, partnerId, command)

        // then
        assertThat(result[0].totalCount).isEqualTo(10)
        assertThat(result[0].availableCount).isEqualTo(8) // 10 - 2(기예약) = 8
    }

    @Test
    fun `다른 파트너의 객실 재고를 설정하면 예외가 발생한다`() {
        // given
        val room = createRoom(accommodationId = accommodationId)
        whenever(roomService.findById(roomId)).thenReturn(room)
        doThrow(ForbiddenException(message = "자신의 숙소만 접근할 수 있습니다."))
            .whenever(accommodationService).verifyOwnership(accommodationId, partnerId)

        val command = SetInventoryCommand(inventories = mapOf(LocalDate.of(2026, 4, 10) to 5))

        // when & then
        assertThrows<ForbiddenException> {
            inventoryService.setInventory(roomId, partnerId, command)
        }
    }

    @Test
    fun `빈 재고 맵으로 설정하면 예외가 발생한다`() {
        // given
        val command = SetInventoryCommand(inventories = emptyMap())

        // when & then
        assertThrows<InvalidArgumentException> {
            inventoryService.setInventory(roomId, partnerId, command)
        }
    }

    @Test
    fun `날짜 범위로 재고를 조회할 수 있다`() {
        // given
        val room = createRoom(accommodationId = accommodationId)
        whenever(roomService.findById(roomId)).thenReturn(room)

        val checkIn = LocalDate.of(2026, 4, 10)
        val checkOut = LocalDate.of(2026, 4, 13)
        val inventories = listOf(
            createInventory(roomId = roomId, date = checkIn),
            createInventory(roomId = roomId, date = checkIn.plusDays(1)),
            createInventory(roomId = roomId, date = checkIn.plusDays(2)),
        )
        whenever(roomInventoryRepository.findByRoomIdAndDateRange(roomId, checkIn, checkOut))
            .thenReturn(inventories)

        // when
        val result = inventoryService.getInventory(roomId, partnerId, GetInventoryCommand(checkIn, checkOut))

        // then
        assertThat(result).hasSize(3)
    }

    @Test
    fun `다른 파트너의 객실 재고를 조회하면 예외가 발생한다`() {
        // given
        val room = createRoom(accommodationId = accommodationId)
        whenever(roomService.findById(roomId)).thenReturn(room)
        doThrow(ForbiddenException(message = "자신의 숙소만 접근할 수 있습니다."))
            .whenever(accommodationService).verifyOwnership(accommodationId, partnerId)

        // when & then
        assertThrows<ForbiddenException> {
            inventoryService.getInventory(
                roomId, partnerId,
                GetInventoryCommand(LocalDate.of(2026, 4, 10), LocalDate.of(2026, 4, 13)),
            )
        }
    }

    @Test
    fun `체크아웃이 체크인보다 이전이면 예외가 발생한다`() {
        // when & then
        assertThrows<InvalidArgumentException> {
            inventoryService.getInventory(
                roomId, partnerId,
                GetInventoryCommand(LocalDate.of(2026, 4, 13), LocalDate.of(2026, 4, 10)),
            )
        }
    }

    @Test
    fun `체크인과 체크아웃이 같으면 예외가 발생한다`() {
        // when & then
        val date = LocalDate.of(2026, 4, 10)
        assertThrows<InvalidArgumentException> {
            inventoryService.getInventory(roomId, partnerId, GetInventoryCommand(date, date))
        }
    }
}
