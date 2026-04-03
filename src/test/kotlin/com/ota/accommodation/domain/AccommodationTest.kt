package com.ota.accommodation.domain

import com.ota.fixture.createAccommodation
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import com.ota.common.exception.InvalidStateException
import org.junit.jupiter.api.assertThrows

class AccommodationTest {

    @Test
    fun `PENDING 상태에서 승인할 수 있다`() {
        // given
        val accommodation = createAccommodation(status = AccommodationStatus.PENDING)

        // when
        accommodation.approve()

        // then
        assertThat(accommodation.status).isEqualTo(AccommodationStatus.APPROVED)
    }

    @Test
    fun `APPROVED 상태에서 승인하면 예외가 발생한다`() {
        // given
        val accommodation = createAccommodation(status = AccommodationStatus.APPROVED)

        // when & then
        assertThrows<InvalidStateException> { accommodation.approve() }
    }

    @Test
    fun `APPROVED 상태에서 비활성화할 수 있다`() {
        // given
        val accommodation = createAccommodation(status = AccommodationStatus.APPROVED)

        // when
        accommodation.deactivate()

        // then
        assertThat(accommodation.status).isEqualTo(AccommodationStatus.INACTIVE)
    }

    @Test
    fun `PENDING 상태에서 비활성화하면 예외가 발생한다`() {
        // given
        val accommodation = createAccommodation(status = AccommodationStatus.PENDING)

        // when & then
        assertThrows<InvalidStateException> { accommodation.deactivate() }
    }

    @Test
    fun `숙소 이름과 설명을 수정할 수 있다`() {
        // given
        val accommodation = createAccommodation(name = "원래 이름")

        // when
        accommodation.updateInfo(name = "새 이름", description = "새 설명")

        // then
        assertThat(accommodation.name).isEqualTo("새 이름")
        assertThat(accommodation.description).isEqualTo("새 설명")
    }
}
