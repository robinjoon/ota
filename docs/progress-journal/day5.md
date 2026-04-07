# Day 5 — 설계 재검토 + 결제 모듈 도입 + 이벤트 아키텍처 재설계 + 아키텍처 준수 검토

## 수행 내용

- 요구사항 원문 대비 현재 구현 상태 전수 점검 (필수 6/6 완료 확인)
- 이벤트 아키텍처 타당성 재검토: 기존 설계의 이벤트가 "이벤트를 위한 이벤트"임을 식별하고 폐기
- 결제(Payment) 모듈 설계 도입: 예약 → 결제 대기(PENDING) → 결제 완료 → 확정(CONFIRMED) 흐름
- 이벤트 아키텍처를 결제 흐름 기반으로 재설계: 실제 비즈니스 후속 작업이 있는 이벤트만 도입
- 기각 항목(Admin, 인증/인가) 관련 설계 문서 제거: 설계-코드 일치 원칙 적용
- 모듈 의존 다이어그램 코드 대비 검증 및 수정
- 아키텍처 준수 검토(compliance-review) 수행 및 위반 5건 수정

## 의사결정

### 기존 이벤트 설계를 폐기한 이유

기존 event.md에는 5개 이벤트가 정의되어 있었다:
- `BookingCreatedEvent` → 구독자: 로깅, 통계
- `BookingCancelledEvent` → 구독자: 재고 복구, 로깅
- `AccommodationApprovedEvent` → 구독자: 검색 캐시 갱신
- `InventoryUpdatedEvent` → 구독자: 검색 캐시 무효화
- `RateUpdatedEvent` → 구독자: 검색 캐시 무효화

검토 결과 모두 실제 구독자가 없거나, 이미 다른 방식으로 처리되고 있었다:

1. **로깅**: `RequestLoggingFilter`가 이미 모든 HTTP 요청을 로깅 중
2. **재고 복구**: `cancelBooking()` 안에서 동기 호출(`inventoryService.restoreStock()`)로 처리 중. 이를 `@TransactionalEventListener(AFTER_COMMIT)`으로 빼면 트랜잭션 밖에서 실행되어 오히려 정합성이 나빠짐
3. **캐시 무효화**: `@CacheEvict`로 이미 처리 중. 이벤트를 추가하면 중복
4. **AccommodationApproved**: 승인 워크플로우 자체가 미구현

결론: 구독자가 `log.info()` 한 줄뿐인 이벤트는 도입하지 않는다.

### 결제 모듈을 도입한 이유

기존 흐름에서 예약이 생성되자마자 바로 CONFIRMED 되는 것은 OTA 플랫폼으로서 부자연스럽다. 실제 OTA에서는 결제가 완료되어야 예약이 확정된다.

결제를 도입하면 이벤트의 존재 이유가 명확해진다:
- `PaymentCompletedEvent` → BookingEventListener가 예약 확정 (실제 상태 변경)
- `BookingCancelledEvent` → PaymentEventListener가 환불 처리 (실제 비즈니스 로직)

이벤트 구독자가 로깅이 아닌 **상태 변경, 환불** 같은 실제 비즈니스 작업을 수행하므로 이벤트 도입이 정당화된다.

### 재고 선점 시점: 예약 생성(PENDING) vs 결제 완료(CONFIRMED)

예약 생성 시점(PENDING)에 재고를 차감(선점)하기로 결정했다.

- **선택**: 예약 생성 시 선점 → 결제 만료 시 복구
- **기각**: 결제 완료 후 차감 → 결제 중 동일 객실 이중 판매 위험

미결제 상태에서 재고가 점유되는 문제는 `@Scheduled` 만료 배치(30분 타임아웃)로 해결한다.

### 미결제 예약 만료를 @Scheduled 배치로 처리하는 이유

대안으로 예약별 개별 타이머(ScheduledExecutorService, DelayQueue)를 고려했으나, 단일 인스턴스 환경에서 1분 간격 배치가 가장 단순하고 충분하다. 향후 다중 인스턴스 시 ShedLock 등으로 중복 실행을 방지할 수 있다.

### 기각한 이벤트 목록

