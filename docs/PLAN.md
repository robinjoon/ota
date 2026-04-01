# OTA 숙박 플랫폼 개발 계획서

> 총 가용 시간: ~26시간 (7일)
> 기술 스택: Kotlin, Spring Boot 3.5, Gradle Kotlin DSL, PostgreSQL, Spring Cloud OpenFeign

---

## 시간 배분 요약

| 일차 | 가용 시간 | 테마 | 핵심 산출물 |
|------|----------|------|-----------|
| Day 1 | 2h | AI 하네스 구축 + 도메인 리서치 | CLAUDE.md, ArchUnit, SpringDoc, 도메인 식별 |
| Day 2 | 2h | 설계 문서 작성 + 프로젝트 골격 | 아키텍처 문서, ERD, API 명세 초안, 패키지 구조 |
| Day 3 | 5h | 핵심 구현 1: Extranet(숙소/객실/요금) | 파트너 숙소 등록·관리 API 완성 |
| Day 4 | 5h | 핵심 구현 2: 검색 + 예약/취소 | 숙소 검색, 예약·취소, 동시성 제어 |
| Day 5 | 0h | (버퍼) | - |
| Day 6 | 6h+ | Supplier 연동 + 가산점 항목 | 외부 공급사 통합, Admin API, 이벤트 설계 |
| Day 7 | 6h+ | 테스트 + 문서 마무리 | 테스트 코드, 성능 테스트, Progress Journal, README |

---

## Day 1 — AI 하네스 구축 + 도메인 리서치 (2h)

### 목표
코드 품질을 자동으로 지키는 AI 하네스를 먼저 깔아둔다. 이후 모든 작업이 이 레일 위에서 진행된다.

### 작업 목록

#### 1-1. AI 하네스 구축 (1h)

| 항목 | 설명 |
|------|------|
| **CLAUDE.md** | 프로젝트 컨벤션 파일 작성 — 패키지 구조, 네이밍 규칙, 커밋 메시지 포맷, 금지어(회사명 등) 정의 |
| **ArchUnit** | 아키텍처 테스트 — 레이어 간 의존성 방향 강제 (controller → service → domain, domain은 외부 의존 금지) |
| **SpringDoc (Swagger)** | API 문서 자동 생성 설정 — 코드 작성과 동시에 API 문서가 갱신됨 |
| **공통 에러 응답** | GlobalExceptionHandler + 표준 ErrorResponse DTO 세팅 |
| **Logging 설정** | 요청/응답 로깅 필터, logback 설정 |
| **Docker Compose** | PostgreSQL 로컬 환경 구성 (docker-compose.yml) |

#### 1-2. 도메인 리서치 (1h)

OTA 숙박 플랫폼의 도메인 구성을 리서치하고 핵심 도메인을 식별한다.

- **리서치 대상**: Booking.com, Agoda 등 실제 OTA 서비스의 도메인 구조
- **식별할 도메인 (예상)**:
  - `accommodation` — 숙소 (호텔, 펜션, 모텔 등)
  - `room` — 객실 유형 및 재고
  - `rate` — 요금 (날짜별 가격, 요금 정책)
  - `booking` — 예약/취소
  - `partner` — 숙소 파트너 (Extranet 사용자)
  - `guest` — 고객
  - `supplier` — 외부 공급사 연동
  - `admin` — 관리자
  - `inventory` — 재고 관리 (날짜별 잔여 객실)
- **산출물**: `docs/domain-research.md` (리서치 기록 + 도메인 맵)

---

## Day 2 — 설계 문서 + 프로젝트 골격 (2h)

### 목표
전체 도메인의 설계를 문서화하고, 코드 구조의 뼈대를 잡는다.

### 작업 목록

#### 2-1. 설계 문서 작성 (1.5h)

| 문서 | 내용 |
|------|------|
| **아키텍처 문서** (`docs/architecture.md`) | 레이어드 아키텍처 설명, 모듈 구조, 기술 선택 근거 |
| **ERD** (`docs/erd.md`) | 전체 도메인의 테이블 설계 (Mermaid ERD) |
| **API 명세 초안** (`docs/api-spec.md`) | 주요 API 엔드포인트 목록, Request/Response 형태 |
| **동시성 전략** | 재고 동시 차감 처리 방식 (비관적 락 vs 낙관적 락) 설계 |
| **이벤트 아키텍처** | 도메인 이벤트 흐름 설계 (예약 생성 → 재고 차감 → 알림 등) |

#### 2-2. 프로젝트 골격 (0.5h)

- 패키지 구조 생성 (도메인별 패키지)
- Base Entity (id, createdAt, updatedAt)
- 공통 응답 래퍼 (ApiResponse)

