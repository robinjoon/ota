package com.ota.fixture

import com.ota.accommodation.domain.Accommodation
import com.ota.accommodation.domain.AccommodationStatus
import com.ota.accommodation.domain.AccommodationType

fun createAccommodation(
    name: String = "테스트 숙소",
    type: AccommodationType = AccommodationType.HOTEL,
    region: String = "서울",
    address: String = "강남구 테헤란로 1",
    description: String? = "테스트 숙소입니다",
    partnerId: Long = 1L,
    status: AccommodationStatus = AccommodationStatus.PENDING,
) = Accommodation(
    name = name,
    type = type,
    region = region,
    address = address,
    description = description,
    partnerId = partnerId,
    status = status,
)
