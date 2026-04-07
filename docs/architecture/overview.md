# 시스템 아키텍처 개요

## 1. 아키텍처 스타일: 모듈러 모놀리스 (Modular Monolith)

### 선택 근거

| 대안 | 장점 | 단점 | 판단 |
|------|------|------|------|
| 순수 레이어드 모놀리스 | 단순 | 도메인 경계 불분명, 대규모 시 스파게티화 | X |
| **모듈러 모놀리스** | 도메인 경계 명확, 배포 단순, 향후 MSA 전환 용이 | 모듈 간 의존 관리 필요 | **O (선택)** |
| 마이크로서비스 | 독립 배포/확장 | 인프라 복잡도 과도, 프로젝트 규모에 부적합 | X |

### 핵심 원칙

1. **도메인별 패키지 분리**: 각 도메인은 자체 controller/service/domain/repository 레이어 보유
2. **레이어 의존성 단방향**: `controller → service → domain ← repository`
3. **도메인 간 결합 최소화**: 직접 엔티티 참조 대신 ID 참조, 필요시 도메인 이벤트 사용
4. **외부 연동 격리**: Supplier 등 외부 시스템은 어댑터(ACL)를 통해서만 접근

---

## 2. 패키지 구조

```
com.ota
├── common/                          # 공통 인프라
│   ├── config/                      # 설정 (SpringDoc, Web, etc.)
│   ├── domain/                      # BaseEntity, 공통 Value Object
│   ├── dto/                         # ApiResponse, ErrorResponse
│   ├── exception/                   # 비즈니스 예외, GlobalExceptionHandler
│   └── logging/                     # 요청/응답 로깅
│
├── accommodation/                   # 숙소 도메인
│   ├── controller/
│   │   └── ExtranetAccommodationController.kt   # 파트너용 API
│   ├── service/
│   │   └── AccommodationService.kt
│   ├── domain/
│   │   ├── Accommodation.kt
│   │   ├── AccommodationType.kt     # Enum (HOTEL, PENSION, MOTEL, ...)
│   │   └── AccommodationStatus.kt   # Enum (ACTIVE, INACTIVE)
│   └── repository/
│       └── AccommodationRepository.kt
│
├── room/                            # 객실 도메인
│   ├── controller/
│   ├── service/
│   ├── domain/
│   │   ├── Room.kt
│   │   └── BedType.kt
│   └── repository/
│
├── inventory/                       # 재고 도메인 (동시성 제어 핵심)
│   ├── service/
│   ├── domain/
│   │   └── RoomInventory.kt
│   └── repository/
│       └── RoomInventoryRepository.kt
│
├── rate/                            # 요금 도메인
│   ├── service/
│   ├── domain/
│   │   └── RoomRate.kt
│   └── repository/
│
├── search/                          # 검색 도메인 (읽기 전용 조합)
│   ├── controller/
│   │   └── SearchController.kt      # 고객용 검색 API
│   ├── service/
│   │   └── SearchService.kt         # accommodation + rate + inventory + supplier 조합
│   └── dto/
│       └── SearchResult.kt          # 검색 전용 응답 모델
│
├── booking/                         # 예약 도메인
│   ├── controller/
│   ├── service/
│   │   └── BookingService.kt
│   ├── domain/
│   │   ├── Booking.kt
│   │   └── BookingStatus.kt
│   ├── repository/
│   ├── event/                       # BookingConfirmedEvent, BookingCancelledEvent
│   └── listener/                    # PaymentCompletedEvent 구독
│
├── payment/                         # 결제 도메인
│   ├── controller/                  # 결제 완료 콜백 API (Mock PG)
│   ├── service/
│   ├── domain/
│   │   ├── Payment.kt
│   │   └── PaymentStatus.kt
│   ├── repository/
│   ├── event/                       # PaymentCompletedEvent
│   └── listener/                    # BookingCancelledEvent 구독 → 환불
│
├── partner/                         # 파트너 도메인
│   ├── controller/
│   ├── service/
│   ├── domain/
│   └── repository/
│
├── guest/                           # 고객 도메인
│   ├── controller/
│   ├── service/
│   ├── domain/
│   └── repository/
│
└── supplier/                        # 외부 공급사 연동 → [별도 문서: supplier.md]
    ├── client/
    ├── adapter/
    ├── dto/
    └── config/
```

### search 모듈 분리 근거

