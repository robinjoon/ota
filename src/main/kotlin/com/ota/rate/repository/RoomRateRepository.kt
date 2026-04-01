package com.ota.rate.repository

import com.ota.rate.domain.RoomRate
import org.springframework.data.jpa.repository.JpaRepository
import java.time.LocalDate

interface RoomRateRepository : JpaRepository<RoomRate, Long> {

    fun findByRoomIdAndDateBetween(roomId: Long, startDate: LocalDate, endDate: LocalDate): List<RoomRate>

    fun findByRoomIdAndDate(roomId: Long, date: LocalDate): RoomRate?
}
