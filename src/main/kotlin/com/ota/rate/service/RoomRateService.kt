package com.ota.rate.service

import com.ota.accommodation.service.AccommodationService
import com.ota.common.exception.InvalidArgumentException
import com.ota.rate.domain.RoomRate
import com.ota.rate.repository.RoomRateRepository
import com.ota.room.service.RoomService
import org.springframework.cache.CacheManager
import org.springframework.cache.caffeine.CaffeineCache
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.transaction.support.TransactionSynchronization
import org.springframework.transaction.support.TransactionSynchronizationManager
import java.math.BigDecimal
import java.time.LocalDate

@Service
class RoomRateService(
    private val roomRateRepository: RoomRateRepository,
    private val roomService: RoomService,
    private val accommodationService: AccommodationService,
    private val cacheManager: CacheManager,
) {

    @Transactional
    fun setRates(roomId: Long, partnerId: Long, command: SetRatesCommand): List<RoomRate> {
        if (command.rates.isEmpty()) {
            throw InvalidArgumentException(message = "설정할 요금이 비어 있습니다.")
        }
        val accommodationId = verifyRoomOwnership(roomId, partnerId)
        evictRatesCacheAfterCommit(accommodationId)

        val existingRates = roomRateRepository.findByRoomIdAndDateIn(roomId, command.rates.keys)
            .associateBy { it.date }

        return command.rates.map { (date, price) ->
            val existing = existingRates[date]
            existing?.apply { changePrice(price) }
                ?: roomRateRepository.save(RoomRate(roomId = roomId, date = date, price = price))
        }
    }

    @Transactional(readOnly = true)
    fun getRates(roomId: Long, partnerId: Long, command: GetRatesCommand): List<RoomRate> {
        if (!command.checkOut.isAfter(command.checkIn)) {
            throw InvalidArgumentException(message = "체크아웃 날짜는 체크인 날짜보다 이후여야 합니다.")
        }
        verifyRoomOwnership(roomId, partnerId)
        return roomRateRepository.findByRoomIdAndDateRange(roomId, command.checkIn, command.checkOut)
    }

    @Transactional(readOnly = true)
    fun calculateTotalPrice(roomId: Long, checkIn: LocalDate, checkOut: LocalDate): BigDecimal {
        val rates = roomRateRepository.findByRoomIdAndDateRange(roomId, checkIn, checkOut)
        return rates.sumOf { it.price }
    }

    private fun verifyRoomOwnership(roomId: Long, partnerId: Long): Long {
        val accommodationId = roomService.getAccommodationId(roomId)
        accommodationService.verifyOwnership(accommodationId, partnerId)
        return accommodationId
    }

    private fun evictRatesCacheAfterCommit(accommodationId: Long) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            evictRatesCache(accommodationId)
            return
        }
        TransactionSynchronizationManager.registerSynchronization(object : TransactionSynchronization {
            override fun afterCommit() {
                evictRatesCache(accommodationId)
            }
        })
    }

    private fun evictRatesCache(accommodationId: Long) {
        val cache = cacheManager.getCache("accommodationRates") ?: return
        val nativeCache = (cache as CaffeineCache).nativeCache
        val prefix = "$accommodationId:"
        nativeCache.asMap().keys
            .filter { it.toString().startsWith(prefix) }
            .forEach { cache.evict(it) }
    }
}

data class SetRatesCommand(
    val rates: Map<LocalDate, BigDecimal>,
)

data class GetRatesCommand(
    val checkIn: LocalDate,
    val checkOut: LocalDate,
)
