# Search 모듈 구현 가이드

이 문서는 `com.ota.search` 패키지 하위의 모든 코드에 적용된다.

## 역할

여러 도메인의 데이터를 **읽기 전용으로 조합**하여 고객에게 통합 검색 결과를 제공한다.
자체 Entity를 갖지 않는다.

## 패키지 구조 (비표준 — Entity/Repository 없음)

```
search/
├── controller/
│   └── SearchController.kt
├── service/
│   └── SearchService.kt
└── dto/
    ├── SearchRequest.kt
    ├── SearchResult.kt
    └── SearchResponse.kt
```

### 표준 도메인과의 차이

| 항목 | 표준 도메인 | search |
|------|-----------|--------|
| 자체 Entity | O | **X** |
| 자체 Repository | O | **X** (다른 모듈 Repository 읽기 전용 사용) |
| domain 패키지 | O | **X** |
| dto 패키지 | X (controller에 포함) | **O** (검색 전용 응답 모델) |

## 의존 규칙 (특수)

search는 **유일하게** 다른 모듈의 Repository를 직접 사용할 수 있는 모듈이다.

**허용:**
- `accommodation.repository.AccommodationRepository` — 읽기 전용
- `room.repository.RoomRepository` — 읽기 전용
- `rate.repository.RoomRateRepository` — 읽기 전용
- `inventory.repository.RoomInventoryRepository` — 읽기 전용 (FOR UPDATE 없는 일반 조회)
- `supplier.client.SupplierClient` — 외부 API 호출
- `supplier.adapter.SupplierAdapter` — 외부 모델 변환

**금지:**
- 쓰기 연산 (save, delete, update) — search는 읽기만
- `@Lock(PESSIMISTIC_WRITE)` 쿼리 사용 — search에서 락 사용 금지

## 검색 흐름

```kotlin
@Service
class SearchService(
    private val searchRepository: SearchQueryRepository,  // 커스텀 읽기 전용 Repository
    private val supplierClient: SupplierClient,
    private val supplierAdapter: SupplierAdapter,
) {

    @Transactional(readOnly = true)
    fun search(request: SearchRequest, pageable: Pageable): Page<SearchResult> {
        // 1. 자사 숙소 검색 + Supplier 검색 병렬 실행
        val localFuture = CompletableFuture.supplyAsync {
            searchRepository.searchWithAvailability(
                checkIn = request.checkIn,
                checkOut = request.checkOut,
                region = request.region,
                guestCount = request.guestCount,
                pageable = pageable,
            )
        }

        val supplierFuture = CompletableFuture.supplyAsync {
            searchSupplier(request)
        }

        // 2. 결과 병합
        val localResults = localFuture.get()
        val supplierResults = try {
            supplierFuture.get(3, TimeUnit.SECONDS)
        } catch (e: Exception) {
            emptyList()  // Supplier 실패 시 자사 결과만
        }

        // 3. 통합 정렬 + 반환
        return merge(localResults, supplierResults, pageable)
    }

    private fun searchSupplier(request: SearchRequest): List<SearchResult> {
        return try {
            val response = supplierClient.searchProperties(
                checkIn = request.checkIn,
                checkOut = request.checkOut,
                region = request.region,
                guestCount = request.guestCount,
            )
            supplierAdapter.toSearchResults(response.properties, request.checkIn, request.checkOut)
        } catch (e: Exception) {
            log.warn("Supplier 검색 실패: ${e.message}")
            emptyList()
        }
    }
}
```

### 핵심 규칙

| 규칙 | 이유 |
|------|------|
| `@Transactional(readOnly = true)` 필수 | 읽기 전용 모듈 — 쓰기 트랜잭션 방지 |
| N+1 방지: JOIN 쿼리로 한 번에 | 숙소 + 객실 + 요금 + 재고를 개별 조회하면 성능 치명적 |
| Supplier 병렬 호출 + 3초 타임아웃 | Supplier 지연이 전체 검색 응답을 블로킹하면 안 됨 |
| Supplier 실패 → 빈 리스트 (자사 결과만) | Supplier 장애가 전체 검색 장애로 전파 방지 |

## 검색 조건

