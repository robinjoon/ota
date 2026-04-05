package com.ota.search.controller

import com.ota.accommodation.domain.AccommodationType
import com.ota.common.dto.ApiResponse
import com.ota.search.dto.SearchResult
import com.ota.search.service.AccommodationRateResult
import com.ota.search.service.DailyRate
import com.ota.search.service.GetAccommodationRatesCommand
import com.ota.search.service.RoomRateDetail
import com.ota.search.service.SearchCommand
import com.ota.search.service.SearchService
import jakarta.validation.Valid
import jakarta.validation.constraints.NotNull
import jakarta.validation.constraints.Positive
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.format.annotation.DateTimeFormat
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RestController
import java.math.BigDecimal
import java.time.LocalDate

@RestController
class SearchController(
    private val searchService: SearchService,
) {

    @GetMapping("/api/accommodations/search")
    fun search(
        @Valid request: SearchRequest,
        pageable: Pageable,
    ): ResponseEntity<ApiResponse<Page<SearchResultResponse>>> {
        val results = searchService.search(request.toCommand(), pageable)
        return ResponseEntity.ok(ApiResponse.ok(results.map { SearchResultResponse.from(it) }))
    }

    @GetMapping("/api/accommodations/{accommodationId}/rates")
    fun getAccommodationRates(
        @PathVariable accommodationId: Long,
        @Valid request: AccommodationRatesRequest,
    ): ResponseEntity<ApiResponse<AccommodationRatesResponse>> {
        val result = searchService.getAccommodationRates(accommodationId, request.toCommand())
        return ResponseEntity.ok(ApiResponse.ok(AccommodationRatesResponse.from(result)))
    }
}

data class SearchRequest(
    @field:NotNull
    @field:DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    val checkIn: LocalDate,

    @field:NotNull
    @field:DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    val checkOut: LocalDate,

    val region: String? = null,

    @field:Positive
    val guestCount: Int? = null,

    @field:Positive
    val minPrice: BigDecimal? = null,

    @field:Positive
    val maxPrice: BigDecimal? = null,

    val accommodationType: AccommodationType? = null,
) {
    fun toCommand() = SearchCommand(
        checkIn = checkIn,
        checkOut = checkOut,
        region = region,
        guestCount = guestCount,
        minPrice = minPrice,
        maxPrice = maxPrice,
        accommodationType = accommodationType,
    )
}

data class AccommodationRatesRequest(
    @field:NotNull
    @field:DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    val checkIn: LocalDate,

    @field:NotNull
    @field:DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    val checkOut: LocalDate,
) {
    fun toCommand() = GetAccommodationRatesCommand(checkIn = checkIn, checkOut = checkOut)
}

data class SearchResultResponse(
    val accommodationId: Long,
    val accommodationName: String,
    val accommodationType: AccommodationType,
    val region: String,
    val address: String,
    val roomId: Long,
    val roomName: String,
    val maxOccupancy: Int,
    val totalPrice: BigDecimal,
    val minAvailableCount: Int,
) {
    companion object {
        fun from(result: SearchResult) = SearchResultResponse(
            accommodationId = result.accommodationId,
            accommodationName = result.accommodationName,
            accommodationType = result.accommodationType,
            region = result.region,
            address = result.address,
            roomId = result.roomId,
            roomName = result.roomName,
            maxOccupancy = result.maxOccupancy,
            totalPrice = result.totalPrice,
            minAvailableCount = result.minAvailableCount,
        )
    }
}

data class AccommodationRatesResponse(
    val accommodationId: Long,
    val accommodationName: String,
    val rooms: List<RoomRateDetailResponse>,
) {
    companion object {
        fun from(result: AccommodationRateResult) = AccommodationRatesResponse(
            accommodationId = result.accommodationId,
            accommodationName = result.accommodationName,
            rooms = result.rooms.map { RoomRateDetailResponse.from(it) },
        )
    }
}

data class RoomRateDetailResponse(
    val roomId: Long,
    val roomName: String,
    val maxOccupancy: Int,
    val rates: List<DailyRateResponse>,
    val totalPrice: BigDecimal,
) {
    companion object {
        fun from(detail: RoomRateDetail) = RoomRateDetailResponse(
            roomId = detail.roomId,
            roomName = detail.roomName,
            maxOccupancy = detail.maxOccupancy,
            rates = detail.rates.map { DailyRateResponse(it.date, it.price) },
            totalPrice = detail.totalPrice,
        )
    }
}

data class DailyRateResponse(
    val date: LocalDate,
    val price: BigDecimal,
)
