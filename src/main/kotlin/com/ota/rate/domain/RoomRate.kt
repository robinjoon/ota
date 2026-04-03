package com.ota.rate.domain

import com.ota.common.domain.BaseEntity
import com.ota.common.exception.InvalidArgumentException
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Index
import jakarta.persistence.Table
import jakarta.persistence.UniqueConstraint
import java.math.BigDecimal
import java.time.LocalDate

@Entity
@Table(
    name = "room_rates",
    indexes = [Index(name = "idx_room_rate_room_date", columnList = "room_id, date")],
    uniqueConstraints = [UniqueConstraint(columnNames = ["room_id", "date"])],
)
class RoomRate(

    @Column(name = "room_id", nullable = false)
    val roomId: Long,

    @Column(nullable = false)
    val date: LocalDate,

    @Column(nullable = false)
    var price: BigDecimal,

) : BaseEntity() {

    init {
        if (price < BigDecimal.ZERO) throw InvalidArgumentException(message = "가격은 0 이상이어야 합니다.")
    }

    fun changePrice(newPrice: BigDecimal) {
        if (newPrice < BigDecimal.ZERO) throw InvalidArgumentException(message = "가격은 0 이상이어야 합니다.")
        this.price = newPrice
    }
}
