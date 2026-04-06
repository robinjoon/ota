package com.ota.inventory.domain

import com.ota.common.domain.BaseEntity
import com.ota.common.exception.InvalidArgumentException
import com.ota.common.exception.InvalidStateException
import com.ota.common.exception.InventoryNotAvailableException
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Index
import jakarta.persistence.Table
import jakarta.persistence.UniqueConstraint
import java.time.LocalDate

@Entity
@Table(
    name = "room_inventories",
    indexes = [Index(name = "idx_inventory_room_date", columnList = "room_id, date")],
    uniqueConstraints = [UniqueConstraint(name = "uk_room_inventory_room_date", columnNames = ["room_id", "date"])],
)
class RoomInventory(

    @Column(name = "room_id", nullable = false)
    val roomId: Long,

    @Column(nullable = false)
    val date: LocalDate,

    @Column(nullable = false)
    var totalCount: Int,

    @Column(nullable = false)
    var availableCount: Int,

) : BaseEntity() {

    init {
        if (totalCount < 1) throw InvalidArgumentException(message = "총 수량은 1 이상이어야 합니다.")
        if (availableCount < 0) throw InvalidArgumentException(message = "잔여 수량은 0 이상이어야 합니다.")
        if (availableCount > totalCount) throw InvalidArgumentException(message = "잔여 수량($availableCount)은 총 수량($totalCount)을 초과할 수 없습니다.")
    }

    fun decrease() {
        if (availableCount <= 0) {
            throw InventoryNotAvailableException(message = "재고가 없습니다. roomId=$roomId, date=$date")
        }
        availableCount--
    }

    fun increase() {
        if (availableCount >= totalCount) {
            throw InvalidStateException(message = "재고가 이미 최대입니다.")
        }
        availableCount++
    }

    fun changeTotalCount(newTotalCount: Int) {
        if (newTotalCount < 1) throw InvalidArgumentException(message = "총 수량은 1 이상이어야 합니다.")
        val reserved = totalCount - availableCount
        if (newTotalCount < reserved) {
            throw InvalidStateException(message = "총 수량($newTotalCount)은 이미 예약된 수량($reserved)보다 적을 수 없습니다.")
        }
        totalCount = newTotalCount
        availableCount = newTotalCount - reserved
    }
}
