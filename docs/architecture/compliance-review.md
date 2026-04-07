# 아키텍처 준수 검토 결과

> 검토일: 2026-04-07
> 범위: 전 모듈 레이어 규칙 + 모듈 간 의존성

---

## 1. 전체 요약

| 모듈 | 준수율 |
|------|:------:|
| common | 100% |
| search | 100% |
| accommodation | 100% |
| partner | 100% |
| guest | 100% |
| booking | 100% |
| inventory | 100% |
| room | 100% |
| rate | 100% |
| supplier | 100% |

**발견된 위반 5건 모두 수정 완료** (2026-04-07)

---

## 2. 수정 완료 항목

### 2.1 [Critical] BookingService — RoomRateRepository 직접 사용 제거

`RoomRateService.calculateTotalPrice()` 메서드를 추가하고, BookingService에서 Repository 대신 Service를 통해 요금을 조회하도록 변경.

- `rate/service/RoomRateService.kt` — `calculateTotalPrice()` 추가
- `booking/service/BookingService.kt` — `RoomRateRepository` → `RoomRateService` 교체

### 2.2 [Soft] Room Entity 직접 수신 — 3개 모듈

`RoomService.getAccommodationId(roomId)` 메서드를 추가하고, 호출 측에서 Room 엔티티 대신 ID만 사용하도록 변경.

- `room/service/RoomService.kt` — `getAccommodationId()` 추가
- `booking/service/BookingService.kt` — `roomService.findById()` → `roomService.getAccommodationId()` 교체
- `inventory/service/InventoryService.kt` — `verifyRoomOwnership()` 내 동일 교체
- `rate/service/RoomRateService.kt` — `verifyRoomOwnership()` 내 동일 교체

### 2.3 [Soft] Search 모듈 — Accommodation Enum 직접 import

`AccommodationType`, `AccommodationStatus` enum을 `com.ota.accommodation.domain` → `com.ota.common.domain`으로 이동. 전체 코드베이스의 import 일괄 교체.

- `common/domain/AccommodationType.kt` — 신규 생성
- `common/domain/AccommodationStatus.kt` — 신규 생성
- `accommodation/domain/AccommodationType.kt` — 삭제
- `accommodation/domain/AccommodationStatus.kt` — 삭제
- 12개 main 파일 + 4개 test 파일 import 교체

### 2.4 [경미] Inventory — 명시적 인덱스 추가

`RoomInventory` @Table에 `indexes = [Index(name = "idx_inventory_room_date", columnList = "room_id, date")]` 추가.

### 2.5 [경미] Guest — DuplicateException code 추가

`DuplicateException(message = ...)` → `DuplicateException("DUPLICATE_EMAIL", ...)` 변경하여 Partner와 일관성 확보.

---

## 3. 완벽 준수 확인 항목

### 3.1 Common 모듈
- BaseEntity: @MappedSuperclass, @CreatedDate/@LastModifiedDate, protected set ✓
- ApiResponse<T>: ok()/error() companion methods ✓
- BusinessException 계층: 7개 서브클래스 + GlobalExceptionHandler 매핑 ✓
- @EnableJpaAuditing on OtaApplication ✓
- RequestLoggingFilter, CacheConfig, OpenApiConfig ✓

### 3.2 ArchUnit 테스트 (4개 규칙)
- domain은 controller/service/repository에 의존하지 않는다 ✓
- controller는 repository에 직접 접근하지 않는다 ✓
- @Entity는 domain 패키지에만 존재 ✓
- @RestController는 controller 패키지에만 존재 ✓

### 3.3 전 모듈 공통 준수 사항
- 패키지 구조 `com.ota.{module}.{layer}` ✓
- 레이어 단방향 의존 (controller → service → domain ← repository) ✓
- Controller: try-catch 없음, ApiResponse 래퍼, @Valid 검증 ✓
- Service: @Transactional / @Transactional(readOnly = true) 적용 ✓
- Domain: BusinessException 서브클래스 사용 (require() 미사용) ✓
- Domain: 다른 모듈 엔티티 JPA 연관 없음, ID(Long) 참조 ✓
- Repository: 자기 모듈 domain만 import ✓

### 3.4 Search 모듈
- 자체 Entity 없음, 읽기 전용(@Transactional(readOnly=true)) ✓
- CompletableFuture 병렬 실행 + 3초 타임아웃 ✓
- 4테이블 JOIN 쿼리 (N+1 방지) ✓
- SearchSource.LOCAL/SUPPLIER 구분 ✓

### 3.5 Inventory 모듈
- @Lock(PESSIMISTIC_WRITE) + ORDER BY roomId, date (데드락 방지) ✓
- decrease()/increase()/changeTotalCount() Entity 메서드 ✓
- decreaseStock expectedDays 검증 ✓

---

## 4. Payment 모듈 반영 완료

Payment 모듈 구현 시 Booking 모듈에 함께 반영한 항목 (2026-04-07 완료):

| 항목 | 설명 | 상태 |
|------|------|:----:|
| BookingStatus.PENDING 추가 | 결제 대기 상태 | ✅ |
| 기본 상태값 PENDING으로 변경 | CONFIRMED 초기화 → PENDING | ✅ |
| confirm(), expire() 메서드 추가 | PENDING→CONFIRMED, PENDING→CANCELLED | ✅ |
| event/, listener/ 패키지 생성 | BookingConfirmedEvent, BookingCancelledEvent | ✅ |
| BookingEventListener | PaymentCompletedEvent 구독 → 예약 확정 | ✅ |
| BookingCancelledEvent 발행 | cancelBooking()에서 이벤트 발행 → 환불 트리거 | ✅ |
| BookingExpiryScheduler | PENDING 30분 초과 자동 만료 + 재고 복구 | ✅ |
| PaymentService 의존성 추가 | 예약 생성 시 결제 요청 생성 | ✅ |
