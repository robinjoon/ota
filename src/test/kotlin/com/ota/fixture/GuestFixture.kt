package com.ota.fixture

import com.ota.guest.domain.Guest

fun createGuest(
    name: String = "테스트 고객",
    email: String = "guest@test.com",
    phone: String? = "010-1234-5678",
) = Guest(
    name = name,
    email = email,
    phone = phone,
)
