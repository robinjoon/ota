package com.ota.room.repository

import com.ota.room.domain.Room
import org.springframework.data.jpa.repository.JpaRepository

interface RoomRepository : JpaRepository<Room, Long> {

    fun findByAccommodationId(accommodationId: Long): List<Room>
}
