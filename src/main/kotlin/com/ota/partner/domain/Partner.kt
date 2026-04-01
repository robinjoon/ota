package com.ota.partner.domain

import com.ota.common.domain.BaseEntity
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.Table

@Entity
@Table(name = "partners")
class Partner(

    @Column(nullable = false)
    var businessName: String,

    @Column(nullable = false)
    var contactName: String,

    @Column(nullable = false, unique = true)
    var email: String,

    var phone: String? = null,

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    var status: PartnerStatus = PartnerStatus.ACTIVE,

) : BaseEntity() {

    fun deactivate() {
        require(status == PartnerStatus.ACTIVE) {
            "ACTIVE 상태에서만 비활성화할 수 있습니다. 현재: $status"
        }
        status = PartnerStatus.INACTIVE
    }
}

enum class PartnerStatus {
    ACTIVE,
    INACTIVE,
}
