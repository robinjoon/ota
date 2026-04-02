# Booking 모듈 구현 가이드

이 문서는 `com.ota.booking` 패키지 하위의 모든 코드에 적용된다.

## 역할

고객의 숙소 예약 생명주기(생성 → 확정 → 완료/취소)를 관리한다.

## 패키지 구조 (표준 레이어)

```
booking/
├── controller/
│   └── BookingController.kt
├── service/
│   └── BookingService.kt
├── domain/
│   ├── Booking.kt
│   └── BookingStatus.kt
└── repository/
    └── BookingRepository.kt
```

## Entity

```kotlin
@Entity
@Table(name = "bookings")
class Booking(
    // ...
    val guestId: Long,           // Guest ID 참조 (Entity 참조 아님)
    val roomId: Long,            // Room ID 참조
    val accommodationId: Long,   // Accommodation ID 참조
    val checkIn: LocalDate,
    val checkOut: LocalDate,
    val guestCount: Int,
    val totalPrice: BigDecimal,
    var status: BookingStatus = BookingStatus.CONFIRMED,
    val bookingNumber: String,   // 예약번호 (UUID 기반)
) {
    fun cancel() {
        require(status == BookingStatus.CONFIRMED) {
            "CONFIRMED 상태에서만 취소할 수 있습니다. 현재: $status"
        }
        require(checkIn.isAfter(LocalDate.now())) {
            "체크인 날짜 이전에만 취소할 수 있습니다."
        }
        status = BookingStatus.CANCELLED
    }

    fun complete() {
        require(status == BookingStatus.CONFIRMED) {
            "CONFIRMED 상태에서만 완료할 수 있습니다. 현재: $status"
        }
        require(checkIn.isBefore(LocalDate.now())) {
            "체크인 날짜가 경과해야 완료할 수 있습니다."
        }
        status = BookingStatus.COMPLETED
    }
}
```

### 다른 모듈 참조 규칙

모두 **ID(Long)로만 참조**한다. JPA 연관 금지.

```kotlin
// O
val roomId: Long
val guestId: Long
val accommodationId: Long

// X — 금지
@ManyToOne val room: Room
@ManyToOne val guest: Guest
```

## 예약 생성 흐름

```kotlin
@Service
class BookingService(
    private val bookingRepository: BookingRepository,
    private val inventoryService: InventoryService,      // 다른 모듈 Service
    private val eventPublisher: ApplicationEventPublisher,
) {

    @Transactional
    fun createBooking(guestId: Long, request: CreateBookingRequest): Booking {
        // 1. 재고 차감 (InventoryService 위임 — Repository 직접 접근 금지)
        inventoryService.decreaseStock(request.roomId, request.checkIn, request.checkOut)

        // 2. 예약 생성
        val booking = Booking(
            guestId = guestId,
            roomId = request.roomId,
            accommodationId = request.accommodationId,
            checkIn = request.checkIn,
            checkOut = request.checkOut,
            guestCount = request.guestCount,
            totalPrice = request.totalPrice,
            bookingNumber = UUID.randomUUID().toString().substring(0, 8).uppercase(),
        )
        bookingRepository.save(booking)

        // 3. 이벤트 발행 (필수)
        eventPublisher.publishEvent(
            BookingCreatedEvent(booking.id, booking.roomId, booking.checkIn, booking.checkOut)
        )

        return booking
    }
}
```

### 핵심 규칙

| 규칙 | 이유 |
|------|------|
| 재고 차감은 `InventoryService.decreaseStock()` 호출 | Repository 직접 접근 시 비관적 락 누락 위험 |
| 예약 생성 시 `BookingCreatedEvent` 발행 필수 | 로깅, 통계, 향후 알림 연동 |
| 예약 취소 시 `BookingCancelledEvent` 발행 필수 | 재고 복구 트리거 |
| 상태 변경은 Entity 메서드로만 | `booking.cancel()` (O), `booking.status = CANCELLED` (X) |

## 예약 취소 흐름

```kotlin
@Transactional
fun cancelBooking(guestId: Long, bookingId: Long) {
    val booking = bookingRepository.findById(bookingId)
        .orElseThrow { BookingNotFoundException(bookingId) }

    // 소유권 검증
    require(booking.guestId == guestId) { "자신의 예약만 취소할 수 있습니다." }

    // 1. 상태 변경 (Entity 메서드 — 비즈니스 규칙 검증 포함)
    booking.cancel()

    // 2. 재고 복구
    inventoryService.restoreStock(booking.roomId, booking.checkIn, booking.checkOut)

    // 3. 이벤트 발행 (필수)
    eventPublisher.publishEvent(
        BookingCancelledEvent(booking.id, booking.roomId, booking.checkIn, booking.checkOut)
    )
}
```

## 예약 상태 흐름

```
CONFIRMED ──cancel()──→ CANCELLED
CONFIRMED ──complete()──→ COMPLETED
```

- `PENDING` 상태는 현재 사용하지 않는다 (결제 시스템 미구현)
- 예약 생성 시 바로 `CONFIRMED`
- 체크인 날짜 경과 후 배치로 `COMPLETED` 처리 (또는 수동)

## 이벤트

| 이벤트 | 발행 시점 | 페이로드 |
|--------|----------|---------|
| `BookingCreatedEvent` | 예약 생성 | bookingId, roomId, checkIn, checkOut |
| `BookingCancelledEvent` | 예약 취소 | bookingId, roomId, checkIn, checkOut |

이벤트 구독은 `@TransactionalEventListener(phase = AFTER_COMMIT)` 사용.
