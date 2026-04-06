package com.ota.booking.service

import com.ota.booking.domain.BookingStatus
import com.ota.booking.repository.BookingRepository
import com.ota.inventory.service.InventoryService
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDateTime

@Component
class BookingExpiryScheduler(
    private val bookingRepository: BookingRepository,
    private val inventoryService: InventoryService,
) {

    @Scheduled(fixedRate = 60_000)
    @Transactional
    fun expirePendingBookings() {
        val cutoff = LocalDateTime.now().minusMinutes(30)
        val expired = bookingRepository.findByStatusAndCreatedAtBefore(BookingStatus.PENDING, cutoff)
        expired.forEach { booking ->
            booking.expire()
            inventoryService.restoreStock(booking.roomId, booking.checkIn, booking.checkOut)
        }
    }
}
