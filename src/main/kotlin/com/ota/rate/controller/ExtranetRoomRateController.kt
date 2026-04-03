package com.ota.rate.controller

import com.ota.common.dto.ApiResponse
import com.ota.rate.domain.RoomRate
import com.ota.rate.service.RoomRateService
import com.ota.rate.service.GetRatesCommand
import com.ota.rate.service.SetRatesCommand
import jakarta.validation.Valid
import jakarta.validation.constraints.NotEmpty
import jakarta.validation.constraints.NotNull
import jakarta.validation.constraints.Positive
import org.springframework.format.annotation.DateTimeFormat
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestHeader
import org.springframework.web.bind.annotation.RestController
import java.math.BigDecimal
import java.time.LocalDate

@RestController
class ExtranetRoomRateController(
    private val roomRateService: RoomRateService,
) {

    @PutMapping("/api/extranet/rooms/{roomId}/rates")
    fun setRates(
        @RequestHeader("X-User-Id") partnerId: Long,
        @PathVariable roomId: Long,
        @RequestBody @Valid request: SetRatesRequest,
    ): ResponseEntity<ApiResponse<List<RoomRateResponse>>> {
        val rates = roomRateService.setRates(roomId, partnerId, request.toCommand())
        return ResponseEntity.ok(ApiResponse.ok(rates.map { RoomRateResponse.from(it) }))
    }

    @GetMapping("/api/extranet/rooms/{roomId}/rates")
    fun getRates(
        @RequestHeader("X-User-Id") partnerId: Long,
        @PathVariable roomId: Long,
        @Valid request: GetRatesRequest,
    ): ResponseEntity<ApiResponse<List<RoomRateResponse>>> {
        val rates = roomRateService.getRates(roomId, partnerId, request.toCommand())
        return ResponseEntity.ok(ApiResponse.ok(rates.map { RoomRateResponse.from(it) }))
    }
}

data class SetRatesRequest(
    @field:NotEmpty
    val rates: Map<LocalDate, @NotNull @Positive BigDecimal>,
) {
    fun toCommand() = SetRatesCommand(rates = rates)
}

data class GetRatesRequest(
    @field:NotNull
    @field:DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    val checkIn: LocalDate,
    @field:NotNull
    @field:DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    val checkOut: LocalDate,
) {
    fun toCommand() = GetRatesCommand(checkIn = checkIn, checkOut = checkOut)
}

data class RoomRateResponse(
    val id: Long,
    val roomId: Long,
    val date: LocalDate,
    val price: BigDecimal,
) {
    companion object {
        fun from(entity: RoomRate) = RoomRateResponse(
            id = entity.id,
            roomId = entity.roomId,
            date = entity.date,
            price = entity.price,
        )
    }
}
