# 모듈 간 의존 관계

## 전체 모듈 소통 다이어그램

```mermaid
graph LR
    subgraph Extranet
        PARTNER[partner] --> ACCOMMODATION[accommodation]
        ACCOMMODATION --> ROOM[room]
        ROOM --> RATE[rate]
        ROOM --> INVENTORY[inventory]
    end

    subgraph 고객
        GUEST[guest]
        BOOKING[booking]
        SEARCH[search]
        PAYMENT[payment]
    end

    SUPPLIER[supplier] --> SEARCH

    BOOKING --> GUEST
    BOOKING --> ROOM
    BOOKING --> INVENTORY
    BOOKING -.-> RATE
    BOOKING --> PAYMENT
    PAYMENT -.->|PaymentCompletedEvent| BOOKING
    BOOKING -.->|BookingCancelledEvent| PAYMENT
    SEARCH -.-> ACCOMMODATION
    SEARCH -.-> ROOM
    SEARCH -.-> RATE
    SEARCH -.-> INVENTORY

    style BOOKING fill:#ffe0b2,stroke:#e65100
    style SEARCH fill:#e3f2fd,stroke:#1565c0
    style SUPPLIER fill:#e8f5e9,stroke:#2e7d32
    style INVENTORY fill:#fce4ec,stroke:#c62828
    style PAYMENT fill:#f3e5f5,stroke:#7b1fa2
```

> 실선(→) = Service 호출 &nbsp;|&nbsp; 점선(-.->)  = Repository 읽기 전용 조회 또는 이벤트

## 의존 방향 규칙

| 유형 | 화살표 | 설명 |
|------|--------|------|
| 실선 (`→`) | Service → Service | 다른 모듈의 Service 호출 (표준 패턴) |
| 점선 (`-.->`) | Service → Repository | 다른 모듈의 Repository 직접 조회 (search, booking 한정) |

## 모듈별 역할과 의존

### Extranet 계층 (파트너 → 숙소 → 객실 → 요금/재고)

```mermaid
graph LR
    P[Partner] --> A[Accommodation] --> R[Room]
    R --> RATE[Rate]
    R --> INV[Inventory]
```

소유권 검증 체인: `Rate/Inventory → Room.findById() → Accommodation.verifyOwnership(partnerId)`

### Booking + Payment 오케스트레이션

```mermaid
sequenceDiagram
    participant C as Client
    participant BC as BookingController
    participant BS as BookingService
    participant IS as InventoryService
    participant PS as PaymentService
    participant BEL as BookingEventListener

    C->>BC: POST /api/bookings
    BC->>BS: createBooking(guestId, command)
    BS->>IS: decreaseStock(roomId, checkIn, checkOut)
    Note over IS: SELECT ... FOR UPDATE<br/>비관적 락으로 재고 선점
    BS->>PS: createPayment(bookingId, amount)
    BS-->>BC: Booking (PENDING)
    BC-->>C: 201 Created

    Note over C: 결제 진행

    C->>PS: POST /api/payments/{bookingId}/complete
    PS->>PS: payment.complete()
    PS-->>PS: PaymentCompletedEvent 발행

    Note over PS,BEL: @TransactionalEventListener(AFTER_COMMIT)
    BEL->>BS: confirmBooking(bookingId)
    BS->>BS: booking.confirm() → CONFIRMED
```

### Search 읽기 전용 조합

```mermaid
sequenceDiagram
    participant C as Client
    participant SC as SearchController
    participant SS as SearchService
    participant SQR as SearchQueryRepository
    participant SUP as SupplierClient

    C->>SC: GET /api/accommodations/search
    SC->>SS: search(command, pageable)

    par 자사 DB 검색
        SS->>SQR: searchWithAvailability(...)
        Note over SQR: Accommodation + Room + Rate + Inventory<br/>4테이블 JOIN
    and Supplier 검색
        SS->>SUP: searchProperties(...)
        Note over SUP: 3초 타임아웃<br/>실패 시 빈 결과
    end

    SS-->>SC: 자사 + Supplier 결과 병합
    SC-->>C: 200 OK
```

## 설계 원칙

1. **모듈 간 참조는 ID(Long)로만** — JPA 연관(@ManyToOne) 금지
2. **Service → Service 호출이 기본** — Repository 직접 접근은 search에만 허용
3. **search의 Repository 직접 접근 근거** — 검색은 4개 테이블(Accommodation, Room, Rate, Inventory)을 단일 JOIN 쿼리로 조회해야 성능 요건을 충족한다. Service 체인으로는 N+1 쿼리가 발생하고, 각 모듈 Service에 검색 전용 메서드를 추가하면 모듈의 책임이 오염된다. 읽기 전용 조합 모듈이므로 데이터 무결성에 영향 없음
4. **search는 읽기 전용** — 쓰기 연산, 비관적 락 사용 금지
5. **supplier는 장애 격리** — 실패해도 자사 결과에 영향 없음
6. **booking이 트랜잭션 허브** — 재고 차감은 반드시 InventoryService를 통해 수행 (비관적 락 보장)
7. **순환 의존 금지** — 모듈 A → B, B → A 양방향 호출 금지. 양방향 통신이 필요하면 이벤트로 끊는다 (예: Booking ↔ Payment는 이벤트 기반)

## 확장 방향: 검색 모듈 분리

현재 search는 다른 모듈의 Repository를 직접 JOIN 조회한다. 단일 DB 모놀리스에서는 합리적이나, 트래픽 증가 시 읽기/쓰기 경합과 모듈 경계 침투가 문제된다.

```mermaid
graph LR
    subgraph 쓰기 경로
        EXTRANET[Extranet 모듈] --> DB[(운영 DB)]
        BOOKING[Booking] --> DB
    end

    DB -->|CDC| SYNC[동기화 파이프라인<br/>Debezium 등]
    SYNC --> SEARCH_DB[(검색 전용 저장소<br/>Elasticsearch / 읽기 DB)]

    subgraph 읽기 경로
        SEARCH[Search 모듈] --> SEARCH_DB
        SEARCH --> SUPPLIER[Supplier]
    end

    style SEARCH_DB fill:#e3f2fd,stroke:#1565c0
    style DB fill:#fff3e0,stroke:#e65100
```

현재 search 모듈이 자체 Entity 없이 읽기 전용으로 설계된 덕분에, SearchService의 인터페이스(입력: SearchCommand, 출력: UnifiedSearchResult)를 유지한 채 내부 구현만 교체하면 된다. 상세는 [search.md](../modules/search.md)의 "확장 방향" 섹션 참조.
