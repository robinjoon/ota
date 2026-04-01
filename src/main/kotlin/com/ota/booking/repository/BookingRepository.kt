package com.ota.booking.repository

import com.ota.booking.domain.Booking
import org.springframework.data.jpa.repository.JpaRepository

interface BookingRepository : JpaRepository<Booking, Long>
