package com.ota.partner.controller

import com.ota.common.dto.ApiResponse
import com.ota.partner.domain.Partner
import com.ota.partner.domain.PartnerStatus
import com.ota.partner.service.CreatePartnerCommand
import com.ota.partner.service.PartnerService
import jakarta.validation.Valid
import jakarta.validation.constraints.Email
import jakarta.validation.constraints.NotBlank
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestHeader
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/admin/partners")
class PartnerController(
    private val partnerService: PartnerService,
) {

    @PostMapping
    fun create(
        @RequestHeader("X-User-Role") role: String,
        @RequestBody @Valid request: CreatePartnerRequest,
    ): ResponseEntity<ApiResponse<PartnerResponse>> {
        val partner = partnerService.create(request.toCommand())
        return ResponseEntity
            .status(HttpStatus.CREATED)
            .body(ApiResponse.ok(PartnerResponse.from(partner)))
    }

    @GetMapping("/{id}")
    fun findById(
        @RequestHeader("X-User-Role") role: String,
        @PathVariable id: Long,
    ): ResponseEntity<ApiResponse<PartnerResponse>> {
        val partner = partnerService.findById(id)
        return ResponseEntity.ok(ApiResponse.ok(PartnerResponse.from(partner)))
    }
}

data class CreatePartnerRequest(
    @field:NotBlank
    val businessName: String,
    @field:NotBlank
    val contactName: String,
    @field:NotBlank @field:Email
    val email: String,
    val phone: String? = null,
) {
    fun toCommand() = CreatePartnerCommand(
        businessName = businessName,
        contactName = contactName,
        email = email,
        phone = phone,
    )
}

data class PartnerResponse(
    val id: Long,
    val businessName: String,
    val contactName: String,
    val email: String,
    val phone: String?,
    val status: PartnerStatus,
) {
    companion object {
        fun from(entity: Partner) = PartnerResponse(
            id = entity.id,
            businessName = entity.businessName,
            contactName = entity.contactName,
            email = entity.email,
            phone = entity.phone,
            status = entity.status,
        )
    }
}
