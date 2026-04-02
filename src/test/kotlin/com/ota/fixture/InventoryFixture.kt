package com.ota.fixture

import com.ota.inventory.domain.RoomInventory
import java.time.LocalDate

fun createInventory(
    roomId: Long = 1L,
    date: LocalDate = LocalDate.of(2026, 4, 10),
    totalCount: Int = 5,
    availableCount: Int = 5,
) = RoomInventory(
    roomId = roomId,
    date = date,
    totalCount = totalCount,
    availableCount = availableCount,
)
