package com.ota.partner.repository

import com.ota.partner.domain.Partner
import org.springframework.data.jpa.repository.JpaRepository

interface PartnerRepository : JpaRepository<Partner, Long> {

    fun existsByEmail(email: String): Boolean
}