```
com.ota
├── common/          # 공통 (에러 핸들링, 응답 래퍼, Base Entity)
├── accommodation/   # 숙소 도메인
│   ├── domain/
│   ├── repository/
│   ├── service/
│   └── controller/
├── room/            # 객실 도메인
├── inventory/       # 재고 도메인
├── rate/            # 요금 도메인
├── booking/         # 예약 도메인
├── partner/         # 파트너 도메인
├── guest/           # 고객 도메인
├── supplier/        # 외부 공급사 연동
└── admin/           # 관리자
```

---

## Day 3 — 핵심 구현 1: Extranet — 숙소/객실/요금 관리 (5h)

### 목표
숙소 파트너가 Extranet을 통해 숙소 정보를 등록하고 관리하는 흐름을 완성한다.

### 작업 목록 (우선순위 순)

| 시간 | 작업 | 상세 |
|------|------|------|
| 1.5h | **Partner + Accommodation** | 파트너 등록, 숙소 CRUD (이름, 주소, 유형, 설명, 편의시설) |
| 1.5h | **Room + Rate** | 객실 유형 CRUD, 날짜별 요금 설정/조회 |
| 1h | **Inventory** | 날짜별 객실 재고 설정 (파트너가 특정 날짜의 판매 가능 객실 수를 지정) |
| 1h | **통합 테스트 (Extranet)** | Extranet 흐름 전체를 검증하는 통합 테스트 |

### 핵심 API (Extranet)

```
POST   /api/extranet/accommodations          # 숙소 등록
PUT    /api/extranet/accommodations/{id}      # 숙소 수정
POST   /api/extranet/accommodations/{id}/rooms       # 객실 유형 등록
PUT    /api/extranet/rooms/{id}/rates         # 요금 설정 (날짜 범위)
PUT    /api/extranet/rooms/{id}/inventory     # 재고 설정 (날짜 범위)
```

---

## Day 4 — 핵심 구현 2: 검색 + 예약/취소 (5h)

### 목표
고객 측 핵심 흐름(검색 → 예약 → 취소)을 완성하고, 동시성 문제를 해결한다.

### 작업 목록

| 시간 | 작업 | 상세 |
|------|------|------|
| 2h | **숙소 검색 API** | 체크인/아웃 날짜, 지역, 인원, 가격 범위 필터링. 재고 있는 숙소만 반환. 페이징 처리 |
| 0.5h | **요금 조회 API** | 특정 숙소의 날짜별 요금 상세 조회. 캐싱 전략 설계 (대규모 동시 요청 대응) |
| 1.5h | **예약/취소** | 예약 생성 (재고 차감), 예약 취소 (재고 복구), 예약 상태 관리 |
| 1h | **동시성 제어** | `SELECT FOR UPDATE`를 활용한 비관적 락으로 재고 동시 차감 방지. 동시성 테스트 작성 |

### 핵심 API (고객 서비스)

```
GET    /api/accommodations/search             # 숙소 검색
GET    /api/accommodations/{id}/rates         # 요금 조회
POST   /api/bookings                          # 예약 생성
POST   /api/bookings/{id}/cancel              # 예약 취소
GET    /api/bookings/{id}                     # 예약 상세
```

### 동시성 제어 포인트

```
재고 차감 시:
1. BEGIN TRANSACTION
2. SELECT * FROM inventory WHERE room_id = ? AND date = ? FOR UPDATE
3. available_count 확인 → 부족 시 예외
4. UPDATE inventory SET available_count = available_count - 1
5. INSERT INTO booking ...
6. COMMIT
```

---

## Day 5 — 버퍼 (0h)

투자 가능 시간 없음. 만약 시간이 생기면:
- Day 3~4에서 밀린 작업 처리
- 기존 코드 리팩토링
- Progress Journal 중간 정리

---

## Day 6 — Supplier 연동 + 가산점 항목 (6h+)

### 목표
외부 Supplier 통합과 가산점 항목을 최대한 챙긴다.

### 작업 목록

| 시간 | 작업 | 상세 |
|------|------|------|
| 2h | **Supplier 연동** | OpenFeign 기반 외부 API 클라이언트, Supplier 숙소를 자사 모델로 변환(어댑터 패턴), 검색 시 자사+Supplier 결과 통합 |
| 1h | **Supplier Mock 서버** | WireMock 또는 간단한 컨트롤러로 외부 Supplier API를 시뮬레이션 |
| 1h | **Admin API** | 숙소 목록/상세 조회, 예약 목록 조회, 파트너 관리 (기본 CRUD) |
| 1h | **이벤트 기반 설계** | Spring ApplicationEvent 기반 도메인 이벤트 발행 (예약 생성/취소 이벤트). 설계 문서에 확장 가능한 이벤트 흐름 기술 |
| 1h | **인증/인가 설계** | SecurityConfig 구조 세팅, Role 기반 접근 제어 설계 문서 작성 (PARTNER/GUEST/ADMIN). 최소한의 구현 (인터셉터 수준) |

### Supplier 통합 구조

