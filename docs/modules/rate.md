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

과제 필수 요구사항: "대규모 요금 조회 요청이 동시에 들어오는 상황을 고려한 설계"

- **인덱스**: `(room_id, date)` UniqueConstraint가 자동으로 B-tree 인덱스 생성 — 범위 검색 지원
- **readOnly 트랜잭션**: JPA flush 비용 제거
- **캐싱 적합**: 요금은 자주 변경되지 않으므로 캐시 대상 (향후 고려)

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
