package com.ota.guest.repository

import com.ota.guest.domain.Guest
import org.springframework.data.jpa.repository.JpaRepository

interface GuestRepository : JpaRepository<Guest, Long> {

    fun existsByEmail(email: String): Boolean
}
