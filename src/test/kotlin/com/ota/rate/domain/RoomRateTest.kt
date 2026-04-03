package com.ota.rate.domain

import com.ota.fixture.createRoomRate
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import com.ota.common.exception.InvalidArgumentException
import org.junit.jupiter.api.assertThrows
import java.math.BigDecimal

class RoomRateTest {

    @Test
    fun `가격은 0 이상이어야 한다`() {
        // when & then
        assertThrows<InvalidArgumentException> {
            createRoomRate(price = BigDecimal("-1000"))
        }
    }

    @Test
    fun `가격을 변경할 수 있다`() {
        // given
        val rate = createRoomRate(price = BigDecimal("100000"))

        // when
        rate.changePrice(BigDecimal("120000"))

        // then
        assertThat(rate.price).isEqualByComparingTo(BigDecimal("120000"))
    }

    @Test
    fun `변경할 가격이 0 미만이면 예외가 발생한다`() {
        // given
        val rate = createRoomRate(price = BigDecimal("100000"))

        // when & then
        assertThrows<InvalidArgumentException> { rate.changePrice(BigDecimal("-500")) }
    }
}
