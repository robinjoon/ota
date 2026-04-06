package com.ota.inventory.service

import com.ota.accommodation.service.AccommodationService
import com.ota.common.exception.InvalidArgumentException
import com.ota.inventory.domain.RoomInventory
import com.ota.inventory.repository.RoomInventoryRepository
import com.ota.room.service.RoomService
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDate
import java.time.temporal.ChronoUnit

@Service
class InventoryService(
    private val roomInventoryRepository: RoomInventoryRepository,
    private val roomService: RoomService,
    private val accommodationService: AccommodationService,
) {

    @Transactional
    fun setInventory(roomId: Long, partnerId: Long, command: SetInventoryCommand): List<RoomInventory> {
        if (command.inventories.isEmpty()) {
            throw InvalidArgumentException(message = "설정할 재고가 비어 있습니다.")
        }
        verifyRoomOwnership(roomId, partnerId)

        val existingInventories = roomInventoryRepository.findByRoomIdAndDateIn(roomId, command.inventories.keys)
            .associateBy { it.date }

        return command.inventories.map { (date, totalCount) ->
            val existing = existingInventories[date]
            existing?.apply { changeTotalCount(totalCount) }
                ?: roomInventoryRepository.save(
                    RoomInventory(roomId = roomId, date = date, totalCount = totalCount, availableCount = totalCount),
                )
        }
    }

    @Transactional(readOnly = true)
    fun getInventory(roomId: Long, partnerId: Long, command: GetInventoryCommand): List<RoomInventory> {
        if (!command.checkOut.isAfter(command.checkIn)) {
            throw InvalidArgumentException(message = "체크아웃 날짜는 체크인 날짜보다 이후여야 합니다.")
        }
        verifyRoomOwnership(roomId, partnerId)
        return roomInventoryRepository.findByRoomIdAndDateRange(roomId, command.checkIn, command.checkOut)
    }

    @Transactional
    fun decreaseStock(roomId: Long, checkIn: LocalDate, checkOut: LocalDate) {
        val inventories = roomInventoryRepository.findByRoomIdAndDateRangeForUpdate(roomId, checkIn, checkOut)
        val expectedDays = ChronoUnit.DAYS.between(checkIn, checkOut).toInt()
        if (inventories.size != expectedDays) {
            throw InvalidArgumentException(message = "재고가 설정되지 않은 날짜가 있습니다.")
        }
        inventories.forEach { it.decrease() }
    }

    @Transactional
    fun restoreStock(roomId: Long, checkIn: LocalDate, checkOut: LocalDate) {
        val inventories = roomInventoryRepository.findByRoomIdAndDateRange(roomId, checkIn, checkOut)
        inventories.forEach { it.increase() }
    }

    private fun verifyRoomOwnership(roomId: Long, partnerId: Long) {
        val accommodationId = roomService.getAccommodationId(roomId)
        accommodationService.verifyOwnership(accommodationId, partnerId)
    }
}

data class SetInventoryCommand(
    val inventories: Map<LocalDate, Int>,
)

data class GetInventoryCommand(
    val checkIn: LocalDate,
    val checkOut: LocalDate,
)
