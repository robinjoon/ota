package com.ota.booking.controller

import com.ota.booking.service.BookingService
import org.springframework.web.bind.annotation.RestController

@RestController
class BookingController(
    private val bookingService: BookingService,
)
