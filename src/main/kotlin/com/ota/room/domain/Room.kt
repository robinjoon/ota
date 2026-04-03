package com.ota.room.domain

import com.ota.common.domain.BaseEntity
import com.ota.common.exception.InvalidArgumentException
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.Index
import jakarta.persistence.Table

@Entity
@Table(
    name = "rooms",
    indexes = [Index(name = "idx_room_accommodation", columnList = "accommodation_id")],
)
class Room(

    @Column(nullable = false)
    var name: String,

    @Column(nullable = false)
    val accommodationId: Long,

    @Column(nullable = false)
    var standardOccupancy: Int,

    @Column(nullable = false)
    var maxOccupancy: Int,

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    var bedType: BedType,

    var description: String? = null,

) : BaseEntity() {

    init {
        validateName(name)
        if (standardOccupancy < 1) throw InvalidArgumentException(message = "기준 인원은 1 이상이어야 합니다.")
        if (maxOccupancy < standardOccupancy) throw InvalidArgumentException(message = "최대 인원($maxOccupancy)은 기준 인원($standardOccupancy) 이상이어야 합니다.")
    }

    fun updateInfo(name: String, description: String?) {
        validateName(name)
        this.name = name
        this.description = description
    }

    private fun validateName(name: String) {
        if (name.isBlank()) throw InvalidArgumentException(message = "객실명은 비어 있을 수 없습니다.")
    }
}
