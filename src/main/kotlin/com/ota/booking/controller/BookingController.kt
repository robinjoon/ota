package com.ota.booking.controller

import com.ota.booking.domain.Booking
import com.ota.booking.domain.BookingStatus
import com.ota.booking.service.BookingService
import com.ota.booking.service.CreateBookingCommand
import com.ota.common.dto.ApiResponse
import jakarta.validation.Valid
import jakarta.validation.constraints.NotNull
import jakarta.validation.constraints.Positive
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.format.annotation.DateTimeFormat
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestHeader
import org.springframework.web.bind.annotation.RestController
import java.math.BigDecimal
import java.time.LocalDate

@RestController
class BookingController(
    private val bookingService: BookingService,
) {

    @PostMapping("/api/bookings")
    fun createBooking(
        @RequestHeader("X-User-Id") guestId: Long,
        @RequestBody @Valid request: CreateBookingRequest,
    ): ResponseEntity<ApiResponse<BookingResponse>> {
        val booking = bookingService.createBooking(guestId, request.toCommand())
        return ResponseEntity
            .status(HttpStatus.CREATED)
            .body(ApiResponse.ok(BookingResponse.from(booking)))
    }

    @PostMapping("/api/bookings/{bookingId}/cancel")
    fun cancelBooking(
        @RequestHeader("X-User-Id") guestId: Long,
        @PathVariable bookingId: Long,
    ): ResponseEntity<ApiResponse<Unit>> {
        bookingService.cancelBooking(guestId, bookingId)
        return ResponseEntity.ok(ApiResponse.ok(Unit))
    }

    @GetMapping("/api/bookings/{bookingId}")
    fun getBooking(
        @PathVariable bookingId: Long,
    ): ResponseEntity<ApiResponse<BookingResponse>> {
        val booking = bookingService.findById(bookingId)
        return ResponseEntity.ok(ApiResponse.ok(BookingResponse.from(booking)))
    }

    @GetMapping("/api/bookings")
    fun getMyBookings(
        @RequestHeader("X-User-Id") guestId: Long,
        pageable: Pageable,
    ): ResponseEntity<ApiResponse<Page<BookingResponse>>> {
        val bookings = bookingService.findByGuestId(guestId, pageable)
        return ResponseEntity.ok(ApiResponse.ok(bookings.map { BookingResponse.from(it) }))
    }
}

data class CreateBookingRequest(
    @field:NotNull @field:Positive
    val roomId: Long,

    @field:NotNull
    @field:DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    val checkIn: LocalDate,

    @field:NotNull
    @field:DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    val checkOut: LocalDate,

    @field:NotNull @field:Positive
    val guestCount: Int,
) {
    fun toCommand() = CreateBookingCommand(
        roomId = roomId,
        checkIn = checkIn,
        checkOut = checkOut,
        guestCount = guestCount,
    )
}

data class BookingResponse(
    val id: Long,
    val guestId: Long,
    val roomId: Long,
    val accommodationId: Long,
    val checkIn: LocalDate,
    val checkOut: LocalDate,
    val guestCount: Int,
    val totalPrice: BigDecimal,
    val status: BookingStatus,
    val bookingNumber: String,
) {
    companion object {
        fun from(entity: Booking) = BookingResponse(
            id = entity.id,
            guestId = entity.guestId,
            roomId = entity.roomId,
            accommodationId = entity.accommodationId,
            checkIn = entity.checkIn,
            checkOut = entity.checkOut,
            guestCount = entity.guestCount,
            totalPrice = entity.totalPrice,
            status = entity.status,
            bookingNumber = entity.bookingNumber,
        )
    }
}
