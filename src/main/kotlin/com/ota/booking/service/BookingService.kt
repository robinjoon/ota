package com.ota.booking.service

import com.ota.booking.domain.Booking
import com.ota.booking.event.BookingCancelledEvent
import com.ota.booking.event.BookingConfirmedEvent
import com.ota.booking.repository.BookingRepository
import com.ota.common.exception.ForbiddenException
import com.ota.common.exception.NotFoundException
import com.ota.guest.service.GuestService
import com.ota.inventory.service.InventoryService
import com.ota.payment.service.PaymentService
import com.ota.rate.service.RoomRateService
import com.ota.room.service.RoomService
import org.springframework.context.ApplicationEventPublisher
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDate
import java.util.UUID

@Service
class BookingService(
    private val bookingRepository: BookingRepository,
    private val inventoryService: InventoryService,
    private val guestService: GuestService,
    private val roomService: RoomService,
    private val roomRateService: RoomRateService,
    private val paymentService: PaymentService,
    private val eventPublisher: ApplicationEventPublisher,
) {

    @Transactional
    fun createBooking(guestId: Long, command: CreateBookingCommand): Booking {
        guestService.verifyExists(guestId)
        val accommodationId = roomService.getAccommodationId(command.roomId)

        val totalPrice = roomRateService.calculateTotalPrice(command.roomId, command.checkIn, command.checkOut)

        inventoryService.decreaseStock(command.roomId, command.checkIn, command.checkOut)

        val booking = Booking(
            guestId = guestId,
            roomId = command.roomId,
            accommodationId = accommodationId,
            checkIn = command.checkIn,
            checkOut = command.checkOut,
            guestCount = command.guestCount,
            totalPrice = totalPrice,
            bookingNumber = UUID.randomUUID().toString().substring(0, 8).uppercase(),
        )
        bookingRepository.save(booking)

        paymentService.createPayment(booking.id, booking.totalPrice)

        return booking
    }

    @Transactional
    fun confirmBooking(bookingId: Long) {
        val booking = findById(bookingId)
        booking.confirm()
        eventPublisher.publishEvent(
            BookingConfirmedEvent(booking.id, booking.roomId, booking.checkIn, booking.checkOut),
        )
    }

    @Transactional
    fun cancelBooking(guestId: Long, bookingId: Long) {
        val booking = findById(bookingId)
        if (booking.guestId != guestId) {
            throw ForbiddenException(message = "자신의 예약만 취소할 수 있습니다.")
        }
        booking.cancel()
        inventoryService.restoreStock(booking.roomId, booking.checkIn, booking.checkOut)
        eventPublisher.publishEvent(
            BookingCancelledEvent(booking.id, booking.roomId, booking.checkIn, booking.checkOut),
        )
    }

    @Transactional(readOnly = true)
    fun findById(id: Long): Booking {
        return bookingRepository.findById(id)
            .orElseThrow { NotFoundException("BOOKING_NOT_FOUND", "예약을 찾을 수 없습니다. id=$id") }
    }

    @Transactional(readOnly = true)
    fun findByGuestId(guestId: Long, pageable: Pageable): Page<Booking> {
        return bookingRepository.findByGuestId(guestId, pageable)
    }
}

data class CreateBookingCommand(
    val roomId: Long,
    val checkIn: LocalDate,
    val checkOut: LocalDate,
    val guestCount: Int,
)
