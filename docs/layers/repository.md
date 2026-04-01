# Repository 레이어 구현 가이드

이 문서는 `{module}/repository/` 패키지 하위의 모든 코드에 적용된다.

## 역할

- 데이터 접근 추상화
- JPA Repository 인터페이스 정의
- 커스텀 쿼리 작성
- 비관적/낙관적 락 쿼리 정의

## 의존 규칙

**허용하는 import:**
- 같은 모듈의 `domain` 패키지 (Entity 참조)
- Spring Data JPA (`JpaRepository`, `@Query`, `@Lock` 등)
- `org.springframework.data.domain.Pageable`, `Page`

**금지하는 import:**
- `..controller..`, `..service..` — 역방향 의존
- 다른 모듈의 `domain` 또는 `repository` — 모듈 간 직접 참조 금지

## Repository 작성 패턴

```kotlin
interface AccommodationRepository : JpaRepository<Accommodation, Long> {

    fun findByPartnerId(partnerId: Long): List<Accommodation>

    fun findByStatusAndRegion(
        status: AccommodationStatus,
        region: String,
        pageable: Pageable,
    ): Page<Accommodation>

    @Query("""
        SELECT a FROM Accommodation a
        WHERE a.status = :status
          AND (:region IS NULL OR a.region = :region)
          AND (:type IS NULL OR a.type = :type)
    """)
    fun search(
        @Param("status") status: AccommodationStatus,
        @Param("region") region: String?,
        @Param("type") type: AccommodationType?,
        pageable: Pageable,
    ): Page<Accommodation>
}
```

### 핵심 원칙

1. **인터페이스만 정의** — 구현은 Spring Data JPA가 제공
2. **메서드 네이밍**: Spring Data 쿼리 메서드 네이밍 컨벤션 (`findBy...`, `countBy...`, `existsBy...`)
3. **복잡한 쿼리는 `@Query`** — JPQL 또는 네이티브 쿼리. 메서드 이름이 길어지면 `@Query`로 전환
4. **파라미터는 `@Param`** — JPQL에서 `:paramName`으로 참조

## 인덱스 전략

각 Entity에 필요한 인덱스를 `@Table`에 정의한다.

```kotlin
@Entity
@Table(
    name = "room_rates",
    indexes = [
        Index(name = "idx_room_rate_room_date", columnList = "room_id, date"),
    ]
)
class RoomRate(...)

@Entity
@Table(
    name = "room_inventories",
    indexes = [
        Index(name = "idx_room_inventory_room_date", columnList = "room_id, date"),
    ]
)
class RoomInventory(...)
```

### 반드시 복합 인덱스를 설정해야 하는 테이블

| 테이블 | 인덱스 | 이유 |
|--------|--------|------|
| `room_rates` | `(room_id, date)` | 검색 시 날짜 범위로 요금 집계 |
| `room_inventories` | `(room_id, date)` | 재고 조회 및 FOR UPDATE 성능 |
| `accommodations` | `(status, region)` | 검색 필터링 |
| `bookings` | `(guest_id, status)` | 고객별 예약 조회 |

## 비관적 락 쿼리

재고 차감 시 반드시 비관적 락을 사용한다. 상세 전략은 `docs/modules/inventory.md` 참조.

```kotlin
interface RoomInventoryRepository : JpaRepository<RoomInventory, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT ri FROM RoomInventory ri
        WHERE ri.roomId = :roomId
          AND ri.date >= :checkIn
          AND ri.date < :checkOut
        ORDER BY ri.roomId, ri.date
    """)
    fun findByRoomIdAndDateRangeForUpdate(
        @Param("roomId") roomId: Long,
        @Param("checkIn") checkIn: LocalDate,
        @Param("checkOut") checkOut: LocalDate,
    ): List<RoomInventory>
}
```

**주의:**
- `ORDER BY ri.roomId, ri.date` — 데드락 방지 (항상 같은 순서로 잠금 획득)
- `date >= :checkIn AND date < :checkOut` — 체크아웃 날짜는 미포함 (1박 = 체크인 날짜만 재고 차감)

## 검색 집계 쿼리

N+1을 방지하기 위해 한 번의 쿼리로 숙소 + 요금 + 재고를 조회한다.

```kotlin
@Query("""
    SELECT NEW com.ota.search.dto.SearchResult(
        a.id, a.name, a.type, r.id, r.name,
        SUM(rr.price), MIN(ri.availableCount)
    )
    FROM Accommodation a
    JOIN Room r ON r.accommodationId = a.id
    JOIN RoomRate rr ON rr.roomId = r.id
        AND rr.date >= :checkIn AND rr.date < :checkOut
    JOIN RoomInventory ri ON ri.roomId = r.id
        AND ri.date >= :checkIn AND ri.date < :checkOut
    WHERE a.status = 'APPROVED'
      AND (:region IS NULL OR a.region = :region)
      AND (:guestCount IS NULL OR r.maxOccupancy >= :guestCount)
    GROUP BY a.id, a.name, a.type, r.id, r.name
    HAVING MIN(ri.availableCount) >= 1
""")
fun searchWithAvailability(
    @Param("checkIn") checkIn: LocalDate,
    @Param("checkOut") checkOut: LocalDate,
    @Param("region") region: String?,
    @Param("guestCount") guestCount: Int?,
    pageable: Pageable,
): Page<SearchResult>
```
