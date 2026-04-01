package com.ota.booking.service

import com.ota.booking.repository.BookingRepository
import org.springframework.stereotype.Service

@Service
class BookingService(
    private val bookingRepository: BookingRepository,
)
