package com.ota.room.service

import com.ota.accommodation.service.AccommodationService
import com.ota.common.exception.ForbiddenException
import com.ota.common.exception.NotFoundException
import com.ota.fixture.createRoom
import com.ota.room.domain.BedType
import com.ota.room.repository.RoomRepository
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.InjectMocks
import org.mockito.Mock
import org.mockito.junit.jupiter.MockitoExtension
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.doThrow
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import java.util.Optional

@ExtendWith(MockitoExtension::class)
class RoomServiceTest {

    @Mock
    lateinit var roomRepository: RoomRepository

    @Mock
    lateinit var accommodationService: AccommodationService

    @InjectMocks
    lateinit var roomService: RoomService

    private val partnerId = 1L
    private val accommodationId = 10L

    @Test
    fun `객실을 등록할 수 있다`() {
        // given
        whenever(roomRepository.save(any<com.ota.room.domain.Room>())).thenAnswer { it.arguments[0] }

        val command = CreateRoomCommand(
            name = "디럭스 더블",
            standardOccupancy = 2,
            maxOccupancy = 3,
            bedType = BedType.DOUBLE,
            description = "넓은 객실",
        )

        // when
        roomService.create(accommodationId, partnerId, command)

        // then
        val captor = argumentCaptor<com.ota.room.domain.Room>()
        verify(roomRepository).save(captor.capture())
        assertThat(captor.firstValue.name).isEqualTo("디럭스 더블")
        assertThat(captor.firstValue.accommodationId).isEqualTo(accommodationId)
    }

    @Test
    fun `다른 파트너의 숙소에 객실을 등록하면 예외가 발생한다`() {
        // given
        doThrow(ForbiddenException(message = "자신의 숙소만 접근할 수 있습니다."))
            .whenever(accommodationService).verifyOwnership(accommodationId, partnerId)

        val command = CreateRoomCommand(
            name = "객실",
            standardOccupancy = 2,
            maxOccupancy = 2,
            bedType = BedType.DOUBLE,
        )

        // when & then
        assertThrows<ForbiddenException> {
            roomService.create(accommodationId, partnerId, command)
        }
    }

    @Test
    fun `숙소의 객실 목록을 조회할 수 있다`() {
        // given
        val rooms = listOf(
            createRoom(name = "스탠다드", accommodationId = accommodationId),
            createRoom(name = "디럭스", accommodationId = accommodationId),
        )
        whenever(roomRepository.findByAccommodationId(accommodationId)).thenReturn(rooms)

        // when
        val result = roomService.findByAccommodationId(accommodationId, partnerId)

        // then
        assertThat(result).hasSize(2)
    }

    @Test
    fun `다른 파트너가 객실 목록을 조회하면 예외가 발생한다`() {
        // given
        val otherPartnerId = 999L
        doThrow(ForbiddenException(message = "자신의 숙소만 접근할 수 있습니다."))
            .whenever(accommodationService).verifyOwnership(accommodationId, otherPartnerId)

        // when & then
        assertThrows<ForbiddenException> {
            roomService.findByAccommodationId(accommodationId, otherPartnerId)
        }
    }

    @Test
    fun `객실 정보를 수정할 수 있다`() {
        // given
        val room = createRoom(name = "원래 이름", accommodationId = accommodationId)
        whenever(roomRepository.findById(1L)).thenReturn(Optional.of(room))

        // when
        val result = roomService.update(1L, partnerId, UpdateRoomCommand(name = "새 이름", description = "새 설명"))

        // then
        assertThat(result.name).isEqualTo("새 이름")
        assertThat(result.description).isEqualTo("새 설명")
    }

    @Test
    fun `다른 파트너의 객실을 수정하면 예외가 발생한다`() {
        // given
        val room = createRoom(accommodationId = accommodationId)
        whenever(roomRepository.findById(1L)).thenReturn(Optional.of(room))
        doThrow(ForbiddenException(message = "자신의 숙소만 접근할 수 있습니다."))
            .whenever(accommodationService).verifyOwnership(accommodationId, partnerId)

        // when & then
        assertThrows<ForbiddenException> {
            roomService.update(1L, partnerId, UpdateRoomCommand(name = "해킹", description = null))
        }
    }

    @Test
    fun `존재하지 않는 객실을 조회하면 예외가 발생한다`() {
        // given
        whenever(roomRepository.findById(999L)).thenReturn(Optional.empty())

        // when & then
        assertThrows<NotFoundException> { roomService.findById(999L) }
    }
}
