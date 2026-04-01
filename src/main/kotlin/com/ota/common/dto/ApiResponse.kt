package com.ota.common.dto

data class ApiResponse<T>(
    val success: Boolean,
    val data: T?,
    val error: ErrorDetail?,
) {
    companion object {
        fun <T> ok(data: T) = ApiResponse(success = true, data = data, error = null)
        fun error(code: String, message: String) =
            ApiResponse<Nothing>(success = false, data = null, error = ErrorDetail(code, message))
    }
}

data class ErrorDetail(
    val code: String,
    val message: String,
)
