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
