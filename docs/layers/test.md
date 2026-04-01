# 테스트 구현 가이드

## 원칙

- **단위 테스트는 TDD로 작성한다**: 테스트를 먼저 작성하고, 그 테스트를 통과하는 코드를 구현한다.
  - RED: 실패하는 테스트 작성
  - GREEN: 테스트를 통과하는 최소한의 코드 작성
  - REFACTOR: 중복 제거, 구조 개선
  - TDD는 빠른 피드백이 가능한 단위 테스트에 적용한다. 통합 테스트, 동시성 테스트, 성능 테스트는 TDD 대상이 아니다.
- 통합 테스트, 동시성 테스트, 성능 테스트는 기능 구현 후 해당 흐름을 검증하기 위해 작성한다.

## 테스트 종류와 대상

### 1. 단위 테스트 (Unit Test)

**대상**: domain 엔티티의 비즈니스 로직, service의 핵심 로직

```kotlin
// domain 단위 테스트: 외부 의존 없이 엔티티 메서드만 검증
class BookingTest {

    @Test
    fun `CONFIRMED 상태에서 취소할 수 있다`() {
        val booking = createBooking(status = BookingStatus.CONFIRMED)

        booking.cancel()

        assertThat(booking.status).isEqualTo(BookingStatus.CANCELLED)
    }

    @Test
    fun `CANCELLED 상태에서 취소하면 예외가 발생한다`() {
        val booking = createBooking(status = BookingStatus.CANCELLED)

        assertThrows<IllegalArgumentException> { booking.cancel() }
    }
}
```

**규칙:**
- 외부 의존(DB, Spring Context)을 사용하지 않는다
- 실행 속도가 빠르다 (밀리초 단위)
- 엔티티의 상태 전이, 유효성 검증, 비즈니스 규칙을 검증한다
- Service 단위 테스트에서 다른 모듈의 Service는 mock 처리한다

### 2. 통합 테스트 (Integration Test)

**대상**: API 엔드포인트, 데이터 접근, 여러 레이어를 걸친 흐름

```kotlin
// API 통합 테스트: 실제 Spring Context + DB
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class BookingIntegrationTest {

    @Autowired
    lateinit var restTemplate: TestRestTemplate

    @Test
    fun `예약 생성 시 재고가 차감된다`() {
        // given: 숙소, 객실, 재고가 설정된 상태

        // when: 예약 API 호출
        val response = restTemplate.postForEntity("/api/bookings", request, ApiResponse::class.java)

        // then: 예약 성공 + 재고 차감 확인
        assertThat(response.statusCode).isEqualTo(HttpStatus.CREATED)
    }
}
```

**규칙:**
- `@SpringBootTest`로 실제 애플리케이션 컨텍스트를 띄운다
- 실제 PostgreSQL(Docker Compose)을 사용한다
- 테스트 간 데이터 격리: `@Transactional` 롤백 또는 테스트 전 데이터 초기화
- API 요청/응답 형식(ApiResponse 래퍼)까지 검증한다

### 3. 동시성 테스트

**대상**: 재고 차감 시 동시 요청 처리

```kotlin
@SpringBootTest
class InventoryConcurrencyTest {

    @Test
    fun `동시에 같은 재고를 예약하면 하나만 성공한다`() {
        // given: 재고 1개
        val threadCount = 10
        val latch = CountDownLatch(threadCount)
        val successCount = AtomicInteger(0)
        val failCount = AtomicInteger(0)

        // when: 10개 스레드가 동시에 예약 시도
        repeat(threadCount) {
            Thread {
                try {
                    bookingService.createBooking(...)
                    successCount.incrementAndGet()
                } catch (e: Exception) {
                    failCount.incrementAndGet()
                } finally {
                    latch.countDown()
                }
            }.start()
        }
        latch.await()

        // then: 1개만 성공, 9개 실패
        assertThat(successCount.get()).isEqualTo(1)
        assertThat(failCount.get()).isEqualTo(9)
    }
}
```

**규칙:**
- 실제 PostgreSQL을 사용한다 (H2는 `SELECT FOR UPDATE` 동작이 다름)
- `@Transactional`을 테스트에 붙이지 않는다 (각 스레드가 별도 트랜잭션을 가져야 함)
- `CountDownLatch` 또는 `ExecutorService`로 동시 실행을 보장한다

### 4. 아키텍처 테스트

**대상**: 레이어 간 의존 규칙

이미 `ArchitectureTest.kt`에 구현되어 있다. 새로운 아키텍처 규칙이 추가되면 여기에 테스트를 추가한다.

## 파일 위치와 네이밍

```
src/test/kotlin/com/ota/
├── architecture/
│   └── ArchitectureTest.kt              # 아키텍처 규칙 테스트
├── booking/
│   ├── domain/
│   │   └── BookingTest.kt               # 단위 테스트
│   ├── service/
│   │   └── BookingServiceTest.kt        # 서비스 단위 테스트 (mock)
│   └── BookingIntegrationTest.kt        # 통합 테스트
├── inventory/
│   ├── domain/
│   │   └── RoomInventoryTest.kt
│   ├── service/
│   │   └── InventoryServiceTest.kt
│   └── InventoryConcurrencyTest.kt      # 동시성 테스트
└── ...
```

### 네이밍 규칙

- 단위 테스트: `{ClassName}Test.kt` — 테스트 대상과 같은 패키지에 위치
- 통합 테스트: `{Module}IntegrationTest.kt` — 모듈 패키지 루트에 위치
- 동시성 테스트: `{Module}ConcurrencyTest.kt` — 모듈 패키지 루트에 위치
- 메서드 이름: 백틱 한글로 행위를 서술 (e.g., `` `CONFIRMED 상태에서 취소할 수 있다` ``)

## 테스트 작성 패턴

### Given-When-Then

```kotlin
@Test
fun `숙소 검색 시 재고 없는 숙소는 제외된다`() {
    // given: 숙소 A(재고 있음), 숙소 B(재고 없음) 설정

    // when: 검색 API 호출

    // then: 숙소 A만 반환
}
```

### 테스트 데이터 생성

테스트용 Entity 생성은 팩토리 함수를 사용한다. 테스트마다 생성자를 직접 호출하지 않는다.

```kotlin
// src/test/kotlin/com/ota/fixture/BookingFixture.kt
fun createBooking(
    guestId: Long = 1L,
    roomId: Long = 1L,
    status: BookingStatus = BookingStatus.CONFIRMED,
    checkIn: LocalDate = LocalDate.now().plusDays(1),
    checkOut: LocalDate = LocalDate.now().plusDays(2),
) = Booking(
    guestId = guestId,
    roomId = roomId,
    accommodationId = 1L,
    checkIn = checkIn,
    checkOut = checkOut,
    guestCount = 2,
    totalPrice = BigDecimal("100000"),
    status = status,
    bookingNumber = "TEST0001",
)
```

