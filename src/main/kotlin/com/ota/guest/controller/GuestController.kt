package com.ota.guest.controller

import com.ota.common.dto.ApiResponse
import com.ota.guest.domain.Guest
import com.ota.guest.service.CreateGuestCommand
import com.ota.guest.service.GuestService
import jakarta.validation.Valid
import jakarta.validation.constraints.Email
import jakarta.validation.constraints.NotBlank
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RestController

@RestController
class GuestController(
    private val guestService: GuestService,
) {

    @PostMapping("/api/guests")
    fun create(
        @RequestBody @Valid request: CreateGuestRequest,
    ): ResponseEntity<ApiResponse<GuestResponse>> {
        val guest = guestService.create(request.toCommand())
        return ResponseEntity
            .status(HttpStatus.CREATED)
            .body(ApiResponse.ok(GuestResponse.from(guest)))
    }
}

data class CreateGuestRequest(
    @field:NotBlank val name: String,
    @field:NotBlank @field:Email val email: String,
    val phone: String? = null,
) {
    fun toCommand() = CreateGuestCommand(name = name, email = email, phone = phone)
}

data class GuestResponse(
    val id: Long,
    val name: String,
    val email: String,
    val phone: String?,
) {
    companion object {
        fun from(entity: Guest) = GuestResponse(
            id = entity.id,
            name = entity.name,
            email = entity.email,
            phone = entity.phone,
        )
    }
}
