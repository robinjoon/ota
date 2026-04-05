package com.ota.rate.repository

import com.ota.rate.domain.RoomRate
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import java.time.LocalDate

interface RoomRateRepository : JpaRepository<RoomRate, Long> {

    @Query(
        """
        SELECT rr FROM RoomRate rr
        WHERE rr.roomId = :roomId
          AND rr.date >= :checkIn
          AND rr.date < :checkOut
        ORDER BY rr.date
        """
    )
    fun findByRoomIdAndDateRange(
        @Param("roomId") roomId: Long,
        @Param("checkIn") checkIn: LocalDate,
        @Param("checkOut") checkOut: LocalDate,
    ): List<RoomRate>

    fun findByRoomIdAndDate(roomId: Long, date: LocalDate): RoomRate?

    fun findByRoomIdAndDateIn(roomId: Long, dates: Collection<LocalDate>): List<RoomRate>

    @Query(
        """
        SELECT rr FROM RoomRate rr
        WHERE rr.roomId IN :roomIds
          AND rr.date >= :checkIn
          AND rr.date < :checkOut
        ORDER BY rr.roomId, rr.date
        """
    )
    fun findByRoomIdsAndDateRange(
        @Param("roomIds") roomIds: Collection<Long>,
        @Param("checkIn") checkIn: LocalDate,
        @Param("checkOut") checkOut: LocalDate,
    ): List<RoomRate>
}
