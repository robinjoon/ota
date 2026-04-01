package com.ota.room.domain

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class RoomTest {

    @Test
    fun `객실 정보를 수정할 수 있다`() {
        val room = createRoom(name = "스탠다드")

        room.updateInfo(name = "디럭스", description = "넓은 객실")

        assertThat(room.name).isEqualTo("디럭스")
        assertThat(room.description).isEqualTo("넓은 객실")
    }

    @Test
    fun `최대 인원은 기준 인원 이상이어야 한다`() {
        assertThrows<IllegalArgumentException> {
            createRoom(standardOccupancy = 3, maxOccupancy = 2)
        }
    }

    @Test
    fun `기준 인원은 1 이상이어야 한다`() {
        assertThrows<IllegalArgumentException> {
            createRoom(standardOccupancy = 0)
        }
    }

    private fun createRoom(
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
}
