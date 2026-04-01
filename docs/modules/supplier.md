# Supplier 모듈 구현 가이드

이 문서는 `com.ota.supplier` 패키지 하위의 모든 코드에 적용된다.

## 역할

외부 숙소 공급사(Supplier)의 API를 호출하고, 응답을 자사 모델로 변환한다.

## 패키지 구조 (비표준 — 표준 레이어 구조를 따르지 않음)

```
supplier/
├── client/         # OpenFeign 인터페이스 (외부 API 호출)
├── adapter/        # Anti-Corruption Layer (외부 모델 → 자사 모델 변환)
├── dto/            # Supplier 측 응답 DTO (외부 모델)
└── config/         # Feign 설정, 타임아웃, Fallback
```

### 금지 사항

- **Entity 생성 금지** — Supplier 모듈에 `@Entity`가 있으면 안 된다
- **Repository 생성 금지** — DB 테이블이 없으므로 Repository도 없다
- **domain 패키지 금지** — 표준 도메인 구조를 따르지 않음
- **service 패키지 금지** — 비즈니스 로직이 아닌 연동/변환 로직만 존재

## OpenFeign 클라이언트

```kotlin
@FeignClient(
    name = "supplier-api",
    url = "\${supplier.api.url}",
    configuration = [SupplierFeignConfig::class],
    fallbackFactory = SupplierClientFallbackFactory::class,
)
interface SupplierClient {

    @GetMapping("/properties/search")
    fun searchProperties(
        @RequestParam checkIn: LocalDate,
        @RequestParam checkOut: LocalDate,
        @RequestParam region: String?,
        @RequestParam guestCount: Int?,
    ): SupplierSearchResponse
}
```

## Anti-Corruption Layer (ACL)

외부 공급사의 응답 형식은 자사 모델과 다르다. adapter가 이 차이를 흡수한다.

```kotlin
@Component
class SupplierAdapterImpl : SupplierAdapter {

    override fun toSearchResults(
        properties: List<SupplierProperty>,
        checkIn: LocalDate,
        checkOut: LocalDate,
    ): List<SearchResult> {
        return properties.map { property ->
            SearchResult(
                accommodationId = "SUP_${property.supplierId}_${property.propertyId}",
                name = property.propertyName,
                type = mapAccommodationType(property.propertyType),
                roomName = property.roomTypes.firstOrNull()?.name ?: "Standard",
                totalPrice = property.totalPrice,
                source = SearchSource.SUPPLIER,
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

### Fallback

```kotlin
@Component
class SupplierClientFallbackFactory : FallbackFactory<SupplierClient> {
    private val log = LoggerFactory.getLogger(this::class.java)

    override fun create(cause: Throwable): SupplierClient {
        log.warn("Supplier API 호출 실패, fallback 적용: ${cause.message}")
        return object : SupplierClient {
            override fun searchProperties(
                checkIn: LocalDate, checkOut: LocalDate,
                region: String?, guestCount: Int?,
            ) = SupplierSearchResponse(properties = emptyList())
        }
    }
}
```

### 타임아웃 설정

```kotlin
@Configuration
class SupplierFeignConfig {
    @Bean
    fun options() = Request.Options(
        1, TimeUnit.SECONDS,    // Connect timeout: 1초
        3, TimeUnit.SECONDS,    // Read timeout: 3초
        true,
    )
}
```

### 규칙

| 규칙 | 이유 |
|------|------|
| Connect 1초 + Read 3초 타임아웃 | Supplier 지연이 전체 응답에 영향 금지 |
| 실패 시 빈 리스트 반환 | 자사 검색 결과에는 영향 없어야 함 |
| 모든 호출 로깅 (성공/실패/응답시간) | 운영 모니터링 |

## Mock Supplier (개발/테스트)

실제 Supplier API가 없으므로 Mock을 제공한다.

```kotlin
@Profile("local")
@RestController
@RequestMapping("/mock/supplier")
class SupplierMockController {

    @GetMapping("/properties/search")
    fun search(
        @RequestParam checkIn: LocalDate,
        @RequestParam checkOut: LocalDate,
        @RequestParam(required = false) region: String?,
        @RequestParam(required = false) guestCount: Int?,
    ): SupplierSearchResponse {
        return SupplierSearchResponse(
            properties = generateMockProperties(checkIn, checkOut)
        )
    }
}
```

테스트에서는 WireMock 사용을 권장한다.