| 이벤트 | 기각 사유 |
|--------|----------|
| `AccommodationApprovedEvent` | 승인 워크플로우 미구현, 구독자 없음 |
| `InventoryUpdatedEvent` | `@CacheEvict`로 처리 중, 이벤트 도입 시 중복 |
| `RateUpdatedEvent` | `@CacheEvict`로 처리 중, 이벤트 도입 시 중복 |
| `BookingCreatedEvent` (구버전) | 구독자가 로깅뿐, 결제 흐름 도입으로 대체 |

### 아키텍처 준수 검토 — 설계 문서 vs 실제 코드 전수 대조

전 모듈의 레이어 규칙과 모듈 간 의존성을 설계 문서 기준으로 검토했다. 5건의 위반을 발견하고 모두 수정했다:

1. **[Critical] BookingService → RoomRateRepository 직접 사용**: 모듈 간 의존 규칙(Service → 다른 모듈의 Repository 직접 접근 금지)을 위반하고 있었다. `RoomRateService.calculateTotalPrice()`를 추가하여 Service를 통해 접근하도록 교체.

2. **[Soft] Room Entity 누출 3건**: `roomService.findById()`가 Room 엔티티를 그대로 반환하고, booking/inventory/rate 3개 모듈에서 `room.accommodationId`에 직접 접근하고 있었다. `RoomService.getAccommodationId()`를 추가하여 ID만 반환하도록 변경.

3. **[Soft] Search 모듈 Enum import**: Search 모듈이 `com.ota.accommodation.domain.AccommodationType`을 직접 import하고 있었다. Enum을 `com.ota.common.domain`으로 이동하여 모듈 경계를 명확히 했다.

4. **[경미] Inventory 인덱스 누락**: `RoomInventory` @Table에 UniqueConstraint만 있고 명시적 indexes 선언이 없었다. 기능상 문제는 없으나 문서와 일치시키기 위해 추가.

5. **[경미] Guest DuplicateException code 미지정**: Partner 모듈은 `"DUPLICATE_EMAIL"` code를 명시하는데 Guest는 기본값을 사용하고 있었다. 일관성을 위해 수정.

## 구현

### Payment 모듈 구현 + Booking 결제 연동

설계 문서(payment.md, event.md, compliance-review.md)를 기반으로 구현:

- Payment 모듈 신규: Entity(PENDING/COMPLETED/CANCELLED/REFUNDED), Repository, Service, Controller(`POST /api/payments/{bookingId}/complete`), EventListener
- Booking 상태 흐름 변경: PENDING 기본 상태, `confirm()`/`expire()` 추가
- 이벤트 연동: `PaymentCompletedEvent` → 예약 확정, `BookingCancelledEvent` → 환불
- `BookingExpiryScheduler`: PENDING 30분 초과 자동 만료 + 재고 복구 + 결제 취소
- `@EnableScheduling` 추가

### 만료 후 늦은 결제 콜백 방어

코드 리뷰에서 발견된 문제: 만료 스케줄러가 booking을 CANCELLED로 바꾼 뒤 PG 콜백이 오면 payment=COMPLETED, booking=CANCELLED로 엇갈리는 문제.

해결:
- `PaymentStatus.CANCELLED` 추가, `Payment.cancel()` 구현
- `BookingExpiryScheduler`에서 만료 시 Payment도 CANCELLED로 전환
- 취소된 결제에 `completePayment()` 호출 시 `InvalidStateException`으로 차단 → 이벤트 미발행 → 불일치 방지
- 리스너에 `@Transactional(propagation = REQUIRES_NEW)` 추가 — AFTER_COMMIT 단계에서 새 트랜잭션 정상 동작 보장

### Payment @Version 낙관적 락

만료 스케줄러와 PG 콜백이 동시에 같은 Payment를 읽으면 둘 다 PENDING을 보고 진행하여 lost update가 발생할 수 있었다. Payment 엔티티에 `@Version` 낙관적 락을 추가하여 해결:

