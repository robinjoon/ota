# 이벤트 기반 아키텍처

## 1. 설계 원칙

Spring ApplicationEvent를 활용한 **프로세스 내(in-process) 이벤트**를 사용한다.
이벤트는 **실제 비즈니스 후속 작업이 있는 경우에만** 도입한다. 구독자가 로깅뿐인 이벤트는 도입하지 않는다.

### 이벤트 도입 기준

| 기준 | 예시 |
|------|------|
| **도입** | 구독자가 상태 변경, 환불 등 실제 비즈니스 로직을 수행 |
| **미도입** | 구독자가 로깅만 수행 (RequestLoggingFilter로 충분) |
| **미도입** | `@CacheEvict`로 이미 처리되는 캐시 무효화 |

---

## 2. 도메인 이벤트 목록

| 이벤트 | 발행 시점 | 발행 모듈 | 구독자 | 구독자가 하는 일 |
|--------|----------|----------|--------|----------------|
| `PaymentCompletedEvent` | 결제 완료 콜백 수신 | payment | BookingEventListener | 예약 확정 (PENDING → CONFIRMED) |
| `BookingConfirmedEvent` | 예약 확정 | booking | (향후 알림 서비스) | 예약 확정 알림 |
| `BookingCancelledEvent` | 예약 취소 | booking | PaymentEventListener | 환불 처리 |

---

## 3. 예약-결제 이벤트 흐름

```
[정상 흐름]
고객 예약 요청
  → BookingService: 재고 선점 + Booking(PENDING) + Payment(PENDING) 생성
  → 고객에게 결제 정보 응답

결제 완료 (외부 PG 콜백)
  → PaymentService: Payment 상태 갱신 → PaymentCompletedEvent 발행
  → BookingEventListener: booking.confirm() → BookingConfirmedEvent 발행

[만료 흐름]
일정 시간 내 결제 미완료
  → @Scheduled BookingExpiryScheduler: PENDING + 생성 후 30분 경과 감지
  → booking.expire() + paymentService.cancelPayment() + 재고 복구
  → 이후 PG 콜백이 오면 Payment가 CANCELLED이므로 complete() 실패 → 이벤트 미발행

[동시성 보호]
만료 스케줄러와 PG 콜백이 같은 Payment를 동시에 처리하는 경쟁 상태를 방지하기 위해
Payment 엔티티에 @Version 낙관적 락을 적용한다. 나중에 커밋하는 쪽이 OptimisticLockException으로 실패한다.

[취소 흐름]
고객 예약 취소 (CONFIRMED 상태)
  → BookingService: booking.cancel() + 재고 복구 → BookingCancelledEvent 발행
  → PaymentEventListener: 환불 처리
```

---

## 4. 구현 패턴

```kotlin
// 이벤트 정의
data class PaymentCompletedEvent(
    val paymentId: Long,
    val bookingId: Long,
)

data class BookingConfirmedEvent(
    val bookingId: Long,
    val roomId: Long,
    val checkIn: LocalDate,
    val checkOut: LocalDate,
)

data class BookingCancelledEvent(
    val bookingId: Long,
    val roomId: Long,
    val checkIn: LocalDate,
    val checkOut: LocalDate,
)
```

```kotlin
// 발행 (PaymentService)
@Transactional
fun completePayment(bookingId: Long) {
    val payment = findByBookingId(bookingId)
    payment.complete()
    eventPublisher.publishEvent(PaymentCompletedEvent(payment.id, payment.bookingId))
}

// 구독 (BookingEventListener) — 결제 완료 → 예약 확정
@Component
class BookingEventListener(
    private val bookingService: BookingService,
) {
    @TransactionalEventListener(phase = AFTER_COMMIT)
    fun onPaymentCompleted(event: PaymentCompletedEvent) {
        bookingService.confirmBooking(event.bookingId)
    }
}

// 구독 (PaymentEventListener) — 예약 취소 → 환불
@Component
class PaymentEventListener(
    private val paymentService: PaymentService,
) {
    @TransactionalEventListener(phase = AFTER_COMMIT)
    fun onBookingCancelled(event: BookingCancelledEvent) {
        paymentService.refund(event.bookingId)
    }
}
```

### @TransactionalEventListener 사용 이유

`@EventListener` 대신 `@TransactionalEventListener(phase = AFTER_COMMIT)`을 사용한다.
트랜잭션이 커밋된 후에만 이벤트가 처리되므로, 롤백된 트랜잭션의 이벤트가 실행되는 문제를 방지한다.

---

## 5. 재고 선점과 결제의 관계

예약 생성 시점에 재고를 **선점(차감)**한다. 결제 완료 후 차감하면 결제 중 다른 고객이 동일 객실을 예약할 수 있어 초과 판매 위험이 있다.

```
재고 차감 시점: 예약 생성 (PENDING)  ← 선택
재고 복구 시점: 결제 만료 또는 예약 취소
```

| 대안 | 장점 | 단점 | 판단 |
|------|------|------|------|
| **예약 시 선점** | 결제 중 이중 판매 방지 | 미결제 시 재고 점유 (만료로 해결) | **선택** |
| 결제 후 차감 | 재고 점유 없음 | 동시 결제 시 초과 판매 위험 | 기각 |

---

## 6. 현재 한계와 개선 방향

### 리스너 실패 시 데이터 불일치

현재 `@TransactionalEventListener(AFTER_COMMIT)` + `Propagation.REQUIRES_NEW` 조합을 사용한다.
이는 원본 트랜잭션이 커밋된 후 리스너가 별도 트랜잭션에서 실행되므로, **리스너가 실패해도 원본 트랜잭션은 롤백되지 않는다.**

예를 들어 `PaymentCompletedEvent` 리스너에서 `confirmBooking()`이 실패하면, 결제는 COMPLETED인데 예약은 PENDING으로 남는 불일치가 발생할 수 있다.

현재 모놀리스 환경에서 이 시나리오가 발생할 확률은 매우 낮다 (같은 DB, 같은 JVM). 그러나 메시지 브로커 전환 시에는 네트워크 장애 등으로 발생 가능성이 높아진다.

**개선 방향:**

| 방안 | 설명 | 적용 시점 |
|------|------|----------|
| Spring Retry | 리스너에 `@Retryable`을 적용하여 일시적 실패 시 재시도 | 단기 |
| Transactional Outbox | 이벤트를 outbox 테이블에 저장 후 별도 폴러가 발행. 발행 보장 | 메시지 브로커 전환 시 |
| Dead Letter 처리 | 재시도 초과 시 실패 이벤트를 별도 테이블에 기록, 운영자 알림 | 메시지 브로커 전환 시 |

---

## 7. 향후 확장: 메시지 브로커 전환

```
[현재: In-Process]
PaymentService → ApplicationEventPublisher → BookingEventListener
                  (같은 JVM)

[향후: 메시지 브로커]
PaymentService → KafkaTemplate → [Kafka Topic] → BookingEventConsumer
                  (다른 서비스도 구독 가능)
```

전환 시 변경 범위:
- 이벤트 발행: `ApplicationEventPublisher` → `KafkaTemplate`
- 이벤트 구독: `@TransactionalEventListener` → `@KafkaListener`
- 이벤트 클래스 자체는 변경 없음
- Transactional Outbox 패턴 도입으로 발행 보장 추가
