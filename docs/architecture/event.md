# 이벤트 기반 아키텍처

## 1. 현재 수준

Spring ApplicationEvent를 활용한 **프로세스 내(in-process) 이벤트**를 사용한다.
메시지 브로커(Kafka 등)는 도입하지 않으나, 동일한 이벤트 모델을 유지하여 향후 전환이 용이하도록 설계한다.

---

## 2. 도메인 이벤트 목록

| 이벤트 | 발행 시점 | 발행 모듈 | 구독자 |
|--------|----------|----------|--------|
| `BookingCreatedEvent` | 예약 확정 | booking | 로깅, 통계 |
| `BookingCancelledEvent` | 예약 취소 | booking | 재고 복구, 로깅 |
| `AccommodationApprovedEvent` | 숙소 승인 | accommodation | 검색 캐시 갱신 |
| `InventoryUpdatedEvent` | 재고 변경 | inventory | 검색 캐시 무효화 |
| `RateUpdatedEvent` | 요금 변경 | rate | 검색 캐시 무효화 |

---

## 3. 구현 패턴

```kotlin
// 이벤트 정의
data class BookingCreatedEvent(
    val bookingId: Long,
    val roomId: Long,
    val checkIn: LocalDate,
    val checkOut: LocalDate
)

// 발행 (Service에서)
@Service
class BookingService(
    private val eventPublisher: ApplicationEventPublisher
) {
    @Transactional
    fun createBooking(request: CreateBookingRequest): Booking {
        // ... 예약 생성 로직 ...
        eventPublisher.publishEvent(BookingCreatedEvent(...))
        return booking
    }
}

// 구독 (다른 모듈에서)
@Component
class BookingEventListener {
    @TransactionalEventListener(phase = AFTER_COMMIT)
    fun onBookingCreated(event: BookingCreatedEvent) {
        log.info("예약 생성: bookingId=${event.bookingId}")
    }
}
```

### @TransactionalEventListener 사용 이유

`@EventListener` 대신 `@TransactionalEventListener(phase = AFTER_COMMIT)`을 사용한다.
트랜잭션이 커밋된 후에만 이벤트가 처리되므로, 롤백된 트랜잭션의 이벤트가 실행되는 문제를 방지한다.

---

## 4. 향후 확장

```
[현재: In-Process]
BookingService → ApplicationEventPublisher → BookingEventListener
                  (같은 JVM, 동기 또는 @Async)

[향후: 메시지 브로커]
BookingService → KafkaTemplate → [Kafka Topic] → BookingEventConsumer
                  (다른 서비스도 구독 가능)
```

전환 시 변경 범위:
- 이벤트 발행: `ApplicationEventPublisher` → `KafkaTemplate`
- 이벤트 구독: `@TransactionalEventListener` → `@KafkaListener`
- 이벤트 클래스 자체는 변경 없음
