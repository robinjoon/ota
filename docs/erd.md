# ERD (Entity Relationship Diagram)

```mermaid
erDiagram
    partners {
        bigint id PK
        varchar business_name
        varchar contact_name
        varchar email UK
        varchar phone
        varchar status "ACTIVE | INACTIVE"
        timestamp created_at
        timestamp updated_at
    }

    accommodations {
        bigint id PK
        varchar name
        varchar type "HOTEL | PENSION | MOTEL | RESORT | GUESTHOUSE"
        varchar region
        varchar address
        varchar description
        bigint partner_id FK
        varchar status "ACTIVE | INACTIVE"
        timestamp created_at
        timestamp updated_at
    }

    rooms {
        bigint id PK
        varchar name
        bigint accommodation_id FK
        int standard_occupancy
        int max_occupancy
        varchar bed_type "SINGLE | DOUBLE | TWIN | QUEEN | KING"
        varchar description
        timestamp created_at
        timestamp updated_at
    }

    room_rates {
        bigint id PK
        bigint room_id FK
        date date
        decimal price
        timestamp created_at
        timestamp updated_at
    }

    room_inventories {
        bigint id PK
        bigint room_id FK
        date date
        int total_count
        int available_count
        timestamp created_at
        timestamp updated_at
    }

    guests {
        bigint id PK
        varchar name
        varchar email UK
        varchar phone
        timestamp created_at
        timestamp updated_at
    }

    bookings {
        bigint id PK
        bigint guest_id FK
        bigint room_id FK
        bigint accommodation_id FK
        date check_in
        date check_out
        int guest_count
        decimal total_price
        varchar status "PENDING | CONFIRMED | CANCELLED | COMPLETED"
        varchar booking_number UK
        timestamp created_at
        timestamp updated_at
    }

    payments {
        bigint id PK
        bigint booking_id FK
        decimal amount
        varchar status "PENDING | COMPLETED | CANCELLED | REFUNDED"
        bigint version "낙관적 락 (@Version)"
        timestamp created_at
        timestamp updated_at
    }

    partners ||--o{ accommodations : "등록"
    accommodations ||--o{ rooms : "보유"
    rooms ||--o{ room_rates : "날짜별 요금"
    rooms ||--o{ room_inventories : "날짜별 재고"
    guests ||--o{ bookings : "예약"
    rooms ||--o{ bookings : "예약 대상"
    accommodations ||--o{ bookings : "예약 대상"
    bookings ||--|| payments : "결제"
```

## 인덱스 전략

| 테이블 | 인덱스 | 컬럼 | 용도 |
|--------|--------|------|------|
| accommodations | idx_accommodation_status_region | (status, region) | 검색 필터링 |
| rooms | idx_room_accommodation | (accommodation_id) | 숙소별 객실 조회 |
| room_rates | uk_room_rate_room_date | (room_id, date) UNIQUE | 날짜별 요금 조회 + 중복 방지 |
| room_inventories | uk_room_inventory_room_date | (room_id, date) UNIQUE | 날짜별 재고 조회 + 중복 방지 + FOR UPDATE |
| bookings | idx_booking_guest_status | (guest_id, status) | 고객별 예약 조회 |
| bookings | idx_booking_status_created | (status, created_at) | 미결제 예약 만료 배치 조회 |
| payments | uk_payment_booking | (booking_id) UNIQUE | 예약당 결제 1건 |

## 모듈 간 참조 규칙

모든 엔티티 간 참조는 **ID(Long)로만** 수행한다. JPA `@ManyToOne`/`@OneToMany` 연관을 사용하지 않는다.

```
Booking.roomId: Long          (Room 참조)
Booking.guestId: Long         (Guest 참조)
Booking.accommodationId: Long (Accommodation 참조)
Payment.bookingId: Long         (Booking 참조)
Accommodation.partnerId: Long (Partner 참조)
Room.accommodationId: Long    (Accommodation 참조)
RoomRate.roomId: Long         (Room 참조)
RoomInventory.roomId: Long    (Room 참조)
```

이는 모듈러 모놀리스 아키텍처에서 모듈 간 결합을 최소화하기 위한 설계이다. 향후 MSA 전환 시 서비스 간 독립 DB 분리가 용이하다.
