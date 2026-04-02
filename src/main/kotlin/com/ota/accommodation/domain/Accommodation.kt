package com.ota.accommodation.domain

import com.ota.common.domain.BaseEntity
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.Index
import jakarta.persistence.Table

@Entity
@Table(
    name = "accommodations",
    indexes = [Index(name = "idx_accommodation_status_region", columnList = "status, region")],
)
class Accommodation(

    @Column(nullable = false)
    var name: String,

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    val type: AccommodationType,

    @Column(nullable = false)
    val region: String,

    @Column(nullable = false)
    var address: String,

    var description: String? = null,

    @Column(nullable = false)
    val partnerId: Long,

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    var status: AccommodationStatus = AccommodationStatus.PENDING,

) : BaseEntity() {

    fun approve() {
        require(status == AccommodationStatus.PENDING) {
            "PENDING 상태에서만 승인할 수 있습니다. 현재: $status"
        }
        status = AccommodationStatus.APPROVED
    }

    fun deactivate() {
        require(status == AccommodationStatus.APPROVED) {
            "APPROVED 상태에서만 비활성화할 수 있습니다. 현재: $status"
        }
        status = AccommodationStatus.INACTIVE
    }

    fun updateInfo(name: String, description: String?) {
        this.name = name
        this.description = description
    }
}
