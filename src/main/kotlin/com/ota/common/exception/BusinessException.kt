package com.ota.common.exception

import org.springframework.http.HttpStatus

open class BusinessException(
    val code: String,
    override val message: String,
    val status: HttpStatus,
) : RuntimeException(message)

class NotFoundException(
    code: String = "NOT_FOUND",
    message: String = "요청한 리소스를 찾을 수 없습니다.",
) : BusinessException(code, message, HttpStatus.NOT_FOUND)

class InventoryNotAvailableException(
    code: String = "INVENTORY_NOT_AVAILABLE",
    message: String = "재고가 부족합니다.",
) : BusinessException(code, message, HttpStatus.CONFLICT)

class BookingAlreadyCancelledException(
    code: String = "BOOKING_ALREADY_CANCELLED",
    message: String = "이미 취소된 예약입니다.",
) : BusinessException(code, message, HttpStatus.CONFLICT)
