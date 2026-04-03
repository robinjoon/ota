package com.ota.room.domain

import com.ota.fixture.createRoom
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import com.ota.common.exception.InvalidArgumentException
import org.junit.jupiter.api.assertThrows

class RoomTest {

    @Test
    fun `객실 정보를 수정할 수 있다`() {
        // given
        val room = createRoom(name = "스탠다드")

        // when
        room.updateInfo(name = "디럭스", description = "넓은 객실")

        // then
        assertThat(room.name).isEqualTo("디럭스")
        assertThat(room.description).isEqualTo("넓은 객실")
    }

    @Test
    fun `최대 인원은 기준 인원 이상이어야 한다`() {
        // when & then
        assertThrows<InvalidArgumentException> {
            createRoom(standardOccupancy = 3, maxOccupancy = 2)
        }
    }

    @Test
    fun `기준 인원은 1 이상이어야 한다`() {
        // when & then
        assertThrows<InvalidArgumentException> {
            createRoom(standardOccupancy = 0)
        }
    }

    @Test
    fun `객실명은 비어 있을 수 없다`() {
        // when & then
        assertThrows<InvalidArgumentException> {
            createRoom(name = "  ")
        }
    }

    @Test
    fun `빈 이름으로 수정하면 예외가 발생한다`() {
        // given
        val room = createRoom()

        // when & then
        assertThrows<InvalidArgumentException> {
            room.updateInfo(name = "", description = null)
        }
    }
}
