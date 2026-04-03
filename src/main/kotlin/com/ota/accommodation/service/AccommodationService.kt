package com.ota.accommodation.service

import com.ota.accommodation.domain.Accommodation
import com.ota.accommodation.domain.AccommodationType
import com.ota.accommodation.repository.AccommodationRepository
import com.ota.common.exception.ForbiddenException
import com.ota.common.exception.NotFoundException
import com.ota.partner.service.PartnerService
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class AccommodationService(
    private val accommodationRepository: AccommodationRepository,
    private val partnerService: PartnerService,
) {

    @Transactional
    fun create(partnerId: Long, command: CreateAccommodationCommand): Accommodation {
        partnerService.verifyExists(partnerId)
        val accommodation = Accommodation(
            name = command.name,
            type = command.type,
            region = command.region,
            address = command.address,
            description = command.description,
            partnerId = partnerId,
        )
        return accommodationRepository.save(accommodation)
    }

    /**
     * 내부 조회용. 소유권 검증 없음 — Controller에서 직접 호출 금지.
     * 외부 노출 시 [findByIdAndPartnerId] 사용.
     */
    @Transactional(readOnly = true)
    fun findById(id: Long): Accommodation {
        return accommodationRepository.findById(id)
            .orElseThrow { NotFoundException("ACCOMMODATION_NOT_FOUND", "숙소를 찾을 수 없습니다. id=$id") }
    }

    @Transactional(readOnly = true)
    fun findByPartnerId(partnerId: Long): List<Accommodation> {
        return accommodationRepository.findByPartnerId(partnerId)
    }

    @Transactional(readOnly = true)
    fun findByIdAndPartnerId(id: Long, partnerId: Long): Accommodation {
        verifyOwnership(id, partnerId)
        return findById(id)
    }

    @Transactional
    fun update(accommodationId: Long, partnerId: Long, command: UpdateAccommodationCommand) {
        verifyOwnership(accommodationId, partnerId)
        val accommodation = findById(accommodationId)
        accommodation.updateInfo(name = command.name, description = command.description)
    }

    @Transactional(readOnly = true)
    fun verifyOwnership(accommodationId: Long, partnerId: Long) {
        val accommodation = findById(accommodationId)
        if (accommodation.partnerId != partnerId) {
            throw ForbiddenException(message = "자신의 숙소만 접근할 수 있습니다.")
        }
    }
}

data class CreateAccommodationCommand(
    val name: String,
    val type: AccommodationType,
    val region: String,
    val address: String,
    val description: String? = null,
)

data class UpdateAccommodationCommand(
    val name: String,
    val description: String?,
)
