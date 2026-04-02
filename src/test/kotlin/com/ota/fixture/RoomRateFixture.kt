package com.ota.fixture

import com.ota.rate.domain.RoomRate
import java.math.BigDecimal
import java.time.LocalDate

fun createRoomRate(
    roomId: Long = 1L,
    date: LocalDate = LocalDate.of(2026, 4, 10),
    price: BigDecimal = BigDecimal("100000"),
) = RoomRate(
    roomId = roomId,
    date = date,
    price = price,
)
