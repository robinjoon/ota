package com.ota.search.service

import com.ota.accommodation.domain.AccommodationStatus
import com.ota.accommodation.domain.AccommodationType
import com.ota.accommodation.repository.AccommodationRepository
import com.ota.common.exception.InvalidArgumentException
import com.ota.common.exception.NotFoundException
import com.ota.rate.repository.RoomRateRepository
import com.ota.room.repository.RoomRepository
import com.ota.search.dto.SearchResult
import com.ota.search.dto.SearchSource
import com.ota.search.dto.UnifiedSearchResult
import com.ota.search.repository.SearchQueryRepository
import com.ota.supplier.adapter.SupplierAdapter
import com.ota.supplier.client.SupplierClient
import org.slf4j.LoggerFactory
import org.springframework.cache.annotation.Cacheable
import org.springframework.data.domain.Page
import org.springframework.data.domain.PageImpl
import org.springframework.data.domain.Pageable
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.math.BigDecimal
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit

@Service
class SearchService(
    private val searchQueryRepository: SearchQueryRepository,
    private val accommodationRepository: AccommodationRepository,
    private val roomRepository: RoomRepository,
    private val roomRateRepository: RoomRateRepository,
    private val supplierClient: SupplierClient,
    private val supplierAdapter: SupplierAdapter,
) {

    private val log = LoggerFactory.getLogger(javaClass)

    @Transactional(readOnly = true)
    fun search(command: SearchCommand, pageable: Pageable): Page<UnifiedSearchResult> {
        validateDateRange(command.checkIn, command.checkOut)
        if (command.minPrice != null && command.maxPrice != null && command.minPrice > command.maxPrice) {
            throw InvalidArgumentException(message = "최소 가격이 최대 가격보다 클 수 없습니다.")
        }
        val nights = ChronoUnit.DAYS.between(command.checkIn, command.checkOut)

        val localFuture = CompletableFuture.supplyAsync {
            searchQueryRepository.searchWithAvailability(
                checkIn = command.checkIn,
                checkOut = command.checkOut,
                nights = nights,
                region = command.region,
                guestCount = command.guestCount,
                accommodationType = command.accommodationType,
                minPrice = command.minPrice,
                maxPrice = command.maxPrice,
                pageable = pageable,
            )
        }

        val supplierFuture = CompletableFuture.supplyAsync {
            searchSupplier(command)
        }

        val localResults = localFuture.get()
        val supplierResults = try {
            supplierFuture.get(3, TimeUnit.SECONDS)
        } catch (e: Exception) {
            log.warn("Supplier 검색 실패, 자사 결과만 반환: {}", e.message)
            emptyList()
        }

        val unified = localResults.content.map { UnifiedSearchResult.fromLocal(it) } + supplierResults
        return PageImpl(unified, pageable, localResults.totalElements + supplierResults.size)
    }

    private fun searchSupplier(command: SearchCommand): List<UnifiedSearchResult> {
        return try {
            val response = supplierClient.searchProperties(
                checkIn = command.checkIn,
                checkOut = command.checkOut,
                region = command.region,
                guestCount = command.guestCount,
            )
            supplierAdapter.toSearchResults(response.properties).map { UnifiedSearchResult.fromSupplier(it) }
        } catch (e: Exception) {
            log.warn("Supplier 검색 실패: {}", e.message)
            emptyList()
        }
    }

    @Cacheable(
        cacheNames = ["accommodationRates"],
        key = "#accommodationId + ':' + #command.checkIn + ':' + #command.checkOut",
    )
    @Transactional(readOnly = true)
    fun getAccommodationRates(
        accommodationId: Long,
        command: GetAccommodationRatesCommand,
    ): AccommodationRateResult {
        validateDateRange(command.checkIn, command.checkOut)

        val accommodation = accommodationRepository.findById(accommodationId)
            .orElseThrow { NotFoundException("ACCOMMODATION_NOT_FOUND", "숙소를 찾을 수 없습니다. id=$accommodationId") }

        if (accommodation.status != AccommodationStatus.ACTIVE) {
            throw NotFoundException("ACCOMMODATION_NOT_FOUND", "숙소를 찾을 수 없습니다. id=$accommodationId")
        }

        val rooms = roomRepository.findByAccommodationId(accommodationId)
        if (rooms.isEmpty()) {
            return AccommodationRateResult(
                accommodationId = accommodation.id,
                accommodationName = accommodation.name,
                rooms = emptyList(),
            )
        }

        val allRates = roomRateRepository.findByRoomIdsAndDateRange(
            rooms.map { it.id },
            command.checkIn,
            command.checkOut,
        )
        val ratesByRoomId = allRates.groupBy { it.roomId }

        val roomRates = rooms.map { room ->
            val rates = ratesByRoomId[room.id] ?: emptyList()
            RoomRateDetail(
                roomId = room.id,
                roomName = room.name,
                maxOccupancy = room.maxOccupancy,
                rates = rates.map { DailyRate(it.date, it.price) },
                totalPrice = rates.sumOf { it.price },
            )
        }

        return AccommodationRateResult(
            accommodationId = accommodation.id,
            accommodationName = accommodation.name,
            rooms = roomRates,
        )
    }

    private fun validateDateRange(checkIn: LocalDate, checkOut: LocalDate) {
        if (!checkOut.isAfter(checkIn)) {
            throw InvalidArgumentException(message = "체크아웃 날짜는 체크인 날짜보다 이후여야 합니다.")
        }
    }
}

data class SearchCommand(
    val checkIn: LocalDate,
    val checkOut: LocalDate,
    val region: String? = null,
    val guestCount: Int? = null,
    val minPrice: BigDecimal? = null,
    val maxPrice: BigDecimal? = null,
    val accommodationType: AccommodationType? = null,
)

data class GetAccommodationRatesCommand(
    val checkIn: LocalDate,
    val checkOut: LocalDate,
)

data class AccommodationRateResult(
    val accommodationId: Long,
    val accommodationName: String,
    val rooms: List<RoomRateDetail>,
)

data class RoomRateDetail(
    val roomId: Long,
    val roomName: String,
    val maxOccupancy: Int,
    val rates: List<DailyRate>,
    val totalPrice: BigDecimal,
)

data class DailyRate(
    val date: LocalDate,
    val price: BigDecimal,
)
