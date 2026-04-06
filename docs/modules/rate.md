# Rate 모듈 구현 가이드

이 문서는 `com.ota.rate` 패키지 하위의 모든 코드에 적용된다.

## 역할

날짜별 객실 요금을 관리한다. **대규모 동시 조회 대응**이 핵심 과제이다.

## 패키지 구조 (표준 레이어)

```
rate/
├── controller/
│   └── ExtranetRoomRateController.kt
├── service/
│   └── RoomRateService.kt
├── domain/
│   └── RoomRate.kt
└── repository/
    └── RoomRateRepository.kt
```

## 동시성 전략

Rate는 **읽기 위주(read-heavy)** 도메인이다. Inventory와 분리한 핵심 이유가 여기에 있다.

### Extranet(쓰기): 동시성 제어 불필요

- 파트너가 요금을 설정하는 빈도는 낮음 (일일 1회 수준)
- 같은 객실의 요금을 두 명이 동시에 수정하는 시나리오는 비현실적
- `@Version` 도입하지 않음

### 고객 검색(읽기): 성능 최적화가 핵심

필수 요구사항: "대규모 요금 조회 요청이 동시에 들어오는 상황을 고려한 설계"

#### DB 수준 최적화

- **인덱스**: `(room_id, date)` UniqueConstraint가 자동으로 B-tree 인덱스 생성 — 범위 검색 지원
- **readOnly 트랜잭션**: JPA flush/dirty check 비용 제거, DB 레플리카 라우팅 가능
- **IN절 bulk 조회**: 객실 N개의 요금을 1회 쿼리로 조회 (`findByRoomIdsAndDateRange`) — N+1 방지

#### 애플리케이션 캐싱 (Caffeine)

요금은 **변경 빈도가 낮고**(파트너가 일 1회 수준으로 설정) **조회 빈도가 높은**(고객 검색) read-heavy 데이터다. 캐싱의 이상적인 대상이다.

**캐시 대상과 비대상:**

| 대상 | 캐시 여부 | 이유 |
|------|----------|------|
| 숙소 요금 조회 (`getAccommodationRates`) | **O** | 동일 숙소+날짜 요금은 반복 조회됨 |
| 숙소 검색 (`searchWithAvailability`) | **X** | 재고(Inventory)가 실시간 변동 — 캐시 시 초과 판매 위험 |
| Extranet 요금 조회 (`getRates`) | **X** | 파트너용 관리 화면은 항상 최신 데이터 필요 |

**캐시 설정:**

| 항목 | 값 | 근거 |
|------|-----|------|
| 캐시 구현체 | Caffeine (로컬 인메모리) | 단일 인스턴스 모놀리스에서 최적. 외부 인프라 불필요 |
| TTL | 5분 (`expireAfterWrite`) | 요금 변경 빈도(일 1회)와 고객 체감 사이 균형 |
| 최대 크기 | 1,000 엔트리 | 숙소 × 날짜 조합 수 기준 |
| 캐시 키 | `{accommodationId}:{checkIn}:{checkOut}` | 숙소 + 날짜 범위 단위로 캐싱 |

**캐시 무효화:**

```
파트너가 요금 설정 (setRates)
    → @CacheEvict(cacheNames = "accommodationRates", allEntries = true)
    → 전체 요금 캐시 초기화
```

`allEntries = true`를 사용하는 이유: `setRates(roomId)`에서 해당 숙소의 `accommodationId`를 캐시 키로 정확히 지정하려면 추가 조회가 필요하다. 요금 변경은 드문 이벤트이므로, 변경 시 전체 캐시를 초기화해도 성능 영향이 미미하다.

**확장 시나리오:**

| 상황 | 전략 |
|------|------|
| 다중 인스턴스 배포 | Caffeine → Redis 전환 (캐시 공유) |
| 초대형 트래픽 | Redis + 캐시 키에 accommodationId 기반 타겟 무효화 |
| 요금 변경 빈도 증가 | TTL 단축 또는 이벤트 기반 무효화 (ApplicationEvent) |

### Rate vs Inventory 분리 근거 (domain-research.md 참조)

| 관점 | Rate | Inventory |
|------|------|-----------|
| 접근 패턴 | 읽기 위주 (검색) | 쓰기 경합 (예약) |
| 동시성 | 락 불필요 | 비관적 락 필수 |
| 캐싱 | 적합 | 부적합 (실시간 정합성) |

하나의 테이블에 합치면 요금 조회에도 불필요한 락 경합이 발생할 수 있어 분리했다.

## 소유권 검증

Room 모듈과 동일하게 `AccommodationService.verifyOwnership()`을 호출한다. Rate → Room → Accommodation → partnerId 경로로 검증.

## API

### Extranet (파트너용)

| Method | URL | 설명 |
|--------|-----|------|
| PUT | `/api/extranet/rooms/{roomId}/rates` | 날짜별 요금 일괄 설정 (upsert) |
| GET | `/api/extranet/rooms/{roomId}/rates` | 요금 조회 (날짜 범위) |

### 고객용 (Day 4에서 구현 예정)

| Method | URL | 설명 |
|--------|-----|------|
| GET | `/api/accommodations/{id}/rates` | 숙소 요금 조회 (비인증) |
