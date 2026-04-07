# OTA 숙박 플랫폼

숙소 파트너와 고객을 연결하는 온라인 여행 플랫폼입니다. 숙소 등록부터 검색, 예약, 취소까지 핵심 비즈니스 흐름을 구현하고, 외부 공급사(Supplier)의 상품을 통합합니다.

## 기술 스택

- **Language**: Kotlin 1.9, Java 21
- **Framework**: Spring Boot 3.5
- **Database**: PostgreSQL (H2 for test)
- **Build**: Gradle Kotlin DSL
- **Cache**: Caffeine (로컬 인메모리)
- **Documentation**: SpringDoc (Swagger UI)
- **Test**: JUnit 5, Mockito-Kotlin, ArchUnit

## 실행 방법

### 사전 조건

- JDK 21
- Docker (PostgreSQL)

### 실행

```bash
# 1. PostgreSQL 실행
docker compose up -d

# 2. 애플리케이션 실행
./gradlew bootRun

# 3. API 문서 확인
open http://localhost:8080/swagger-ui.html
```

### 테스트

```bash
./gradlew test
```

## 아키텍처

**모듈러 모놀리스** — 도메인별 패키지 분리 + 레이어 단방향 의존.

```
com.ota
├── accommodation/    # 숙소 도메인
├── room/             # 객실 도메인
├── rate/             # 요금 도메인 (read-heavy, 캐싱)
├── inventory/        # 재고 도메인 (write-contention, 비관적 락)
├── booking/          # 예약 도메인
├── search/           # 검색 (읽기 전용 조합 모듈)
├── supplier/         # 외부 공급사 연동 (ACL 패턴)
├── guest/            # 고객 도메인
├── partner/          # 파트너 도메인
└── common/           # 공통 (예외, DTO, 설정)
```

각 모듈은 `controller → service → domain ← repository` 레이어를 보유하며, 모듈 간 참조는 ID(Long)로만 수행합니다. JPA 연관(@ManyToOne 등) 없이 모듈 간 결합을 최소화합니다.

## 핵심 API

### Extranet (파트너용)

| Method | URL | 설명 |
|--------|-----|------|
| POST | `/api/extranet/accommodations` | 숙소 등록 |
| PUT | `/api/extranet/accommodations/{id}` | 숙소 수정 |
| POST | `/api/extranet/accommodations/{id}/rooms` | 객실 등록 |
| PUT | `/api/extranet/rooms/{id}/rates` | 요금 설정 |
| PUT | `/api/extranet/rooms/{id}/inventory` | 재고 설정 |

### 고객 서비스

| Method | URL | 설명 |
|--------|-----|------|
| GET | `/api/accommodations/search` | 숙소 검색 (자사 + Supplier 통합) |
| GET | `/api/accommodations/{id}/rates` | 요금 조회 (캐싱) |
| POST | `/api/bookings` | 예약 생성 (재고 차감) |
| POST | `/api/bookings/{id}/cancel` | 예약 취소 (재고 복구) |
| GET | `/api/bookings/{id}` | 예약 상세 |
| GET | `/api/bookings` | 내 예약 목록 |
| POST | `/api/payments/{bookingId}/complete` | 결제 완료 (예약 확정 트리거) |

## 선택과 집중

### 구현에 집중한 것

**핵심 비즈니스 흐름의 end-to-end 구현**: 숙소 등록 → 검색 → 예약 → 취소의 전체 흐름이 동작합니다. 각 단계에서 발생하는 동시성 문제(재고 경합)와 성능 문제(대규모 요금 조회)를 실제 코드로 해결했습니다.

- **동시성 제어**: 5개 대안을 비교 분석 후 비관적 락 선택. `SELECT ... FOR UPDATE` + `ORDER BY` 데드락 방지. CountDownLatch 기반 동시성 테스트로 검증 ([의사결정 문서](docs/architecture/concurrency.md))
- **대규모 요금 조회**: Rate/Inventory 테이블 분리(락 경합 전파 방지) + Caffeine 캐싱(TTL 5분) + readOnly 트랜잭션 + B-tree 인덱스
- **Supplier 통합**: 인터페이스 + Mock 구현체 패턴으로 외부 의존 없이 구현. 자사 검색과 병렬 실행, 3초 타임아웃, 실패 시 자사 결과만 반환 (장애 격리)
- **이벤트 기반 결제 연동**: PaymentCompletedEvent → 예약 확정, BookingCancelledEvent → 환불. `@TransactionalEventListener(AFTER_COMMIT)` 기반 ([event.md](docs/architecture/event.md))

### 설계만 수행한 것

시간 제약으로 구현하지 않았으나, 설계 문서로 확장 가능한 구조를 보여줍니다.

- **Admin API**: 시간 제약으로 미구현. PartnerController(등록/조회)만 존재
- **인증/인가**: X-User-Id 헤더 기반 소유권 검증만 구현. Role 기반 접근 제어는 미구현
- **모니터링**: Actuator + 메트릭 설계 ([monitoring.md](docs/architecture/monitoring.md))

## 설계 문서

| 문서 | 내용 |
|------|------|
| [ERD](docs/erd.md) | Entity 관계도 + 인덱스 전략 |
| [아키텍처 개요](docs/architecture/overview.md) | 모듈러 모놀리스, 패키지 구조, 레이어 규칙 |
| [동시성 제어](docs/architecture/concurrency.md) | 5개 대안 비교 + 비관적 락 선택 근거 |
| [도메인 리서치](docs/domain-research.md) | Booking.com, Agoda 기반 도메인 구조 조사 |
| [모듈 의존 관계](docs/architecture/module-dependencies.md) | 모듈 간 의존 다이어그램 + 설계 원칙 |
| [Progress Journal](docs/progress-journal/) | 일별 작업 기록 + 의사결정 + AI 활용 기록 |

## 테스트

| 분류 | 내용 |
|------|------|
| 단위 테스트 | Entity 비즈니스 규칙, Service 로직 (TDD) |
| 통합 테스트 | Extranet 전체 흐름 28건 + Payment 결제/확정/취소/환불 5건 |
| 동시성 테스트 | 재고 1개, 10개 동시 예약 → 1건만 성공 검증 |
| 아키텍처 테스트 | ArchUnit으로 레이어 의존 방향 강제 |

ExtranetIntegrationTest가 파트너 등록→숙소→객실→요금→재고 설정 흐름을, PaymentIntegrationTest가 예약→결제 완료→확정→취소→환불→만료 흐름을 각각 검증하여 핵심 비즈니스 흐름을 end-to-end로 커버합니다.
