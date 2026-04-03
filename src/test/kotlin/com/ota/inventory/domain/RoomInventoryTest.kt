package com.ota.inventory.domain

import com.ota.common.exception.InvalidArgumentException
import com.ota.common.exception.InvalidStateException
import com.ota.common.exception.InventoryNotAvailableException
import com.ota.fixture.createInventory
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class RoomInventoryTest {

    @Test
    fun `재고를 차감할 수 있다`() {
        // given
        val inventory = createInventory(totalCount = 3, availableCount = 3)

        // when
        inventory.decrease()

        // then
        assertThat(inventory.availableCount).isEqualTo(2)
    }

    @Test
    fun `재고가 0이면 차감 시 예외가 발생한다`() {
        // given
        val inventory = createInventory(totalCount = 1, availableCount = 0)

        // when & then
        assertThrows<InventoryNotAvailableException> { inventory.decrease() }
    }

    @Test
    fun `재고를 복구할 수 있다`() {
        // given
        val inventory = createInventory(totalCount = 3, availableCount = 2)

        // when
        inventory.increase()

        // then
        assertThat(inventory.availableCount).isEqualTo(3)
    }

    @Test
    fun `재고가 총 수량과 같으면 복구 시 예외가 발생한다`() {
        // given
        val inventory = createInventory(totalCount = 3, availableCount = 3)

        // when & then
        assertThrows<InvalidStateException> { inventory.increase() }
    }

    @Test
    fun `총 수량은 1 이상이어야 한다`() {
        // when & then
        assertThrows<InvalidArgumentException> {
            createInventory(totalCount = 0, availableCount = 0)
        }
    }

    @Test
    fun `잔여 수량은 총 수량을 초과할 수 없다`() {
        // when & then
        assertThrows<InvalidArgumentException> {
            createInventory(totalCount = 2, availableCount = 3)
        }
    }

    @Test
    fun `잔여 수량은 0 미만일 수 없다`() {
        // when & then
        assertThrows<InvalidArgumentException> {
            createInventory(totalCount = 3, availableCount = -1)
        }
    }

    @Test
    fun `총 수량 변경 시 기예약 수량이 보존된다`() {
        // given
        val inventory = createInventory(totalCount = 5, availableCount = 3) // 2개 예약됨

        // when
        inventory.changeTotalCount(10)

        // then
        assertThat(inventory.totalCount).isEqualTo(10)
        assertThat(inventory.availableCount).isEqualTo(8) // 10 - 2 = 8
    }

    @Test
    fun `총 수량을 예약된 수량보다 적게 변경하면 예외가 발생한다`() {
        // given
        val inventory = createInventory(totalCount = 5, availableCount = 2) // 3개 예약됨

        // when & then
        assertThrows<InvalidStateException> {
            inventory.changeTotalCount(2) // 예약 3개인데 총 수량 2로 줄이려 함
        }
    }

    @Test
    fun `총 수량 변경 시 0 이하이면 예외가 발생한다`() {
        // given
        val inventory = createInventory(totalCount = 5, availableCount = 5)

        // when & then
        assertThrows<InvalidArgumentException> {
            inventory.changeTotalCount(0)
        }
    }
}
