package com.ota.room.domain

import com.ota.common.domain.BaseEntity
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.Table

@Entity
@Table(name = "rooms")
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
        require(standardOccupancy >= 1) { "기준 인원은 1 이상이어야 합니다." }
        require(maxOccupancy >= standardOccupancy) {
            "최대 인원($maxOccupancy)은 기준 인원($standardOccupancy) 이상이어야 합니다."
        }
    }

    fun updateInfo(name: String, description: String?) {
        this.name = name
        this.description = description
    }
}