- 두 트랜잭션이 동시에 같은 Payment를 변경하면 나중에 커밋하는 쪽이 `OptimisticLockException`으로 실패
- `GlobalExceptionHandler`에 `OptimisticLockingFailureException` → 409 CONFLICT 핸들러 추가 (정상 경합이 500 서버 오류로 보이는 문제 수정)
- 상세 시나리오는 `docs/modules/payment.md` 참조

### 통합 테스트

`PaymentIntegrationTest`에 5개 시나리오 검증:

1. 결제 완료 → 예약 CONFIRMED 확정 (이벤트 체인)
2. 예약 취소 → 결제 REFUNDED + 재고 복구 (역방향 이벤트 체인)
3. 스케줄러 경유 만료 흐름 (booking + payment 모두 CANCELLED, 재고 복구)
4. 만료 후 늦은 PG 콜백 → InvalidStateException으로 차단
5. completePayment vs cancelPayment 동시 실행 → 정확히 하나만 성공

## 최종 점검

요구사항 대비 전체 프로젝트를 재점검하고, 설계 문서의 완성도와 타당성을 평가했다.

### 설계 리뷰 및 개선

Claude, Codex(GPT), Sonnet 3개 에이전트로 문서 품질을 병렬 리뷰했다. 공통 지적 사항을 교차 분석하여 반영 여부를 판단했다.

**반영한 항목:**
- 캐시 stampede 수정: `@CacheEvict(allEntries=true)` → 숙소 단위 선택적 무효화 + `TransactionSynchronization.afterCommit`으로 커밋 후 처리
- 이벤트 아키텍처 한계 명시: 리스너 실패 시 데이터 불일치 가능성 + 개선 방향(Spring Retry, Outbox, Dead Letter)을 event.md에 추가
- 아키텍처 문서 보강: overview.md에 모듈 간 트랜잭션 경계 논의, module-dependencies.md에 Search Repository 예외 근거 + 순환 의존 금지 원칙 추가
- 문서-코드 불일치 수정: README 이벤트 분류 오류, ERD PaymentStatus/version 누락, booking.md `require()` → `InvalidStateException`, PLAN.md deprecated 표시, compliance-review.md 완료 상태 반영
- room.md에 물리적 객실 배정은 현장 PMS 책임이라는 설계 전제 명시
- README에 결제 완료 API 엔드포인트 추가, layers/ 문서에 AI 에이전트 가이드 맥락 추가
- 불필요한 파일 정리: api-spec.md 삭제(SpringDoc으로 대체), study/postgresql-concurrency.md 삭제

**기각한 항목:**
- monitoring.md 축소: 요구사항에 "모니터링 설계 (구현 불필요, 설계만으로도 가능)"이라고 명시되어 있으므로 현재 수준 유지
- accommodation.md 생성: 표준 CRUD 모듈로 별도 설계 문서가 필요할 만한 도메인 판단이 없음
- 성능 테스트: 시간 대비 효과 낮음, 캐싱/인덱스 설계로 대체

## AI 활용 기록

- 이벤트 설계의 타당성을 Claude와 대화하며 검증. "구독자가 log.info() 한 줄뿐인 이벤트는 도입할 가치가 없다"는 결론을 도출
- 결제 모듈 도입은 사용자(본인)의 아이디어. Claude가 설계 문서 초안을 작성하고 사용자가 검토·수정
- 모듈 의존 다이어그램의 코드 대비 검증을 자동화(import 패턴 grep)하여 누락된 의존 2건(BOOKING→RATE, SEARCH→INVENTORY) 발견 및 수정
- compliance-review.md 작성은 다른 에이전트가 수행. 검토 결과를 Claude와 대조 검증하여 캐싱 관련 오탐(SearchService에 @Cacheable 구현됨)과 Supplier OpenFeign 관련 과잉 지적(의도적 설계 결정)을 식별. 수정 반영 후 코드 대비 재검증 수행
- 제출 전 최종 점검에서 Codex(GPT), Sonnet, Opus 3개 에이전트로 문서 품질을 병렬 리뷰. 공통 지적 8건을 교차 분석하여 반영/기각 판단. 캐시 stampede 수정은 Codex 리뷰에서 afterCommit 타이밍 문제를 추가 발견하여 2차 수정
