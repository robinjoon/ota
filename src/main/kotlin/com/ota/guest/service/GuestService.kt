package com.ota.guest.service

import com.ota.common.exception.DuplicateException
import com.ota.common.exception.NotFoundException
import com.ota.guest.domain.Guest
import com.ota.guest.repository.GuestRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class GuestService(
    private val guestRepository: GuestRepository,
) {

    @Transactional
    fun create(command: CreateGuestCommand): Guest {
        if (guestRepository.existsByEmail(command.email)) {
            throw DuplicateException("DUPLICATE_EMAIL", "이미 존재하는 이메일입니다: ${command.email}")
        }
        return guestRepository.save(
            Guest(name = command.name, email = command.email, phone = command.phone),
        )
    }

    @Transactional(readOnly = true)
    fun findById(id: Long): Guest {
        return guestRepository.findById(id)
            .orElseThrow { NotFoundException("GUEST_NOT_FOUND", "고객을 찾을 수 없습니다. id=$id") }
    }

    @Transactional(readOnly = true)
    fun verifyExists(id: Long) {
        if (!guestRepository.existsById(id)) {
            throw NotFoundException("GUEST_NOT_FOUND", "고객을 찾을 수 없습니다. id=$id")
        }
    }
}

data class CreateGuestCommand(
    val name: String,
    val email: String,
    val phone: String? = null,
)
