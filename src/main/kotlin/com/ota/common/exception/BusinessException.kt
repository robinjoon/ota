package com.ota.common.exception

open class BusinessException(
    val code: String,
    override val message: String,
) : RuntimeException(message)

class NotFoundException(
    code: String = "NOT_FOUND",
    message: String = "요청한 리소스를 찾을 수 없습니다.",
) : BusinessException(code, message)

class ForbiddenException(
    code: String = "FORBIDDEN",
    message: String = "접근 권한이 없습니다.",
) : BusinessException(code, message)

class DuplicateException(
    code: String = "DUPLICATE",
    message: String = "이미 존재하는 리소스입니다.",
) : BusinessException(code, message)

class InventoryNotAvailableException(
    code: String = "INVENTORY_NOT_AVAILABLE",
    message: String = "재고가 부족합니다.",
) : BusinessException(code, message)

class BookingAlreadyCancelledException(
    code: String = "BOOKING_ALREADY_CANCELLED",
    message: String = "이미 취소된 예약입니다.",
) : BusinessException(code, message)

class InvalidStateException(
    code: String = "INVALID_STATE",
    message: String = "현재 상태에서 수행할 수 없는 작업입니다.",
) : BusinessException(code, message)

class InvalidArgumentException(
    code: String = "INVALID_ARGUMENT",
    message: String = "잘못된 입력값입니다.",
) : BusinessException(code, message)
