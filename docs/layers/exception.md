# 예외 처리 가이드

## 원칙

- 의도적으로 던지는 모든 예외는 `BusinessException`의 하위 클래스여야 한다
- 예외 클래스에 HTTP 상태코드를 넣지 않는다 (순수 `code` + `message`만 보유)
- 예외 타입 → HTTP 상태코드 매핑은 `GlobalExceptionHandler`에서 수행한다
- `require()`나 `IllegalArgumentException`을 의도적으로 사용하지 않는다
- Controller에서 try-catch를 하지 않는다. 모든 에러는 `GlobalExceptionHandler`가 처리한다

## 예외 계층

```
BusinessException(code, message)
├── NotFoundException                     # 리소스 없음
├── ForbiddenException                    # 접근 권한 없음
├── DuplicateException                    # 리소스 중복
├── InvalidStateException                 # 상태 전이 실패
├── InvalidArgumentException              # 입력값 검증 실패
├── InventoryNotAvailableException        # 재고 부족
└── BookingAlreadyCancelledException      # 이미 취소된 예약
```

## 예외 → HTTP 상태코드 매핑 (GlobalExceptionHandler)

| 예외 클래스 | HTTP Status | 기본 코드 |
|-----------|-------------|----------|
| `NotFoundException` | 404 | `NOT_FOUND` |
| `ForbiddenException` | 403 | `FORBIDDEN` |
| `DuplicateException` | 409 | `DUPLICATE` |
| `InvalidStateException` | 400 | `INVALID_STATE` |
| `InvalidArgumentException` | 400 | `INVALID_ARGUMENT` |
| `InventoryNotAvailableException` | 409 | `INVENTORY_NOT_AVAILABLE` |
| `BookingAlreadyCancelledException` | 409 | `BOOKING_ALREADY_CANCELLED` |
| `BusinessException` (기타) | 400 | 개별 code |
| `MethodArgumentNotValidException` | 400 | `INVALID_REQUEST` |
| `Exception` (미처리) | 500 | `INTERNAL_ERROR` |

## 레이어별 사용 규칙

### Domain (Entity)

Entity에서 비즈니스 규칙 위반 시 `BusinessException` 하위 클래스를 직접 던진다.

```kotlin
fun deactivate() {
    if (status != AccommodationStatus.ACTIVE) {
        throw InvalidStateException(message = "ACTIVE 상태에서만 비활성화할 수 있습니다. 현재: $status")
    }
    status = AccommodationStatus.INACTIVE
}

// init 블록에서도 동일
init {
    if (guestCount < 1) throw InvalidArgumentException(message = "투숙 인원은 1 이상이어야 합니다.")
}
```

### Service

Service에서 비즈니스 로직 검증 시 적절한 예외를 던진다. 상태 검증은 Entity에 위임하고, Service는 조회 실패, 권한 검증, 중복 검증 등을 담당한다.

```kotlin
fun findById(id: Long): Accommodation {
    return accommodationRepository.findById(id)
        .orElseThrow { NotFoundException("ACCOMMODATION_NOT_FOUND", "숙소를 찾을 수 없습니다. id=$id") }
}

fun create(command: CreatePartnerCommand): Partner {
    if (partnerRepository.existsByEmail(command.email)) {
        throw DuplicateException("DUPLICATE_EMAIL", "이미 등록된 이메일입니다: ${command.email}")
    }
    // ...
}

private fun verifyOwnership(accommodation: Accommodation, partnerId: Long) {
    if (accommodation.partnerId != partnerId) {
        throw ForbiddenException(message = "자신의 숙소만 접근할 수 있습니다.")
    }
}
```

### Controller

Controller에서 try-catch를 하지 않는다. 예외가 발생하면 `GlobalExceptionHandler`가 `ApiResponse.error(code, message)`로 변환한다.

```json
{
  "success": false,
  "data": null,
  "error": {
    "code": "INVENTORY_NOT_AVAILABLE",
    "message": "재고가 없습니다. roomId=1, date=2026-04-10"
  }
}
```
