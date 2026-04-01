package com.ota.inventory.domain

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.time.LocalDate

class RoomInventoryTest {

    @Test
    fun `재고를 차감할 수 있다`() {
        val inventory = createInventory(totalCount = 3, availableCount = 3)

        inventory.decrease()

        assertThat(inventory.availableCount).isEqualTo(2)
    }

    @Test
    fun `재고가 0이면 차감 시 예외가 발생한다`() {
        val inventory = createInventory(totalCount = 1, availableCount = 0)

        assertThrows<IllegalArgumentException> { inventory.decrease() }
    }

    @Test
    fun `재고를 복구할 수 있다`() {
        val inventory = createInventory(totalCount = 3, availableCount = 2)

        inventory.increase()

        assertThat(inventory.availableCount).isEqualTo(3)
    }

    @Test
    fun `재고가 총 수량과 같으면 복구 시 예외가 발생한다`() {
        val inventory = createInventory(totalCount = 3, availableCount = 3)

        assertThrows<IllegalArgumentException> { inventory.increase() }
    }

    @Test
    fun `총 수량은 1 이상이어야 한다`() {
        assertThrows<IllegalArgumentException> {
            createInventory(totalCount = 0, availableCount = 0)
        }
    }

    @Test
    fun `잔여 수량은 총 수량을 초과할 수 없다`() {
        assertThrows<IllegalArgumentException> {
            createInventory(totalCount = 2, availableCount = 3)
        }
    }

    private fun createInventory(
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
}
