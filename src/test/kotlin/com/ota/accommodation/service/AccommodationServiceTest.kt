package com.ota.accommodation.service

import com.ota.accommodation.domain.Accommodation
import com.ota.accommodation.domain.AccommodationStatus
import com.ota.accommodation.domain.AccommodationType
import com.ota.accommodation.repository.AccommodationRepository
import com.ota.common.exception.ForbiddenException
import com.ota.common.exception.NotFoundException
import com.ota.partner.service.PartnerService
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.InjectMocks
import org.mockito.Mock
import org.mockito.junit.jupiter.MockitoExtension
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import java.util.Optional

@ExtendWith(MockitoExtension::class)
class AccommodationServiceTest {

    @Mock
    lateinit var accommodationRepository: AccommodationRepository

    @Mock
    lateinit var partnerService: PartnerService

    @InjectMocks
    lateinit var accommodationService: AccommodationService

    @Test
    fun `숙소를 등록할 수 있다`() {
        // given
        val partnerId = 1L
        val request = CreateAccommodationCommand(
            name = "테스트 호텔",
            type = AccommodationType.HOTEL,
            region = "서울",
            address = "강남구 테헤란로 1",
            description = "좋은 호텔",
        )
        // partnerService.verifyExists()는 void — 예외를 던지지 않으면 통과
        whenever(accommodationRepository.save(any<Accommodation>())).thenAnswer { it.arguments[0] }

        // when
        val result = accommodationService.create(partnerId, request)

        // then
        val captor = argumentCaptor<Accommodation>()
        verify(accommodationRepository).save(captor.capture())
        assertThat(captor.firstValue.name).isEqualTo("테스트 호텔")
        assertThat(captor.firstValue.partnerId).isEqualTo(partnerId)
        assertThat(captor.firstValue.status).isEqualTo(AccommodationStatus.PENDING)
    }

    @Test
    fun `존재하지 않는 파트너로 숙소 등록 시 예외가 발생한다`() {
        // given
        val partnerId = 999L
        val request = CreateAccommodationCommand(
            name = "테스트 호텔",
            type = AccommodationType.HOTEL,
            region = "서울",
            address = "강남구 테헤란로 1",
        )
        whenever(partnerService.verifyExists(partnerId)).thenThrow(
            NotFoundException("PARTNER_NOT_FOUND", "파트너를 찾을 수 없습니다.")
        )

        // when & then
        assertThrows<NotFoundException> { accommodationService.create(partnerId, request) }
    }

    @Test
    fun `숙소를 ID로 조회할 수 있다`() {
        // given
        val accommodation = Accommodation(
            name = "테스트 호텔",
            type = AccommodationType.HOTEL,
            region = "서울",
            address = "강남구",
            partnerId = 1L,
        )
        whenever(accommodationRepository.findById(1L)).thenReturn(Optional.of(accommodation))

        // when
        val result = accommodationService.findById(1L)

        // then
        assertThat(result.name).isEqualTo("테스트 호텔")
    }

    @Test
    fun `존재하지 않는 숙소를 조회하면 예외가 발생한다`() {
        // given
        whenever(accommodationRepository.findById(999L)).thenReturn(Optional.empty())

        // when & then
        assertThrows<NotFoundException> { accommodationService.findById(999L) }
    }

    @Test
    fun `파트너의 숙소 목록을 조회할 수 있다`() {
        // given
        val partnerId = 1L
        val accommodations = listOf(
            Accommodation(name = "호텔 A", type = AccommodationType.HOTEL, region = "서울", address = "강남", partnerId = partnerId),
            Accommodation(name = "호텔 B", type = AccommodationType.PENSION, region = "제주", address = "서귀포", partnerId = partnerId),
        )
        whenever(accommodationRepository.findByPartnerId(partnerId)).thenReturn(accommodations)

        // when
        val result = accommodationService.findByPartnerId(partnerId)

        // then
        assertThat(result).hasSize(2)
    }

    @Test
    fun `숙소 정보를 수정할 수 있다`() {
        // given
        val accommodation = Accommodation(
            name = "원래 이름",
            type = AccommodationType.HOTEL,
            region = "서울",
            address = "강남구",
            partnerId = 1L,
        )
        whenever(accommodationRepository.findById(1L)).thenReturn(Optional.of(accommodation))

        // when
        accommodationService.update(1L, 1L, UpdateAccommodationCommand(name = "새 이름", description = "새 설명"))

        // then
        assertThat(accommodation.name).isEqualTo("새 이름")
        assertThat(accommodation.description).isEqualTo("새 설명")
    }

    @Test
    fun `다른 파트너의 숙소를 수정하면 예외가 발생한다`() {
        // given
        val accommodation = Accommodation(
            name = "호텔",
            type = AccommodationType.HOTEL,
            region = "서울",
            address = "강남구",
            partnerId = 1L,
        )
        whenever(accommodationRepository.findById(1L)).thenReturn(Optional.of(accommodation))

        // when & then
        assertThrows<ForbiddenException> {
            accommodationService.update(1L, 999L, UpdateAccommodationCommand(name = "해킹", description = null))
        }
    }

    @Test
    fun `다른 파트너의 숙소를 조회하면 예외가 발생한다`() {
        // given
        val accommodation = Accommodation(
            name = "호텔",
            type = AccommodationType.HOTEL,
            region = "서울",
            address = "강남구",
            partnerId = 1L,
        )
        whenever(accommodationRepository.findById(1L)).thenReturn(Optional.of(accommodation))

        // when & then
        assertThrows<ForbiddenException> {
            accommodationService.findByIdAndPartnerId(1L, 999L)
        }
    }
}