검색은 accommodation, rate, inventory, supplier 4개 도메인의 데이터를 **읽기 전용으로 조합**하는 역할이다. 특정 도메인에 속하지 않고 여러 도메인을 횡단 조회하므로 독립 모듈로 분리한다.

- 자체 Entity를 갖지 않는다 (다른 도메인의 Repository를 읽기 전용으로 사용)
- 검색 전용 DTO(SearchResult)를 갖는다
- Supplier 결과와 자사 결과를 병합하는 책임을 진다
- 향후 CQRS 적용 시 읽기 모델로 자연스럽게 전환 가능

---

## 3. 레이어 규칙

```
┌─────────────────────────────────────────┐
│  Controller (Presentation)              │  ← HTTP 요청/응답, DTO 변환
│  - @RestController                      │
│  - Request/Response DTO만 사용          │
├─────────────────────────────────────────┤
│  Service (Application)                  │  ← 비즈니스 유스케이스 오케스트레이션
│  - @Service, @Transactional            │
│  - Domain + Repository 사용 가능       │
│  - 다른 모듈의 Service 호출 가능       │
├─────────────────────────────────────────┤
│  Domain (Core)                          │  ← 엔티티, 값 객체, 비즈니스 규칙
│  - @Entity, Enum, Value Object          │
│  - JPA 어노테이션은 허용하나            │
│    다른 레이어에 의존하지 않는다        │
│  - 자기 자신의 불변식을 보호           │
├─────────────────────────────────────────┤
│  Repository (Infrastructure)            │  ← 데이터 접근
│  - JpaRepository 상속                   │
│  - 커스텀 쿼리 (@Query)               │
└─────────────────────────────────────────┘
```

### ArchUnit으로 강제하는 규칙

1. `domain` 패키지는 `controller`, `service`, `repository`, `config` 패키지에 의존하지 않는다 (JPA 어노테이션은 허용)
2. `controller`는 `repository`에 직접 접근하지 않는다
3. `@Entity` 클래스는 `domain` 패키지에만 존재한다
4. `@RestController` 클래스는 `controller` 패키지에만 존재한다

---

## 4. 모듈 간 의존 수칙

모듈러 모놀리스에서 모듈 간 결합이 무분별하게 늘어나면 사실상 레이어드 모놀리스와 다를 바 없다. 다음 수칙으로 결합을 제한한다.

### 허용

- **Service → 다른 모듈의 Service 호출**: 가능하나, 아래 제한 조건을 따른다
- **ID 참조**: 다른 모듈의 엔티티를 참조할 때는 엔티티 객체가 아닌 ID(Long)를 사용한다

### 금지

- **Cross-module JPA Association**: `@ManyToOne`, `@OneToMany` 등으로 다른 모듈의 엔티티를 직접 참조하지 않는다
  - 예: `Booking.room: Room` (X) → `Booking.roomId: Long` (O)
- **Controller → 다른 모듈의 Repository**: Controller는 자기 모듈의 Service만 호출한다
- **Domain → 다른 모듈의 어떤 것이든**: Domain은 자기 모듈 안에서만 의존한다

### 조합 패턴

여러 모듈의 데이터를 조합해야 할 때는 다음 패턴을 사용한다:

```
[조합이 필요한 경우]

방법 1: 전용 조합 모듈 (search, admin)
  → SearchService가 여러 Repository를 읽기 전용으로 사용

방법 2: 오케스트레이션 Service
  → BookingService가 InventoryService.decreaseStock()을 호출

방법 3: 도메인 이벤트
  → PaymentService가 PaymentCompletedEvent 발행 → BookingService가 구독하여 예약 확정
```

### 모듈 간 트랜잭션 경계

현재 BookingService는 한 `@Transactional` 안에서 InventoryService, RoomRateService, PaymentService를 동기 호출한다. **모듈러 모놀리스 + 단일 DB이기에 가능한 구조**이며, 단일 트랜잭션으로 전 구간의 원자성을 보장한다.

MSA로 전환하여 각 모듈이 독립 DB를 갖게 되면, 단일 트랜잭션이 불가능하므로 Saga 패턴(Choreography 또는 Orchestration)으로 전환이 필요하다. 현재 이벤트 기반 구조(PaymentCompletedEvent → BookingConfirmedEvent)가 이미 Choreography Saga의 일부 형태를 갖추고 있어, 전환 시 이벤트를 메시지 브로커로 교체하는 것으로 대응 가능하다.
