package com.ota.accommodation.controller

import com.ota.accommodation.domain.Accommodation
import com.ota.accommodation.domain.AccommodationStatus
import com.ota.accommodation.domain.AccommodationType
import com.ota.accommodation.service.AccommodationService
import com.ota.accommodation.service.CreateAccommodationCommand
import com.ota.accommodation.service.UpdateAccommodationCommand
import com.ota.common.dto.ApiResponse
import jakarta.validation.Valid
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotNull
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestHeader
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import java.time.LocalDateTime

@RestController
@RequestMapping("/api/extranet/accommodations")
class ExtranetAccommodationController(
    private val accommodationService: AccommodationService,
) {

    @PostMapping
    fun create(
        @RequestHeader("X-User-Id") partnerId: Long,
        @RequestBody @Valid request: CreateAccommodationRequest,
    ): ResponseEntity<ApiResponse<AccommodationResponse>> {
        val accommodation = accommodationService.create(partnerId, request.toCommand())
        return ResponseEntity
            .status(HttpStatus.CREATED)
            .body(ApiResponse.ok(AccommodationResponse.from(accommodation)))
    }

    @GetMapping
    fun findMyAccommodations(
        @RequestHeader("X-User-Id") partnerId: Long,
    ): ResponseEntity<ApiResponse<List<AccommodationResponse>>> {
        val accommodations = accommodationService.findByPartnerId(partnerId)
        return ResponseEntity.ok(ApiResponse.ok(accommodations.map { AccommodationResponse.from(it) }))
    }

    @GetMapping("/{id}")
    fun findById(
        @RequestHeader("X-User-Id") partnerId: Long,
        @PathVariable id: Long,
    ): ResponseEntity<ApiResponse<AccommodationResponse>> {
        val accommodation = accommodationService.findByIdAndPartnerId(id, partnerId)
        return ResponseEntity.ok(ApiResponse.ok(AccommodationResponse.from(accommodation)))
    }

    @PutMapping("/{id}")
    fun update(
        @RequestHeader("X-User-Id") partnerId: Long,
        @PathVariable id: Long,
        @RequestBody @Valid request: UpdateAccommodationRequest,
    ): ResponseEntity<ApiResponse<AccommodationResponse>> {
        accommodationService.update(id, partnerId, request.toCommand())
        val accommodation = accommodationService.findById(id)
        return ResponseEntity.ok(ApiResponse.ok(AccommodationResponse.from(accommodation)))
    }
}

data class CreateAccommodationRequest(
    @field:NotBlank
    val name: String,
    @field:NotNull
    val type: AccommodationType,
    @field:NotBlank
    val region: String,
    @field:NotBlank
    val address: String,
    val description: String? = null,
) {
    fun toCommand() = CreateAccommodationCommand(
        name = name,
        type = type,
        region = region,
        address = address,
        description = description,
    )
}

data class UpdateAccommodationRequest(
    @field:NotBlank
    val name: String,
    val description: String?,
) {
    fun toCommand() = UpdateAccommodationCommand(
        name = name,
        description = description,
    )
}

data class AccommodationResponse(
    val id: Long,
    val name: String,
    val type: AccommodationType,
    val status: AccommodationStatus,
    val region: String,
    val address: String,
    val description: String?,
    val partnerId: Long,
    val createdAt: LocalDateTime,
) {
    companion object {
        fun from(entity: Accommodation) = AccommodationResponse(
            id = entity.id,
            name = entity.name,
            type = entity.type,
            status = entity.status,
            region = entity.region,
            address = entity.address,
            description = entity.description,
            partnerId = entity.partnerId,
            createdAt = entity.createdAt,
        )
    }
}
