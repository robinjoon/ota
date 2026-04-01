package com.ota.accommodation.domain

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class AccommodationTest {

    @Test
    fun `PENDING 상태에서 승인할 수 있다`() {
        val accommodation = createAccommodation(status = AccommodationStatus.PENDING)

        accommodation.approve()

        assertThat(accommodation.status).isEqualTo(AccommodationStatus.APPROVED)
    }

    @Test
    fun `APPROVED 상태에서 승인하면 예외가 발생한다`() {
        val accommodation = createAccommodation(status = AccommodationStatus.APPROVED)

        assertThrows<IllegalArgumentException> { accommodation.approve() }
    }

    @Test
    fun `APPROVED 상태에서 비활성화할 수 있다`() {
        val accommodation = createAccommodation(status = AccommodationStatus.APPROVED)

        accommodation.deactivate()

        assertThat(accommodation.status).isEqualTo(AccommodationStatus.INACTIVE)
    }

    @Test
    fun `PENDING 상태에서 비활성화하면 예외가 발생한다`() {
        val accommodation = createAccommodation(status = AccommodationStatus.PENDING)

        assertThrows<IllegalArgumentException> { accommodation.deactivate() }
    }

    @Test
    fun `숙소 이름과 설명을 수정할 수 있다`() {
        val accommodation = createAccommodation(name = "원래 이름")

        accommodation.updateInfo(name = "새 이름", description = "새 설명")

        assertThat(accommodation.name).isEqualTo("새 이름")
        assertThat(accommodation.description).isEqualTo("새 설명")
    }

    private fun createAccommodation(
        name: String = "테스트 숙소",
        type: AccommodationType = AccommodationType.HOTEL,
        status: AccommodationStatus = AccommodationStatus.PENDING,
        partnerId: Long = 1L,
    ) = Accommodation(
        name = name,
        type = type,
        region = "서울",
        address = "강남구 테헤란로 1",
        description = "테스트 숙소입니다",
        partnerId = partnerId,
        status = status,
    )
}