```
[고객 검색 요청]
     │
     ├─→ [자사 숙소 검색 (DB)]
     │
     └─→ [Supplier API 호출 (OpenFeign)]
              │
              └─→ [SupplierAdapter: 외부 모델 → 자사 모델 변환]
     │
     └─→ [결과 병합 + 정렬 + 반환]
```

---

## Day 7 — 테스트 + 문서 마무리 (6h+)

### 목표
테스트 커버리지를 확보하고 모든 산출물 문서를 완성한다.

### 작업 목록

| 시간 | 작업 | 상세 |
|------|------|------|
| 2h | **단위 테스트** | Service 레이어 단위 테스트 (핵심 비즈니스 로직 위주) |
| 1.5h | **통합 테스트** | API 엔드포인트 통합 테스트, 예약 동시성 테스트 (CountDownLatch) |
| 0.5h | **성능 테스트** | 요금 조회 API 부하 테스트 (간단한 스크립트 또는 k6/wrk), 결과 기록 |
| 1h | **Progress Journal** | `docs/progress-journal.md` — 7일간의 과정 기록 종합 정리 |
| 0.5h | **AI 활용 기록** | `docs/ai-usage.md` — Claude Code 활용 방법, 효과, 판단 기록 |
| 0.5h | **README 작성** | 프로젝트 소개, 실행 방법, 설계 요약, 문서 링크 |
| 0.5h | **최종 점검** | 금지어 검색, 설계-코드 일치 확인, Swagger UI 확인, GitHub push |

---

## AI 하네스 상세 구성

Day 1에서 구축하는 AI 하네스는 이후 모든 작업의 품질을 자동으로 보장한다.

### CLAUDE.md (프로젝트 컨벤션)

AI와의 협업에서 일관성을 유지하기 위한 규칙 파일:

```
- 패키지 구조: 도메인별 분리 (accommodation, booking, ...)
- 레이어: controller → service → domain (역방향 의존 금지)
- 네이밍: Entity는 단수, 테이블은 복수형
- 금지어: 특정 회사명, 과제 관련 표현 사용 금지
- 커밋: Conventional Commits (feat:, fix:, docs:, test:)
- API 응답: 표준 ApiResponse 래퍼 사용
- 에러: GlobalExceptionHandler 통해서만 처리
```

### ArchUnit (아키텍처 강제)

```kotlin
// 레이어 의존성 규칙
layeredArchitecture()
    .layer("Controller").definedBy("..controller..")
    .layer("Service").definedBy("..service..")
    .layer("Domain").definedBy("..domain..")
    .layer("Repository").definedBy("..repository..")
    .whereLayer("Controller").mayOnlyAccessLayers("Service")
    .whereLayer("Service").mayOnlyAccessLayers("Domain", "Repository")
    .whereLayer("Domain").mayNotAccessAnyLayer()
```

### SpringDoc (API 문서 자동화)

- 코드 작성 시 자동으로 Swagger UI에 반영
- `/swagger-ui.html`에서 확인 가능
- 별도 API 문서 작성 부담 감소

### 자동 검증 체크리스트

매 커밋 전 확인:
- [ ] ArchUnit 테스트 통과 (레이어 규칙)
- [ ] 금지어 미포함 확인
- [ ] Swagger UI에서 API 정상 노출
- [ ] 기존 테스트 깨지지 않음

---

## 가산점 체크리스트

| 항목 | 계획 | 일차 |
|------|------|------|
| 설계 문서 (아키텍처, ERD, API 명세) | O — 전체 작성 | Day 2 |
| 테스트 코드 | O — 단위 + 통합 + 동시성 | Day 3,4,7 |
| 과정 기록서 (Progress Journal) | O — 매일 기록 | 매일 |
| AI 활용 기록 | O — Claude Code 활용 상세 기록 | Day 7 |
| API 문서 자동화 (SpringDoc) | O — Day 1에서 세팅 | Day 1 |
| 성능 테스트 결과 | O — 요금 조회 API 부하 테스트 | Day 7 |
| Admin 관리 기능 | O — 기본 CRUD | Day 6 |
| 에러 처리 및 로깅 전략 | O — Day 1에서 세팅 | Day 1 |
| 모니터링 설계 | O — 설계 문서만 | Day 6 |
| 이벤트 기반 아키텍처 | O — ApplicationEvent + 설계 문서 | Day 6 |
| 인증/인가 설계 | O — 설계 문서 + 최소 구현 | Day 6 |

---

## 리스크 & 대응

| 리스크 | 대응 |
|--------|------|
| Day 3~4 구현이 예상보다 오래 걸림 | Supplier 연동 범위를 Mock 기반 최소 구현으로 축소 |
| 동시성 테스트가 PostgreSQL 환경에서 불안정 | Testcontainers로 실제 PostgreSQL 사용 |
| Day 5 버퍼가 필요해질 수 있음 | Day 6~7에서 흡수 가능 (여유 시간 충분) |
| 설계 문서와 코드가 불일치 | Day 7 최종 점검에서 설계-코드 대조 |
