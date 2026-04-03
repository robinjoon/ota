package com.ota.room.controller

import com.ota.common.dto.ApiResponse
import com.ota.room.domain.BedType
import com.ota.room.domain.Room
import com.ota.room.service.CreateRoomCommand
import com.ota.room.service.RoomService
import com.ota.room.service.UpdateRoomCommand
import jakarta.validation.Valid
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotNull
import jakarta.validation.constraints.Positive
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestHeader
import org.springframework.web.bind.annotation.RestController
import java.time.LocalDateTime

@RestController
class ExtranetRoomController(
    private val roomService: RoomService,
) {

    @PostMapping("/api/extranet/accommodations/{accommodationId}/rooms")
    fun create(
        @RequestHeader("X-User-Id") partnerId: Long,
        @PathVariable accommodationId: Long,
        @RequestBody @Valid request: CreateRoomRequest,
    ): ResponseEntity<ApiResponse<RoomResponse>> {
        val room = roomService.create(accommodationId, partnerId, request.toCommand())
        return ResponseEntity
            .status(HttpStatus.CREATED)
            .body(ApiResponse.ok(RoomResponse.from(room)))
    }

    @GetMapping("/api/extranet/accommodations/{accommodationId}/rooms")
    fun findByAccommodationId(
        @RequestHeader("X-User-Id") partnerId: Long,
        @PathVariable accommodationId: Long,
    ): ResponseEntity<ApiResponse<List<RoomResponse>>> {
        val rooms = roomService.findByAccommodationId(accommodationId, partnerId)
        return ResponseEntity.ok(ApiResponse.ok(rooms.map { RoomResponse.from(it) }))
    }

    @PutMapping("/api/extranet/rooms/{roomId}")
    fun update(
        @RequestHeader("X-User-Id") partnerId: Long,
        @PathVariable roomId: Long,
        @RequestBody @Valid request: UpdateRoomRequest,
    ): ResponseEntity<ApiResponse<RoomResponse>> {
        val room = roomService.update(roomId, partnerId, request.toCommand())
        return ResponseEntity.ok(ApiResponse.ok(RoomResponse.from(room)))
    }
}

data class CreateRoomRequest(
    @field:NotBlank
    val name: String,
    @field:NotNull
    @field:Positive
    val standardOccupancy: Int,
    @field:NotNull
    @field:Positive
    val maxOccupancy: Int,
    @field:NotNull
    val bedType: BedType,
    val description: String? = null,
) {
    fun toCommand() = CreateRoomCommand(
        name = name,
        standardOccupancy = standardOccupancy,
        maxOccupancy = maxOccupancy,
        bedType = bedType,
        description = description,
    )
}

data class UpdateRoomRequest(
    @field:NotBlank
    val name: String,
    val description: String?,
) {
    fun toCommand() = UpdateRoomCommand(
        name = name,
        description = description,
    )
}

data class RoomResponse(
    val id: Long,
    val name: String,
    val accommodationId: Long,
    val standardOccupancy: Int,
    val maxOccupancy: Int,
    val bedType: BedType,
    val description: String?,
    val createdAt: LocalDateTime,
) {
    companion object {
        fun from(entity: Room) = RoomResponse(
            id = entity.id,
            name = entity.name,
            accommodationId = entity.accommodationId,
            standardOccupancy = entity.standardOccupancy,
            maxOccupancy = entity.maxOccupancy,
            bedType = entity.bedType,
            description = entity.description,
            createdAt = entity.createdAt,
        )
    }
}
