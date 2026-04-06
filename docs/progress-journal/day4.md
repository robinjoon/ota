# Day 4 — 검색 + 예약/취소 + 동시성 + Supplier + 캐싱

## 수행 내용

- 동시성 제어 전략 의사결정: 5개 대안(비관적 락, 낙관적 락, 원자적 UPDATE, Redis 분산 락, Kafka 메시지 큐)을 도메인 특성(재고 소량, 다중 날짜, 선착순) 기준으로 비교 분석. Codex 리뷰 완료
- Search 모듈 1차 구현: 숙소 검색(GET /api/accommodations/search) + 요금 조회(GET /api/accommodations/{id}/rates). 4테이블 JOIN 쿼리, 동적 JPQL, 페이징
- Search Codex 리뷰 반영: N+1 제거(IN절 bulk 조회), COUNT 쿼리 버그 수정, ENUM 파라미터 바인딩, 가격 범위 검증
- 대규모 요금 조회 대응: Caffeine 로컬 캐시 구현(TTL 5분, @Cacheable/@CacheEvict). rate.md 설계 문서 보강
- 계획 수정: 마감일 압박으로 PLAN-v2 작성. 필수 요구사항 6개 전부 구현 + 가산점은 기존 설계 문서 활용 방향
- 예약/취소 1차 구현: Guest 모듈 최소 구현, BookingService(TDD) + BookingController. InventoryService에 decreaseStock(비관적 락)/restoreStock 추가
- 동시성 테스트: CountDownLatch 기반, 재고 1개에 10개 동시 요청 → 1건만 성공 검증
- Supplier 통합 1차 구현: SupplierClient 인터페이스 + MockSupplierClient, SupplierAdapter(ACL 패턴), SearchService에서 자사+Supplier 병렬 검색 + 결과 병합. 장애 격리(3초 타임아웃, 실패 시 자사 결과만)
- ERD + README 초안 작성

**이후 전체 리뷰를 거쳐 수정/보완 예정.**

## 의사결정

### 마감 압박 시 계획을 수정한 방식

Day 4 시점에서 남은 시간이 6-7h밖에 없었다. 원래 계획(Day 4~7)은 예약, Supplier, Admin, 성능 테스트, 문서 마무리까지 4일에 걸쳐 수행하는 것이었으나, 이를 하루에 압축해야 했다.

방향을 **"구현은 필수 요구사항만, 설계는 전체"**로 잡았다. 요구사항을 다시 읽고 필수 6개 항목을 식별한 뒤, 가산점 항목(Admin, 성능 테스트, 인증 구현)을 명시적으로 기각했다. 기각 사유를 문서화하여 "선택과 집중"을 보여주는 전략.

### 바이브 코딩 + 결과물 분석 후 보완

이 날의 작업 방식은 "바이브 코딩(빠르게 구현) → 결과물을 Codex 등으로 분석 → 분석 결과를 판단하여 수정/보완"의 사이클이었다. 구체적으로:

1. **Search 모듈**: 빠르게 구현 → Codex 리뷰에서 N+1, COUNT 버그, ENUM 리터럴 등 발견 → 판단 후 반영/기각
2. **캐싱**: 빠르게 Caffeine 적용 → Codex 리뷰에서 미사용 캐시, allEntries 과도함 등 지적 → 미사용 캐시만 제거, 나머지는 근거 있어 기각
3. **예약/취소**: 빠르게 구현 → 검토는 완성본에서 수행하기로 결정 (시간 절약)
4. **Supplier**: 설계 문서(supplier.md)가 이미 있어서 그대로 따라 구현. OpenFeign 대신 인터페이스 패턴으로 외부 의존 제거

이 방식의 핵심은 **AI의 리뷰를 무조건 수용하지 않고, 각 지적에 대해 반영/기각 판단을 내리는 것**이다. 예를 들어 Codex가 "@CacheEvict에 beforeInvocation=true를 쓰라"고 했지만, 요금 변경 실패 시 기존 요금이 유효하므로 stale이 아니라는 판단으로 기각했다.

**이하 모든 판단은 바이브 코딩으로 수행한 결과고 day 5 에서 전체 리뷰를 통해 추가 수정/보완이나 전면 재구성이 있을 수 있다.**

### 동시성 제어에 비관적 락을 선택한 이유

별도 의사결정 문서(docs/architecture/concurrency.md)에 상세히 기록했다. 핵심 요약:

1. 재고가 1~수십 개로 충돌률이 높아 낙관적 락은 재시도 폭주 위험
2. 다중 날짜(체크인~체크아웃) 원자적 차감이 필수 — 비관적 락이 자연스러움
3. 단일 PostgreSQL 환경에서 Redis/Kafka는 과도한 복잡도
4. ORDER BY room_id, date ASC로 데드락 방지

### Supplier를 OpenFeign 대신 인터페이스 패턴으로 구현한 이유

원래 설계 문서(supplier.md)에는 OpenFeign 기반으로 되어 있었으나, 실제 외부 API가 없는 상태에서 OpenFeign 의존성을 추가하는 것은 과도하다고 판단했다. 대신:

- `SupplierClient` 인터페이스를 정의하고 `MockSupplierClient`를 구현체로 제공
- 향후 실제 Supplier API가 생기면 인터페이스 구현체만 교체하면 됨 (OCP)
- OpenFeign, RestTemplate, WebClient 등 어떤 HTTP 클라이언트든 적용 가능

### 요금 조회에만 캐시를 적용하고 검색에는 적용하지 않은 이유

요금은 변경 빈도가 낮고(일 1회) 조회 빈도가 높아 캐싱의 이상적 대상이다. 반면 검색 결과는 재고(Inventory)가 실시간으로 변동하므로, 캐시된 검색 결과를 보여주면 이미 매진된 숙소가 노출되어 초과 판매 위험이 있다.

## AI 활용 기록

- 동시성 제어 대안 비교를 Claude와 대화로 정리한 뒤, 문서 초안을 작성시키고 Codex에게 기술적 타당성 리뷰를 요청했다
- Search 모듈을 빠르게 구현한 뒤 Codex 리뷰를 돌려 N+1, COUNT 버그 등을 잡았다. 리뷰 결과 8건 중 4건만 반영하고 나머지는 근거와 함께 기각
- Caffeine 캐싱 구현 후 Codex 리뷰를 백그라운드로 돌려 시간을 절약했다. 6건 중 1건만 반영(미사용 캐시 제거)
- 예약/취소 + Supplier는 시간 절약을 위해 Codex 리뷰 없이 빠르게 구현 후 커밋
- ERD와 README는 기존 Entity 구조를 탐색 에이전트로 수집한 뒤 자동 생성
