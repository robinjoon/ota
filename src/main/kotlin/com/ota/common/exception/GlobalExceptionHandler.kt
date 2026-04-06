package com.ota.common.exception

import com.ota.common.dto.ApiResponse
import org.slf4j.LoggerFactory
import org.springframework.dao.OptimisticLockingFailureException
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.MethodArgumentNotValidException
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice

@RestControllerAdvice
class GlobalExceptionHandler {

    private val log = LoggerFactory.getLogger(javaClass)

    @ExceptionHandler(NotFoundException::class)
    fun handleNotFoundException(ex: NotFoundException): ResponseEntity<ApiResponse<Nothing>> {
        log.warn("NotFoundException: code={}, message={}", ex.code, ex.message)
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiResponse.error(ex.code, ex.message))
    }

    @ExceptionHandler(ForbiddenException::class)
    fun handleForbiddenException(ex: ForbiddenException): ResponseEntity<ApiResponse<Nothing>> {
        log.warn("ForbiddenException: code={}, message={}", ex.code, ex.message)
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(ApiResponse.error(ex.code, ex.message))
    }

    @ExceptionHandler(DuplicateException::class)
    fun handleDuplicateException(ex: DuplicateException): ResponseEntity<ApiResponse<Nothing>> {
        log.warn("DuplicateException: code={}, message={}", ex.code, ex.message)
        return ResponseEntity.status(HttpStatus.CONFLICT).body(ApiResponse.error(ex.code, ex.message))
    }

    @ExceptionHandler(InventoryNotAvailableException::class)
    fun handleInventoryNotAvailableException(ex: InventoryNotAvailableException): ResponseEntity<ApiResponse<Nothing>> {
        log.warn("InventoryNotAvailableException: code={}, message={}", ex.code, ex.message)
        return ResponseEntity.status(HttpStatus.CONFLICT).body(ApiResponse.error(ex.code, ex.message))
    }

    @ExceptionHandler(BookingAlreadyCancelledException::class)
    fun handleBookingAlreadyCancelledException(ex: BookingAlreadyCancelledException): ResponseEntity<ApiResponse<Nothing>> {
        log.warn("BookingAlreadyCancelledException: code={}, message={}", ex.code, ex.message)
        return ResponseEntity.status(HttpStatus.CONFLICT).body(ApiResponse.error(ex.code, ex.message))
    }

    @ExceptionHandler(OptimisticLockingFailureException::class)
    fun handleOptimisticLockingFailure(ex: OptimisticLockingFailureException): ResponseEntity<ApiResponse<Nothing>> {
        log.warn("OptimisticLockingFailureException: {}", ex.message)
        return ResponseEntity.status(HttpStatus.CONFLICT).body(ApiResponse.error("CONFLICT", "다른 요청과 충돌했습니다. 다시 시도해 주세요."))
    }

    @ExceptionHandler(BusinessException::class)
    fun handleBusinessException(ex: BusinessException): ResponseEntity<ApiResponse<Nothing>> {
        log.warn("BusinessException: code={}, message={}", ex.code, ex.message)
        return ResponseEntity.badRequest().body(ApiResponse.error(ex.code, ex.message))
    }

    @ExceptionHandler(MethodArgumentNotValidException::class)
    fun handleValidationException(ex: MethodArgumentNotValidException): ResponseEntity<ApiResponse<Nothing>> {
        val message = ex.bindingResult.fieldErrors
            .joinToString(", ") { "${it.field}: ${it.defaultMessage}" }
        log.warn("Validation failed: {}", message)
        return ResponseEntity.badRequest().body(ApiResponse.error("INVALID_REQUEST", message))
    }

    @ExceptionHandler(Exception::class)
    fun handleException(ex: Exception): ResponseEntity<ApiResponse<Nothing>> {
        log.error("Unhandled exception", ex)
        return ResponseEntity.internalServerError().body(ApiResponse.error("INTERNAL_ERROR", "서버 내부 오류가 발생했습니다."))
    }
}
