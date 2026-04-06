package com.ota.room.service

import com.ota.accommodation.service.AccommodationService
import com.ota.common.exception.NotFoundException
import com.ota.room.domain.BedType
import com.ota.room.domain.Room
import com.ota.room.repository.RoomRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class RoomService(
    private val roomRepository: RoomRepository,
    private val accommodationService: AccommodationService,
) {

    @Transactional
    fun create(accommodationId: Long, partnerId: Long, command: CreateRoomCommand): Room {
        accommodationService.verifyOwnership(accommodationId, partnerId)
        val room = Room(
            name = command.name,
            accommodationId = accommodationId,
            standardOccupancy = command.standardOccupancy,
            maxOccupancy = command.maxOccupancy,
            bedType = command.bedType,
            description = command.description,
        )
        return roomRepository.save(room)
    }

    /**
     * 내부 조회용. 소유권 검증 없음 — Controller에서 직접 호출 금지.
     * 외부 노출 시 [findByAccommodationId] 사용.
     */
    @Transactional(readOnly = true)
    fun findById(id: Long): Room {
        return roomRepository.findById(id)
            .orElseThrow { NotFoundException("ROOM_NOT_FOUND", "객실을 찾을 수 없습니다. id=$id") }
    }

    @Transactional(readOnly = true)
    fun findByAccommodationId(accommodationId: Long, partnerId: Long): List<Room> {
        accommodationService.verifyOwnership(accommodationId, partnerId)
        return roomRepository.findByAccommodationId(accommodationId)
    }

    @Transactional(readOnly = true)
    fun getAccommodationId(roomId: Long): Long {
        return findById(roomId).accommodationId
    }

    @Transactional
    fun update(roomId: Long, partnerId: Long, command: UpdateRoomCommand): Room {
        val room = findById(roomId)
        accommodationService.verifyOwnership(room.accommodationId, partnerId)
        room.updateInfo(name = command.name, description = command.description)
        return room
    }
}

data class CreateRoomCommand(
    val name: String,
    val standardOccupancy: Int,
    val maxOccupancy: Int,
    val bedType: BedType,
    val description: String? = null,
)

data class UpdateRoomCommand(
    val name: String,
    val description: String?,
)
