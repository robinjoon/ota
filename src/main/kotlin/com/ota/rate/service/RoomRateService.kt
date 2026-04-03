package com.ota.rate.service

import com.ota.accommodation.service.AccommodationService
import com.ota.common.exception.InvalidArgumentException
import com.ota.rate.domain.RoomRate
import com.ota.rate.repository.RoomRateRepository
import com.ota.room.service.RoomService
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.math.BigDecimal
import java.time.LocalDate

@Service
class RoomRateService(
    private val roomRateRepository: RoomRateRepository,
    private val roomService: RoomService,
    private val accommodationService: AccommodationService,
) {

    @Transactional
    fun setRates(roomId: Long, partnerId: Long, command: SetRatesCommand): List<RoomRate> {
        if (command.rates.isEmpty()) {
            throw InvalidArgumentException(message = "설정할 요금이 비어 있습니다.")
        }
        verifyRoomOwnership(roomId, partnerId)

        val dates = command.rates.keys.toList()
        val existingRates = roomRateRepository.findByRoomIdAndDateRange(
            roomId, dates.min(), dates.max().plusDays(1),
        ).associateBy { it.date }

        val result = mutableListOf<RoomRate>()
        for ((date, price) in command.rates) {
            val existing = existingRates[date]
            if (existing != null) {
                existing.changePrice(price)
                result.add(existing)
            } else {
                result.add(roomRateRepository.save(RoomRate(roomId = roomId, date = date, price = price)))
            }
        }
        return result
    }

    @Transactional(readOnly = true)
    fun getRates(roomId: Long, partnerId: Long, command: GetRatesCommand): List<RoomRate> {
        if (!command.checkOut.isAfter(command.checkIn)) {
            throw InvalidArgumentException(message = "체크아웃 날짜는 체크인 날짜보다 이후여야 합니다.")
        }
        verifyRoomOwnership(roomId, partnerId)
        return roomRateRepository.findByRoomIdAndDateRange(roomId, command.checkIn, command.checkOut)
    }

    private fun verifyRoomOwnership(roomId: Long, partnerId: Long) {
        val room = roomService.findById(roomId)
        accommodationService.verifyOwnership(room.accommodationId, partnerId)
    }
}

data class SetRatesCommand(
    val rates: Map<LocalDate, BigDecimal>,
)

data class GetRatesCommand(
    val checkIn: LocalDate,
    val checkOut: LocalDate,
)
