package com.ota.inventory.repository

import com.ota.inventory.domain.RoomInventory
import jakarta.persistence.LockModeType
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import java.time.LocalDate

interface RoomInventoryRepository : JpaRepository<RoomInventory, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query(
        """
        SELECT ri FROM RoomInventory ri
        WHERE ri.roomId = :roomId
          AND ri.date >= :checkIn
          AND ri.date < :checkOut
        ORDER BY ri.roomId, ri.date
        """
    )
    fun findByRoomIdAndDateRangeForUpdate(
        @Param("roomId") roomId: Long,
        @Param("checkIn") checkIn: LocalDate,
        @Param("checkOut") checkOut: LocalDate,
    ): List<RoomInventory>

    @Query(
        """
        SELECT ri FROM RoomInventory ri
        WHERE ri.roomId = :roomId
          AND ri.date >= :checkIn
          AND ri.date < :checkOut
        ORDER BY ri.date
        """
    )
    fun findByRoomIdAndDateRange(
        @Param("roomId") roomId: Long,
        @Param("checkIn") checkIn: LocalDate,
        @Param("checkOut") checkOut: LocalDate,
    ): List<RoomInventory>

    fun findByRoomIdAndDate(roomId: Long, date: LocalDate): RoomInventory?

    fun findByRoomIdAndDateIn(roomId: Long, dates: Collection<LocalDate>): List<RoomInventory>
}
