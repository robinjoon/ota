# Booking 모듈 구현 가이드

이 문서는 `com.ota.booking` 패키지 하위의 모든 코드에 적용된다.

## 역할

고객의 숙소 예약 생명주기(생성 → 결제 대기 → 확정 → 완료/취소/만료)를 관리한다.

## 패키지 구조

```
booking/
├── controller/
│   └── BookingController.kt
├── service/
│   └── BookingService.kt
├── domain/
│   ├── Booking.kt
│   └── BookingStatus.kt
├── repository/
│   └── BookingRepository.kt
├── event/
│   ├── BookingConfirmedEvent.kt
│   └── BookingCancelledEvent.kt
└── listener/
    └── BookingEventListener.kt     # PaymentCompletedEvent 구독
```

## 예약 상태 흐름

```
PENDING ──confirm()──→ CONFIRMED ──cancel()──→ CANCELLED
   │                       │
   │                       └──complete()──→ COMPLETED
   │
   └──expire()──→ CANCELLED (결제 만료)
```

- 예약 생성 시 `PENDING` (결제 대기)
- 결제 완료 이벤트 수신 시 `CONFIRMED`
- 일정 시간 내 결제 미완료 시 자동 만료 → `CANCELLED` + 재고 복구

## Entity

```kotlin
@Entity
@Table(name = "bookings")
class Booking(
    val guestId: Long,
    val roomId: Long,
    val accommodationId: Long,
    val checkIn: LocalDate,
    val checkOut: LocalDate,
    val guestCount: Int,
    val totalPrice: BigDecimal,
    var status: BookingStatus = BookingStatus.PENDING,
    val bookingNumber: String,
) {
    fun confirm() {
        if (status != BookingStatus.PENDING) {
            throw InvalidStateException(message = "PENDING 상태에서만 확정할 수 있습니다. 현재: $status")
        }
        status = BookingStatus.CONFIRMED
    }

    fun cancel() {
        if (status != BookingStatus.CONFIRMED) {
            throw InvalidStateException(message = "CONFIRMED 상태에서만 취소할 수 있습니다. 현재: $status")
        }
        if (!checkIn.isAfter(LocalDate.now())) {
            throw InvalidStateException(message = "체크인 날짜 이전에만 취소할 수 있습니다.")
        }
        status = BookingStatus.CANCELLED
    }

    fun expire() {
        if (status != BookingStatus.PENDING) {
            throw InvalidStateException(message = "PENDING 상태에서만 만료할 수 있습니다. 현재: $status")
        }
        status = BookingStatus.CANCELLED
    }

    fun complete() {
        if (status != BookingStatus.CONFIRMED) {
            throw InvalidStateException(message = "CONFIRMED 상태에서만 완료할 수 있습니다. 현재: $status")
        }
        if (!checkIn.isBefore(LocalDate.now())) {
            throw InvalidStateException(message = "체크인 날짜가 경과해야 완료할 수 있습니다.")
        }
        status = BookingStatus.COMPLETED
    }
}
```

### 다른 모듈 참조 규칙

모두 **ID(Long)로만 참조**한다. JPA 연관 금지.

## 예약 생성 흐름

```kotlin
@Service
class BookingService(
    private val bookingRepository: BookingRepository,
    private val inventoryService: InventoryService,
    private val paymentService: PaymentService,
) {

    @Transactional
    fun createBooking(guestId: Long, command: CreateBookingCommand): Booking {
        // 1. 재고 선점 (비관적 락)
        inventoryService.decreaseStock(command.roomId, command.checkIn, command.checkOut)

        // 2. 예약 생성 (PENDING)
        val booking = Booking(
            guestId = guestId,
            roomId = command.roomId,
            accommodationId = command.accommodationId,
            checkIn = command.checkIn,
            checkOut = command.checkOut,
            guestCount = command.guestCount,
            totalPrice = totalPrice,
            bookingNumber = UUID.randomUUID().toString().substring(0, 8).uppercase(),
        )
        bookingRepository.save(booking)

        // 3. 결제 요청 생성 (PENDING)
        paymentService.createPayment(booking.id, booking.totalPrice)

        return booking
    }
}
```

### 핵심 규칙

| 규칙 | 이유 |
|------|------|
| 재고 차감은 예약 생성 시 (PENDING) | 결제 중 이중 판매 방지 (재고 선점) |
| 재고 차감은 `InventoryService.decreaseStock()` 호출 | Repository 직접 접근 시 비관적 락 누락 위험 |
| 상태 변경은 Entity 메서드로만 | `booking.confirm()` (O), `booking.status = CONFIRMED` (X) |

## 결제 완료 → 예약 확정 흐름

결제 모듈이 `PaymentCompletedEvent`를 발행하면, BookingEventListener가 구독하여 예약을 확정한다.

```kotlin
@Component
class BookingEventListener(
    private val bookingService: BookingService,
) {
    @TransactionalEventListener(phase = AFTER_COMMIT)
    fun onPaymentCompleted(event: PaymentCompletedEvent) {
        bookingService.confirmBooking(event.bookingId)
    }
}
```

```kotlin
// BookingService
@Transactional
fun confirmBooking(bookingId: Long) {
    val booking = findById(bookingId)
    booking.confirm()
    eventPublisher.publishEvent(
        BookingConfirmedEvent(booking.id, booking.roomId, booking.checkIn, booking.checkOut)
    )
}
```

## 예약 취소 흐름

```kotlin
@Transactional
fun cancelBooking(guestId: Long, bookingId: Long) {
    val booking = findById(bookingId)
    if (booking.guestId != guestId) {
        throw ForbiddenException(message = "자신의 예약만 취소할 수 있습니다.")
    }

    // 1. 상태 변경
    booking.cancel()

    // 2. 재고 복구
    inventoryService.restoreStock(booking.roomId, booking.checkIn, booking.checkOut)

    // 3. 이벤트 발행 → PaymentEventListener가 환불 처리
    eventPublisher.publishEvent(
        BookingCancelledEvent(booking.id, booking.roomId, booking.checkIn, booking.checkOut)
    )
}
```

## 미결제 예약 만료

`@Scheduled`로 PENDING 상태에서 일정 시간(30분) 경과한 예약을 자동 취소한다.

```kotlin
@Component
class BookingExpiryScheduler(
    private val bookingRepository: BookingRepository,
    private val inventoryService: InventoryService,
) {
    @Scheduled(fixedRate = 60_000) // 1분 간격
    @Transactional
    fun expirePendingBookings() {
        val cutoff = LocalDateTime.now().minusMinutes(30)
        val expired = bookingRepository.findByStatusAndCreatedAtBefore(BookingStatus.PENDING, cutoff)
        expired.forEach { booking ->
            booking.expire()
            inventoryService.restoreStock(booking.roomId, booking.checkIn, booking.checkOut)
        }
    }
}
```

## 이벤트

| 이벤트 | 발행 시점 | 페이로드 | 구독자 |
|--------|----------|---------|--------|
| `BookingConfirmedEvent` | 결제 완료 후 예약 확정 | bookingId, roomId, checkIn, checkOut | (향후 알림 서비스) |
| `BookingCancelledEvent` | 예약 취소 | bookingId, roomId, checkIn, checkOut | PaymentEventListener (환불) |

이벤트 구독은 `@TransactionalEventListener(phase = AFTER_COMMIT)` 사용.
상세 이벤트 설계는 [event.md](../architecture/event.md) 참조.