| 파라미터 | 필수 | 설명 |
|---------|------|------|
| `checkIn` | O | 체크인 날짜 |
| `checkOut` | O | 체크아웃 날짜 |
| `region` | X | 지역 |
| `guestCount` | X | 투숙 인원 |
| `minPrice` | X | 최소 가격 (총액) |
| `maxPrice` | X | 최대 가격 (총액) |
| `accommodationType` | X | 숙소 유형 |

## 검색 쿼리 전략

한 번의 JOIN 쿼리로 숙소 + 객실 + 요금 합계 + 최소 재고를 조회한다.
상세 쿼리는 `docs/layers/repository.md`의 "검색 집계 쿼리" 섹션 참조.

- `HAVING MIN(ri.availableCount) >= 1` — 전 기간 재고 있는 숙소만
- `SUM(rr.price)` — 총 요금으로 가격 필터링
- DB 레벨에서 최대한 필터링하여 애플리케이션으로 가져오는 데이터 최소화

## Supplier 결과 구분

```kotlin
data class SearchResult(
    val accommodationId: String,  // 자사: "123", Supplier: "SUP_vendorA_456"
    val name: String,
    val type: AccommodationType,
    val roomName: String,
    val totalPrice: BigDecimal,
    val source: SearchSource,     // LOCAL 또는 SUPPLIER
)

enum class SearchSource {
    LOCAL,
    SUPPLIER,
}
```

## 현재 구조의 한계와 확장 방향

### 현재 구조

search 모듈이 accommodation, room, rate, inventory 4개 모듈의 Repository를 직접 JOIN 조회한다. 모듈러 모놀리스 내에서 단일 DB를 공유하기 때문에 가능한 구조이며, 현재 규모에서는 합리적이다.

### 한계

1. **모듈 경계 침투**: search가 4개 모듈의 DB 스키마에 직접 의존한다. 테이블 구조가 변경되면 검색 쿼리도 함께 수정해야 한다.
2. **읽기/쓰기 경합**: 검색 트래픽(읽기)과 예약 트래픽(재고 차감 쓰기)이 같은 DB를 공유한다. 검색 부하가 커지면 예약 트랜잭션의 락 획득이 지연될 수 있다.
3. **검색 기능 제한**: RDBMS의 LIKE/범위 검색만 가능하다. 자연어 검색, 유사 검색, 다국어 처리 등 고급 검색 기능을 제공하기 어렵다.

### 확장 방향: CQRS + 검색 전용 저장소

```mermaid
graph LR
    subgraph 쓰기 경로
        EXT[Extranet] --> DB[(운영 DB)]
        BK[Booking] --> DB
    end

    DB -->|CDC / Debezium| SEARCH_DB[(검색 전용 저장소<br/>Elasticsearch / 읽기 DB)]

    subgraph 읽기 경로
        SEARCH[Search] --> SEARCH_DB
        SEARCH --> SUP[Supplier]
    end

    style SEARCH_DB fill:#e3f2fd,stroke:#1565c0
    style DB fill:#fff3e0,stroke:#e65100
```

**방법 1: CDC(Change Data Capture) + 읽기 전용 DB**

- Debezium 등으로 운영 DB 변경 사항을 캡처하여 검색 전용 DB(읽기 레플리카 또는 비정규화 뷰)에 동기화
- search 모듈은 검색 전용 DB만 조회하여 운영 DB와 완전히 분리
- 장점: 기존 RDBMS 기술 스택 유지, 읽기/쓰기 물리적 분리
- 단점: 동기화 지연(eventual consistency), CDC 인프라 운영 부담

**방법 2: Elasticsearch 등 검색 엔진 도입**

- 숙소/객실/요금 데이터를 검색 엔진에 색인(indexing)
- search 모듈이 Elasticsearch를 조회하고, 운영 DB는 조회하지 않음
- 장점: 자연어 검색, 유사 검색, 자동 완성, 다국어 처리 등 고급 기능 지원. 대규모 트래픽에 강함
- 단점: 검색 엔진 인프라 운영, 색인 동기화 파이프라인 필요

두 방법 모두 현재 search 모듈이 **자체 Entity 없이 읽기 전용으로 설계**된 점이 전환을 용이하게 한다. SearchService의 인터페이스(입력: SearchCommand, 출력: UnifiedSearchResult)는 유지하면서 내부 구현(Repository 직접 조회 → Elasticsearch 클라이언트)만 교체하면 된다.
