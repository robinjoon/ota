package com.ota.partner.service

import com.ota.common.exception.DuplicateException
import com.ota.common.exception.NotFoundException
import com.ota.partner.domain.Partner
import com.ota.partner.domain.PartnerStatus
import com.ota.partner.repository.PartnerRepository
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
class PartnerServiceTest {

    @Mock
    lateinit var partnerRepository: PartnerRepository

    @InjectMocks
    lateinit var partnerService: PartnerService

    @Test
    fun `파트너를 등록할 수 있다`() {
        // given
        val request = CreatePartnerCommand(
            businessName = "테스트 호텔",
            contactName = "홍길동",
            email = "test@hotel.com",
            phone = "010-1234-5678",
        )
        whenever(partnerRepository.existsByEmail("test@hotel.com")).thenReturn(false)
        whenever(partnerRepository.save(any<Partner>())).thenAnswer { it.arguments[0] }

        // when
        val result = partnerService.create(request)

        // then
        val captor = argumentCaptor<Partner>()
        verify(partnerRepository).save(captor.capture())
        assertThat(captor.firstValue.businessName).isEqualTo("테스트 호텔")
        assertThat(captor.firstValue.email).isEqualTo("test@hotel.com")
        assertThat(captor.firstValue.status).isEqualTo(PartnerStatus.ACTIVE)
    }

    @Test
    fun `파트너를 ID로 조회할 수 있다`() {
        // given
        val partner = Partner(
            businessName = "테스트 호텔",
            contactName = "홍길동",
            email = "test@hotel.com",
        )
        whenever(partnerRepository.findById(1L)).thenReturn(Optional.of(partner))

        // when
        val result = partnerService.findById(1L)

        // then
        assertThat(result.businessName).isEqualTo("테스트 호텔")
    }

    @Test
    fun `존재하지 않는 파트너를 조회하면 예외가 발생한다`() {
        // given
        whenever(partnerRepository.findById(999L)).thenReturn(Optional.empty())

        // when & then
        assertThrows<NotFoundException> { partnerService.findById(999L) }
    }

    @Test
    fun `이미 등록된 이메일로 파트너를 등록하면 예외가 발생한다`() {
        // given
        val request = CreatePartnerCommand(
            businessName = "중복 호텔",
            contactName = "김철수",
            email = "duplicate@hotel.com",
        )
        whenever(partnerRepository.existsByEmail("duplicate@hotel.com")).thenReturn(true)

        // when & then
        assertThrows<DuplicateException> { partnerService.create(request) }
    }
}
