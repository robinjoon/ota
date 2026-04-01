package com.ota.rate.domain

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.math.BigDecimal
import java.time.LocalDate

class RoomRateTest {

    @Test
    fun `가격은 0 이상이어야 한다`() {
        assertThrows<IllegalArgumentException> {
            RoomRate(
                roomId = 1L,
                date = LocalDate.of(2026, 4, 10),
                price = BigDecimal("-1000"),
            )
        }
    }

    @Test
    fun `가격을 변경할 수 있다`() {
        val rate = RoomRate(
            roomId = 1L,
            date = LocalDate.of(2026, 4, 10),
            price = BigDecimal("100000"),
        )

        rate.changePrice(BigDecimal("120000"))

        assertThat(rate.price).isEqualByComparingTo(BigDecimal("120000"))
    }

    @Test
    fun `변경할 가격이 0 미만이면 예외가 발생한다`() {
        val rate = RoomRate(
            roomId = 1L,
            date = LocalDate.of(2026, 4, 10),
            price = BigDecimal("100000"),
        )

        assertThrows<IllegalArgumentException> { rate.changePrice(BigDecimal("-500")) }
    }
}
