# Inventory 모듈 구현 가이드

이 문서는 `com.ota.inventory` 패키지 하위의 모든 코드에 적용된다.

## 역할

날짜별 객실 판매 가능 수량(재고)을 관리한다. **동시성 제어의 핵심 지점**이다.

## 패키지 구조 (표준 레이어)

```
inventory/
├── domain/
│   └── RoomInventory.kt
├── service/
│   └── InventoryService.kt
└── repository/
    └── RoomInventoryRepository.kt
```

controller는 없다. 재고 설정은 Extranet(accommodation 모듈)을 통해, 재고 차감은 BookingService를 통해 이루어진다.

## Entity

```kotlin
@Entity
@Table(
    name = "room_inventories",
    indexes = [Index(name = "idx_inventory_room_date", columnList = "room_id, date")],
    uniqueConstraints = [UniqueConstraint(columnNames = ["room_id", "date"])]
)
class RoomInventory(
    // ...
    val roomId: Long,            // Room 엔티티 ID 참조 (Entity 참조 아님)
    val date: LocalDate,
    var totalCount: Int,         // 파트너가 설정한 총 객실 수
    var availableCount: Int,     // 현재 예약 가능한 객실 수
) {
    fun decrease() {
        require(availableCount > 0) { "재고가 없습니다. roomId=$roomId, date=$date" }
        availableCount--
    }

    fun increase() {
        require(availableCount < totalCount) { "재고가 이미 최대입니다." }
        availableCount++
    }
}
```

## 동시성 제어: 비관적 락

### 재고 차감 (예약 시)

```kotlin
@Service
class InventoryService(
    private val inventoryRepository: RoomInventoryRepository,
) {
    /**
     * 예약 시 재고 차감. 반드시 트랜잭션 내에서 호출되어야 한다.
     * BookingService.createBooking()의 트랜잭션에 참여한다.
     */
    @Transactional
    fun decreaseStock(roomId: Long, checkIn: LocalDate, checkOut: LocalDate) {
        // 1. FOR UPDATE로 행 잠금 (ORDER BY room_id, date — 데드락 방지)
        val inventories = inventoryRepository.findByRoomIdAndDateRangeForUpdate(
            roomId, checkIn, checkOut
        )

        // 2. 전 기간 재고 존재 여부 확인
        val expectedDays = ChronoUnit.DAYS.between(checkIn, checkOut).toInt()
        require(inventories.size == expectedDays) {
            "요금 또는 재고가 설정되지 않은 날짜가 있습니다."
        }

        // 3. 각 날짜의 재고 차감 (Entity 메서드 호출)
        inventories.forEach { it.decrease() }
    }
}
```

### 핵심 규칙

| 규칙 | 이유 |
|------|------|
| `@Lock(PESSIMISTIC_WRITE)` 필수 | 동시 예약 시 초과 판매 방지 |
| `ORDER BY roomId, date ASC` | 데드락 방지 (모든 트랜잭션이 같은 순서로 잠금) |
| Entity 메서드로 차감 (`decrease()`) | 불변식 보호 (`availableCount >= 0`) |
| `date >= checkIn AND date < checkOut` | 체크아웃 날짜는 미포함 (1박 = 체크인 날짜만) |

### 재고 복구 (취소 시)

```kotlin
@Transactional
fun restoreStock(roomId: Long, checkIn: LocalDate, checkOut: LocalDate) {
    // 복구는 비관적 락 불필요 — 증가 연산은 초과 판매를 유발하지 않음
    val inventories = inventoryRepository.findByRoomIdAndDateRange(roomId, checkIn, checkOut)
    inventories.forEach { it.increase() }
}
```

### 재고 일괄 설정 (파트너)

```kotlin
@Transactional
fun setInventory(roomId: Long, startDate: LocalDate, endDate: LocalDate, totalCount: Int) {
    var date = startDate
    while (date < endDate) {
        val inventory = inventoryRepository.findByRoomIdAndDate(roomId, date)
            ?: RoomInventory(roomId = roomId, date = date, totalCount = 0, availableCount = 0)

        inventory.totalCount = totalCount
        inventory.availableCount = totalCount  // 기존 예약 없는 경우
        inventoryRepository.save(inventory)
        date = date.plusDays(1)
    }
}
```

## 데드락 방지 상세

```
# 데드락 시나리오 (방지 전)
TX A: LOCK(room=1, 4/10) → LOCK(room=1, 4/11)
TX B: LOCK(room=1, 4/11) → LOCK(room=1, 4/10)  → 서로 대기 → DEADLOCK

# 방지 후: 모두 (room_id, date) 오름차순
TX A: LOCK(room=1, 4/10) → LOCK(room=1, 4/11)
TX B: LOCK(room=1, 4/10) → (대기) → LOCK(room=1, 4/11)  → OK
```
