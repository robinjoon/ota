# Supplier 모듈 구현 가이드

이 문서는 `com.ota.supplier` 패키지 하위의 모든 코드에 적용된다.

## 역할

외부 숙소 공급사(Supplier)의 API를 호출하고, 응답을 자사 모델로 변환한다.

## 패키지 구조 (비표준 — 표준 레이어 구조를 따르지 않음)

```
supplier/
├── client/         # SupplierClient 인터페이스 + Mock 구현체
├── adapter/        # Anti-Corruption Layer (외부 모델 → 자사 모델 변환)
└── dto/            # Supplier 측 응답 DTO (외부 모델)
```

### 금지 사항

- **Entity 생성 금지** — Supplier 모듈에 `@Entity`가 있으면 안 된다
- **Repository 생성 금지** — DB 테이블이 없으므로 Repository도 없다
- **domain 패키지 금지** — 표준 도메인 구조를 따르지 않음
- **service 패키지 금지** — 비즈니스 로직이 아닌 연동/변환 로직만 존재

## 클라이언트 인터페이스 패턴

HTTP 클라이언트 구현체에 의존하지 않도록 **순수 인터페이스**로 정의한다. 실제 외부 API가 존재하지 않는 현재 단계에서는 Mock 구현체를 제공하며, 추후 실제 연동 시 OpenFeign/RestClient/WebClient 등 어떤 HTTP 클라이언트든 동일한 인터페이스를 구현하면 된다.

```kotlin
interface SupplierClient {

    fun searchProperties(
        checkIn: LocalDate,
        checkOut: LocalDate,
        region: String?,
        guestCount: Int?,
    ): SupplierSearchResponse
}
```

### Mock 구현체

실제 Supplier API가 없으므로 `@Component`로 등록된 Mock 구현체를 제공한다.

```kotlin
@Component
class MockSupplierClient : SupplierClient {

    override fun searchProperties(
        checkIn: LocalDate,
        checkOut: LocalDate,
        region: String?,
        guestCount: Int?,
    ): SupplierSearchResponse {
        // 더미 숙소 데이터 생성 및 필터링
        return SupplierSearchResponse(properties = filtered)
    }
}
```

### 실제 API 연동 시 확장 방향

실제 외부 Supplier API가 제공되면 HTTP 클라이언트 구현체로 교체한다.

| 방식 | 설명 |
|------|------|
| OpenFeign | `@FeignClient` + FallbackFactory로 인터페이스 구현 |
| RestClient | Spring 6.1+ RestClient로 직접 구현 |
| WebClient | 비동기 호출이 필요한 경우 |

어떤 방식이든 `SupplierClient` 인터페이스를 구현하면 SearchService 변경 없이 교체 가능하다.

## Anti-Corruption Layer (ACL)

외부 공급사의 응답 형식은 자사 모델과 다르다. adapter가 이 차이를 흡수한다.

```kotlin
@Component
class SupplierAdapter {

    fun toSearchResults(properties: List<SupplierProperty>): List<SupplierSearchResult> {
        return properties.map { property ->
            SupplierSearchResult(
                accommodationId = "SUP_${property.supplierId}_${property.propertyId}",
                accommodationName = property.propertyName,
                accommodationType = mapAccommodationType(property.propertyType),
                region = property.region,
                address = property.address,
                roomName = property.roomName,
                maxOccupancy = property.maxOccupancy,
                totalPrice = property.totalPrice,
            )
        }
    }

    private fun mapAccommodationType(externalType: String): AccommodationType {
        return when (externalType.lowercase()) {
            "hotel" -> AccommodationType.HOTEL
            "pension", "villa" -> AccommodationType.PENSION
            "motel" -> AccommodationType.MOTEL
            "resort" -> AccommodationType.RESORT
            else -> AccommodationType.GUESTHOUSE
        }
    }
}
```

### ACL 변환 책임

| 항목 | 변환 내용 |
|------|----------|
| ID | `SUP_{supplierId}_{propertyId}` 형식으로 prefix 부여 |
| 숙소 유형 | 외부 문자열 → 자사 `AccommodationType` enum 매핑 |
| 가격 | 외부 가격 정규화 (통화 변환, 세금 포함 여부 등) |
| 출처 구분 | `source = SearchSource.SUPPLIER` 플래그 필수 |

## 장애 격리

Supplier 장애가 전체 검색에 영향을 주면 안 된다. 장애 격리는 **SearchService 호출 측에서 처리**한다.

### 규칙

| 규칙 | 구현 위치 | 이유 |
|------|----------|------|
| 3초 타임아웃 | SearchService (`CompletableFuture.get(3, SECONDS)`) | Supplier 지연이 전체 응답에 영향 금지 |
| 실패 시 빈 리스트 반환 | SearchService (`catch → emptyList()`) | 자사 검색 결과에는 영향 없어야 함 |
| 호출 로깅 | MockSupplierClient | 운영 모니터링 |

테스트에서는 인터페이스를 직접 Mock하여 사용한다.
