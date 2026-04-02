package com.ota.fixture

import com.ota.room.domain.BedType
import com.ota.room.domain.Room

fun createRoom(
    name: String = "스탠다드 더블",
    accommodationId: Long = 1L,
    standardOccupancy: Int = 2,
    maxOccupancy: Int = 3,
    bedType: BedType = BedType.DOUBLE,
    description: String? = null,
) = Room(
    name = name,
    accommodationId = accommodationId,
    standardOccupancy = standardOccupancy,
    maxOccupancy = maxOccupancy,
    bedType = bedType,
    description = description,
)
