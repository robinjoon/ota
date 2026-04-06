# Service 레이어 구현 가이드

이 문서는 `{module}/service/` 패키지 하위의 모든 코드에 적용된다.

## 역할

- 비즈니스 유스케이스 오케스트레이션
- 트랜잭션 경계 관리
- 도메인 이벤트 발행
- 다른 모듈과의 협력 조율

## 의존 규칙

**허용하는 import:**
- 같은 모듈의 `domain`, `repository` 패키지
- 다른 모듈의 `service` 패키지 (모듈 간 협력)
- Spring 어노테이션 (`@Service`, `@Transactional`)
- `ApplicationEventPublisher` (이벤트 발행)

**금지하는 import:**
- `..controller..` — 역방향 의존
- 다른 모듈의 `domain` 클래스 직접 사용 — ID로 조회하고 해당 모듈 Service를 통해 접근
- 다른 모듈의 `repository` 직접 사용 — 해당 모듈 Service를 통해 접근

**예외:**
- `search` 모듈의 Service는 다른 모듈의 Repository를 읽기 전용으로 직접 사용 가능 (읽기 전용 조합 모듈)

## Command DTO

Service의 입력은 `{Action}{Resource}Command` DTO로 받는다. Service 패키지에 위치하며, validation 어노테이션 없이 순수 데이터만 담는다. Controller의 Request DTO와 분리하여 역방향 의존(service → controller)을 방지한다.

```kotlin
// service 패키지에 위치
data class CreateAccommodationCommand(
    val name: String,
    val type: AccommodationType,
    val region: String,
    val address: String,
    val description: String?,
)
```

## Service 작성 패턴

```kotlin
@Service
class AccommodationService(
    private val accommodationRepository: AccommodationRepository,
) {

    @Transactional
    fun create(partnerId: Long, command: CreateAccommodationCommand): Accommodation {
        partnerService.verifyExists(partnerId)
        val accommodation = Accommodation(
            name = command.name,
            type = command.type,
            partnerId = partnerId,
            // ...
        )
        return accommodationRepository.save(accommodation)
    }

    @Transactional(readOnly = true)
    fun findById(id: Long): Accommodation {
        return accommodationRepository.findById(id)
            .orElseThrow { AccommodationNotFoundException(id) }
    }
}
```

### 핵심 원칙

1. **`@Transactional` 필수** — 쓰기는 `@Transactional`, 읽기는 `@Transactional(readOnly = true)`
2. **비즈니스 규칙 검증은 Entity에 위임** — Service는 오케스트레이션만, `if (status != ACTIVE)` 같은 검증을 Service에 두지 않는다
3. **이벤트 발행은 Service에서** — Entity에서 발행하지 않는다 (Entity는 Spring 의존 없음)
4. **예외는 `BusinessException` 하위 클래스를 사용한다** — 상세 규칙은 [예외 처리 가이드](exception.md) 참조

## 다른 모듈 협력 패턴

```kotlin
// O — 다른 모듈의 Service 호출
@Service
class BookingService(
    private val inventoryService: InventoryService,  // 다른 모듈 Service
) {
    @Transactional
    fun createBooking(request: CreateBookingRequest): Booking {
        inventoryService.decreaseStock(request.roomId, request.checkIn, request.checkOut)
        // ...
    }
}

// X — 다른 모듈의 Repository 직접 사용 (search, admin 제외)
@Service
class BookingService(
    private val roomInventoryRepository: RoomInventoryRepository,  // 금지!
)
```

## 이벤트 발행 패턴

이벤트는 **실제 비즈니스 후속 작업이 있는 경우에만** 발행한다. 구독자가 로깅뿐이라면 이벤트를 도입하지 않는다.

```kotlin
// 발행: 트랜잭션 내에서 발행, 구독자는 커밋 후 실행
@Transactional
fun cancelBooking(guestId: Long, bookingId: Long) {
    // ... 취소 로직 ...
    eventPublisher.publishEvent(
        BookingCancelledEvent(booking.id, booking.roomId, booking.checkIn, booking.checkOut)
    )
}

// 구독: @TransactionalEventListener — 트랜잭션 커밋 후 실행 (롤백 시 실행 안 됨)
@Component
class PaymentEventListener(private val paymentService: PaymentService) {
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    fun onBookingCancelled(event: BookingCancelledEvent) {
        paymentService.refund(event.bookingId)  // 실제 비즈니스 작업
    }
}
```

상세 이벤트 설계는 [event.md](../architecture/event.md) 참조.
