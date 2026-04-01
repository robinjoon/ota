package com.ota.accommodation.repository

import com.ota.accommodation.domain.Accommodation
import com.ota.accommodation.domain.AccommodationStatus
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository

interface AccommodationRepository : JpaRepository<Accommodation, Long> {

    fun findByPartnerId(partnerId: Long): List<Accommodation>

    fun findByStatus(status: AccommodationStatus, pageable: Pageable): Page<Accommodation>
}
