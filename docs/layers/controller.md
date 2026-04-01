# Controller 레이어 구현 가이드

이 문서는 `{module}/controller/` 패키지 하위의 모든 코드에 적용된다.

## 역할

- HTTP 요청 수신, 응답 반환
- Request DTO → Service 호출 파라미터 변환
- Entity/결과 → Response DTO 변환
- `ApiResponse` 래퍼로 응답 통일

## 의존 규칙

**허용하는 import:**
- 같은 모듈의 `service` 패키지
- `common.dto.ApiResponse` — 응답 래퍼
- Spring Web 어노테이션 (`@RestController`, `@GetMapping` 등)

**금지하는 import:**
- `..repository..` — Controller에서 Repository 직접 접근 금지
- 다른 모듈의 어떤 패키지든 — Controller는 자기 모듈의 Service만 호출

## 응답 형식

모든 API는 `ApiResponse<T>` 래퍼를 사용한다.

```kotlin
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
```

## Controller 작성 패턴

```kotlin
@RestController
@RequestMapping("/api/extranet/accommodations")
class ExtranetAccommodationController(
    private val accommodationService: AccommodationService,
) {

    @PostMapping
    fun create(
        @RequestHeader("X-User-Id") partnerId: Long,
        @RequestBody @Valid request: CreateAccommodationRequest,
    ): ResponseEntity<ApiResponse<AccommodationResponse>> {
        val accommodation = accommodationService.create(partnerId, request)
        return ResponseEntity
            .status(HttpStatus.CREATED)
            .body(ApiResponse.ok(AccommodationResponse.from(accommodation)))
    }

    @GetMapping("/{id}")
    fun findById(
        @PathVariable id: Long,
    ): ResponseEntity<ApiResponse<AccommodationResponse>> {
        val accommodation = accommodationService.findById(id)
        return ResponseEntity.ok(ApiResponse.ok(AccommodationResponse.from(accommodation)))
    }
}
```

### 핵심 원칙

1. **Entity를 직접 반환하지 않는다** — Response DTO로 변환. `AccommodationResponse.from(entity)` 패턴 사용
2. **에러 처리는 Controller에서 하지 않는다** — try-catch 금지. `GlobalExceptionHandler`가 처리
3. **유효성 검증은 `@Valid`로** — Request DTO에 `@NotBlank`, `@Positive` 등 JSR-303 어노테이션 사용
4. **인증 정보는 헤더에서** — `@RequestHeader("X-User-Id")`, `@RequestHeader("X-User-Role")`

## Request/Response DTO 패턴

```kotlin
// Request — 네이밍: {Action}{Resource}Request
data class CreateAccommodationRequest(
    @field:NotBlank
    val name: String,

    @field:NotNull
    val type: AccommodationType,

    val description: String?,
    val address: String?,
)

// Response — 네이밍: {Resource}Response, from() 팩토리 메서드
data class AccommodationResponse(
    val id: Long,
    val name: String,
    val type: AccommodationType,
    val status: AccommodationStatus,
    val description: String?,
    val createdAt: LocalDateTime,
) {
    companion object {
        fun from(entity: Accommodation) = AccommodationResponse(
            id = entity.id,
            name = entity.name,
            type = entity.type,
            status = entity.status,
            description = entity.description,
            createdAt = entity.createdAt,
        )
    }
}
```

## URL 구조

```
/api/extranet/**              → 파트너용 (Role: PARTNER)
/api/accommodations/**        → 고객용 검색/조회
/api/bookings/**              → 고객용 예약
/api/admin/**                 → 관리자용 (Role: ADMIN)
```

## 페이징 응답

```kotlin
@GetMapping("/search")
fun search(
    @Valid request: SearchRequest,
    pageable: Pageable,
): ResponseEntity<ApiResponse<Page<SearchResultResponse>>> {
    val results = searchService.search(request, pageable)
    return ResponseEntity.ok(ApiResponse.ok(results))
}
```

Spring `Pageable`을 그대로 사용한다. 클라이언트는 `page`, `size`, `sort` 파라미터로 제어.

## 에러 코드

| 코드 | HTTP Status | 의미 |
|------|-------------|------|
| `INVALID_REQUEST` | 400 | 요청 파라미터 유효성 오류 |
| `UNAUTHORIZED` | 401 | 인증 필요 |
| `FORBIDDEN` | 403 | 권한 없음 |
| `NOT_FOUND` | 404 | 리소스 없음 |
| `INVENTORY_NOT_AVAILABLE` | 409 | 재고 부족 |
| `BOOKING_ALREADY_CANCELLED` | 409 | 이미 취소된 예약 |
| `SUPPLIER_ERROR` | 502 | 외부 공급사 연동 오류 |
| `INTERNAL_ERROR` | 500 | 서버 내부 오류 |
