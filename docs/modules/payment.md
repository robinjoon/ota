# Payment 모듈 구현 가이드

이 문서는 `com.ota.payment` 패키지 하위의 모든 코드에 적용된다.

## 역할

예약에 대한 결제 생명주기(생성 → 완료/환불)를 관리한다.
실제 PG(Payment Gateway) 연동은 하지 않으며, Mock 구현으로 결제 흐름을 검증한다.

## 패키지 구조

```
payment/
├── controller/
│   └── PaymentController.kt       # 결제 완료 콜백 API
├── service/
│   └── PaymentService.kt
├── domain/
│   ├── Payment.kt
│   └── PaymentStatus.kt           # PENDING | COMPLETED | CANCELLED | REFUNDED
├── repository/
│   └── PaymentRepository.kt
├── event/
│   └── PaymentCompletedEvent.kt
└── listener/
    └── PaymentEventListener.kt    # BookingCancelledEvent 구독 → 환불
```

## Entity

```kotlin
@Entity
@Table(name = "payments")
class Payment(
    val bookingId: Long,
    val amount: BigDecimal,
    var status: PaymentStatus = PaymentStatus.PENDING,
) {
    @Version
    var version: Long = 0

    fun complete() { /* PENDING → COMPLETED */ }
    fun cancel()   { /* PENDING → CANCELLED */ }
    fun refund()   { /* COMPLETED → REFUNDED */ }
}
```

`@Version` 낙관적 락으로 결제 완료와 결제 취소(만료)의 동시 실행을 방지한다.

## 결제 상태 흐름

```
PENDING ──complete()──→ COMPLETED ──refund()──→ REFUNDED
   │
   └──cancel()──→ CANCELLED (예약 만료 시)
```

## 결제 완료 API (Mock)

실제 PG 콜백을 대신하는 API. 호출하면 결제가 완료되고 `PaymentCompletedEvent`를 발행한다.

```kotlin
// POST /api/payments/{bookingId}/complete
@Transactional
fun completePayment(bookingId: Long) {
    val payment = paymentRepository.findByBookingId(bookingId)
        ?: throw NotFoundException("PAYMENT_NOT_FOUND", "결제 정보를 찾을 수 없습니다.")
    payment.complete()
    eventPublisher.publishEvent(PaymentCompletedEvent(payment.id, payment.bookingId))
}
```

## 결제 취소 (만료)

예약 만료 시 `BookingExpiryScheduler`가 `paymentService.cancelPayment(bookingId)`를 호출한다.
CANCELLED 상태의 결제는 `complete()` 호출 시 예외가 발생하므로, 만료 후 늦게 들어온 PG 콜백을 차단한다.

## 환불 처리 (이벤트 구독)

`BookingCancelledEvent`를 구독하여 자동으로 환불 처리한다.

```kotlin
@Component
class PaymentEventListener(
    private val paymentService: PaymentService,
) {
    @TransactionalEventListener(phase = AFTER_COMMIT)
    @Transactional(propagation = REQUIRES_NEW)
    fun onBookingCancelled(event: BookingCancelledEvent) {
        paymentService.refund(event.bookingId)
    }
}
```

## 다른 모듈과의 관계

| 방향 | 연결 | 방식 |
|------|------|------|
| Booking → Payment | 예약 생성 시 결제 요청 생성 | 동기 호출 (`paymentService.createPayment()`) |
| Booking → Payment | 예약 만료 시 결제 취소 | 동기 호출 (`paymentService.cancelPayment()`) |
| Payment → Booking | 결제 완료 시 예약 확정 | 이벤트 (`PaymentCompletedEvent`) |
| Booking → Payment | 예약 취소 시 환불 | 이벤트 (`BookingCancelledEvent`) |

동기 호출은 트랜잭션 내 필수 작업(결제 생성, 결제 취소)에만 사용하고, 모듈 간 후속 처리(확정, 환불)는 이벤트로 느슨하게 연결한다.
