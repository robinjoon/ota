package com.ota.inventory.controller

import com.ota.common.dto.ApiResponse
import com.ota.inventory.domain.RoomInventory
import com.ota.inventory.service.GetInventoryCommand
import com.ota.inventory.service.InventoryService
import com.ota.inventory.service.SetInventoryCommand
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
import java.time.LocalDate

@RestController
class ExtranetInventoryController(
    private val inventoryService: InventoryService,
) {

    @PutMapping("/api/extranet/rooms/{roomId}/inventory")
    fun setInventory(
        @RequestHeader("X-User-Id") partnerId: Long,
        @PathVariable roomId: Long,
        @RequestBody @Valid request: SetInventoryRequest,
    ): ResponseEntity<ApiResponse<List<RoomInventoryResponse>>> {
        val inventories = inventoryService.setInventory(roomId, partnerId, request.toCommand())
        return ResponseEntity.ok(ApiResponse.ok(inventories.map { RoomInventoryResponse.from(it) }))
    }

    @GetMapping("/api/extranet/rooms/{roomId}/inventory")
    fun getInventory(
        @RequestHeader("X-User-Id") partnerId: Long,
        @PathVariable roomId: Long,
        @Valid request: GetInventoryRequest,
    ): ResponseEntity<ApiResponse<List<RoomInventoryResponse>>> {
        val inventories = inventoryService.getInventory(roomId, partnerId, request.toCommand())
        return ResponseEntity.ok(ApiResponse.ok(inventories.map { RoomInventoryResponse.from(it) }))
    }
}

data class SetInventoryRequest(
    @field:NotEmpty
    val inventories: Map<LocalDate, @NotNull @Positive Int>,
) {
    fun toCommand() = SetInventoryCommand(inventories = inventories)
}

data class GetInventoryRequest(
    @field:NotNull
    @field:DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    val checkIn: LocalDate,
    @field:NotNull
    @field:DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    val checkOut: LocalDate,
) {
    fun toCommand() = GetInventoryCommand(checkIn = checkIn, checkOut = checkOut)
}

data class RoomInventoryResponse(
    val id: Long,
    val roomId: Long,
    val date: LocalDate,
    val totalCount: Int,
    val availableCount: Int,
) {
    companion object {
        fun from(entity: RoomInventory) = RoomInventoryResponse(
            id = entity.id,
            roomId = entity.roomId,
            date = entity.date,
            totalCount = entity.totalCount,
            availableCount = entity.availableCount,
        )
    }
}
