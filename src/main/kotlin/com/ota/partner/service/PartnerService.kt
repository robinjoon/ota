package com.ota.partner.service

import com.ota.common.exception.DuplicateException
import com.ota.common.exception.NotFoundException
import com.ota.partner.domain.Partner
import com.ota.partner.repository.PartnerRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class PartnerService(
    private val partnerRepository: PartnerRepository,
) {

    @Transactional
    fun create(command: CreatePartnerCommand): Partner {
        if (partnerRepository.existsByEmail(command.email)) {
            throw DuplicateException("DUPLICATE_EMAIL", "이미 등록된 이메일입니다: ${command.email}")
        }
        val partner = Partner(
            businessName = command.businessName,
            contactName = command.contactName,
            email = command.email,
            phone = command.phone,
        )
        return partnerRepository.save(partner)
    }

    @Transactional(readOnly = true)
    fun findById(id: Long): Partner {
        return partnerRepository.findById(id)
            .orElseThrow { NotFoundException("PARTNER_NOT_FOUND", "파트너를 찾을 수 없습니다. id=$id") }
    }

    @Transactional(readOnly = true)
    fun verifyExists(id: Long) {
        if (!partnerRepository.existsById(id)) {
            throw NotFoundException("PARTNER_NOT_FOUND", "파트너를 찾을 수 없습니다. id=$id")
        }
    }
}

data class CreatePartnerCommand(
    val businessName: String,
    val contactName: String,
    val email: String,
    val phone: String? = null,
)
