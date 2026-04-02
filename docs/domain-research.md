# OTA 숙박 플랫폼 도메인 리서치

## 1. OTA 비즈니스 모델 분석

OTA(Online Travel Agency)는 숙소 공급자와 고객을 연결하는 중개 플랫폼이다.
핵심 가치는 **다양한 숙소를 한 곳에서 검색·비교·예약**할 수 있게 하는 것이다.

### 이해관계자

| 이해관계자 | 역할 | 사용 시스템 |
|-----------|------|-----------|
| **숙소 파트너** | 숙소 정보 등록, 요금·재고 관리, 예약 확인 | Extranet (파트너 센터) |
| **고객 (Guest)** | 숙소 검색, 요금 비교, 예약·취소 | 고객 서비스 (앱/웹) |
| **운영자 (Admin)** | 숙소 승인, 예약 분쟁 처리, 파트너 관리, 모니터링 | Admin 시스템 |
| **외부 공급사 (Supplier)** | 자사 숙소 재고를 API로 제공 | Supplier 연동 인터페이스 |

### 핵심 비즈니스 흐름

```
[파트너] 숙소·객실 등록 → 요금·재고 설정
                                    ↓
[고객]   숙소 검색 (자사 + Supplier 통합) → 요금 조회 → 예약 → (취소)
                                    ↓
[시스템]  재고 차감 ← 동시성 제어 → 재고 복구 (취소 시)
                                    ↓
[Admin]  예약 모니터링, 파트너 관리, 분쟁 처리
```

---

## 2. 실제 OTA 서비스의 도메인 구조 조사

도메인을 식별하기 전에, 실제 OTA 서비스들이 어떤 도메인 구조를 사용하는지 조사했다.

### Booking.com Connectivity API

Booking.com의 파트너 연동 API는 다음과 같은 도메인 구조를 갖는다:

- **Property (숙소)**: 호텔, 펜션 등 숙박 시설 단위
- **Room Type (객실 유형)**: 숙소 내의 객실 카테고리 (더블, 스위트 등). 물리적 객실 번호가 아닌 "유형"
- **Rate Plan (요금 정책)**: 가격 구조와 조건 (유연 요금, 환불 불가 요금 등)
- **Roomrate**: Room Type + Rate Plan + 조건(정책)의 조합. 숙소당 최대 400개
- **Inventory (재고)**: Room Type별 날짜별 판매 가능 객실 수 (`roomstosell`)
- **Rate (가격)**: Room Type별 날짜별 가격. 인원 기반 가격, 연박 기반 가격 등 다양한 가격 유형 지원

핵심 구조: **Property → Room Type → (Rate Plan + Inventory가 별도로 관리)**. Booking.com은 재고와 요금을 명시적으로 분리하도록 가이드한다:

- `rooms_to_sell`(재고)과 `rate`(가격)을 별도로 업데이트: "Keep `roomstosell` and `rate` separate. If your request includes both `roomstosell` and `rate`, we recommend putting each in its own `room` element."
- 재고는 Room Type 전체에 적용되고, 가격은 Rate별로 적용: "`roomstosell` applies to the room as a whole, and not to an individual `rate`."
- Roomrate는 Room Type + Rate Plan + 조건의 조합이며 숙소당 최대 400개: "A roomrate is a unique combination of room type, rate plan and conditions."

![Booking.com - Managing Roomrates](images/booking-managing-roomrates.png)

![Booking.com - Keep roomstosell and rate separate](images/booking-keep-roomstosell-rate-separate.png)

> 출처: [Booking.com - Managing Roomrates](https://developers.booking.com/connectivity/docs/room-type-and-rate-plan-management/managing-roomrates), [Booking.com - Create or update inventory, rates and restrictions](https://developers.booking.com/connectivity/docs/b_xml-availability)

### Agoda Partner API

Agoda의 파트너 시스템(YCS)도 유사한 구조를 따른다:

- **Property**: 숙박 시설
- **Room Type**: 객실 유형 (호텔은 여러 개, Agoda Homes는 1개)
- **Rate Plan**: 요금 정책 (호텔은 여러 개, Homes는 1개)
- **Availability**: Room Type별 날짜별 판매 가능 객실 수
- **Rate**: Rate Plan별 날짜별 가격

파트너가 YCS의 Calendar 또는 Availability Center에서 Room Type별로 Availability(판매 가능 객실 수)와 Rate Plan별 가격을 **별도 필드로** 설정한다. "For each room type, edit the number of rooms available in Availability per day. For each rate plan, enter the rate."

![Agoda YCS - Rates and Availability 설정 가이드](images/agoda-ycs-rates-availability.png)

> 출처: [Agoda Partner Hub - How do I update my rates and availability with the Calendar?](https://partnerhub.agoda.com/how-do-i-manage-my-availability/), [How do I create a rate plan?](https://partnerhub.agoda.com/how-can-i-manage-my-rate-plans/)

### 업계 공통 패턴

호텔 예약 시스템 아키텍처를 다룬 여러 자료에서 공통적으로 확인되는 패턴:

- **고객은 Room Type을 예약하고, 물리적 객실은 체크인 시 배정된다**: "guests book room types, not specific room numbers, and you assign the actual room later (often at check-in)"
- **각 도메인은 DB를 공유하지 않고, API와 이벤트로 통신해야 한다**: "These domains should not share databases. Instead, they should expose clear APIs and communicate with each other using events and commands."
- **예약(Booking)과 재고(Inventory)는 독립 서비스로 분리한다**: Hotel Listing Service, Hotel Room Inventory Service, Reservation/Booking Service가 각각 별도 DB를 갖는 구조

![Room vs Room Type 구분](images/industry-room-vs-roomtype.png)

![도메인 간 DB 분리 원칙](images/industry-domains-separate-db.png)

![Hotel Booking System Architecture](images/industry-hotel-booking-architecture.png)

> 출처: [Scalable Hotel Inventory System Architecture](https://developersvoice.com/blog/practical-design/scalable-hotel-inventory-system-architecture/), [System Design: Hotel Booking OTA](https://medium.com/@ankit.vashishta/system-design-hotel-booking-ota-like-booking-com-makemytrip-expedia-airbnb-etc-6e5d26e05d9e)

---

## 3. 도메인 식별

위 조사 결과를 바탕으로, 다음 도메인을 식별했다.

### 3-1. 핵심 도메인 (Core Domain)

이 프로젝트의 경쟁력과 직결되는 도메인. 반드시 구현해야 한다.

#### Accommodation (숙소)

숙소 파트너가 등록하는 숙박 시설의 기본 정보를 관리한다.

- **주요 속성**: 이름, 유형(호텔/펜션/모텔/리조트/게스트하우스), 주소(시도/시군구/상세주소), 설명, 편의시설, 대표 이미지, 상태(대기/승인/비활성)
- **비즈니스 규칙**:
  - 숙소는 반드시 하나의 파트너에 속한다
  - 숙소 상태가 APPROVED여야 고객에게 노출된다
  - 하나의 숙소는 여러 객실 유형을 가진다

#### Room (객실)

숙소 내의 객실 유형을 정의한다. 실제 물리적 객실이 아니라 "유형"이다.

- **주요 속성**: 이름, 기준 인원, 최대 인원, 침대 유형, 설명, 객실 편의시설
- **비즈니스 규칙**:
  - 하나의 숙소에 여러 객실 유형 존재
  - 각 객실 유형은 날짜별로 독립적인 요금과 재고를 갖는다

#### Inventory (재고)

날짜별 객실 판매 가능 수를 관리한다. **동시성 제어의 핵심 지점**이다.

- **주요 속성**: 객실 유형 ID, 날짜, 총 객실 수(total_count), 잔여 객실 수(available_count)
- **비즈니스 규칙**:
  - 예약 시 해당 날짜 범위의 모든 날에 대해 available_count >= 1 이어야 함
  - 예약 확정 시 available_count 차감, 취소 시 복구
  - **동일 재고에 대한 동시 요청 → 비관적 락(SELECT FOR UPDATE) 필요**
  - 파트너가 직접 날짜별 재고 수량을 설정

#### Rate (요금)

날짜별 객실 요금을 관리한다. **대규모 동시 조회 대응**이 필요한 도메인이다.

- **주요 속성**: 객실 유형 ID, 날짜, 가격(원 단위)
- **비즈니스 규칙**:
  - 파트너가 날짜 범위로 일괄 설정 가능
  - 고객에게는 체크인~체크아웃 기간의 총 합계 요금으로 표시
  - 요금 미설정 날짜가 포함되면 해당 숙소는 검색 결과에서 제외
  - 읽기 빈도가 압도적으로 높음 → 캐싱 전략 고려

#### Booking (예약)

고객의 숙소 예약 생명주기를 관리한다.

- **주요 속성**: 고객 ID, 객실 유형 ID, 체크인/아웃 날짜, 투숙 인원, 총 결제 금액, 상태, 예약번호
- **상태 흐름**: `PENDING → CONFIRMED → COMPLETED` 또는 `CONFIRMED → CANCELLED`
- **비즈니스 규칙**:
  - 예약 생성 시 재고 차감이 원자적으로 이루어져야 함
  - 취소 시 재고 복구
  - 체크인 날짜 이전까지만 취소 가능

### 3-2. 지원 도메인 (Supporting Domain)

핵심 도메인을 보조하는 도메인. 기본적인 CRUD 수준으로 구현한다.

#### Partner (파트너)

숙소를 등록·관리하는 사업자. Extranet 시스템의 사용자.

- **주요 속성**: 사업자명, 연락처, 이메일, 상태(활성/비활성)
- **비즈니스 규칙**: 승인된 파트너만 숙소 등록 가능

#### Guest (고객)

숙소를 검색·예약하는 최종 사용자.

- **주요 속성**: 이름, 이메일, 연락처
- **비즈니스 규칙**: 인증된 고객만 예약 가능 (현재 범위에서는 간소화)

### 3-3. 외부 연동 도메인 (External Integration)

#### Supplier (외부 공급사)

외부 숙소 공급사의 상품을 자사 플랫폼에 통합한다.

- **연동 방식**: REST API (OpenFeign)
- **핵심 과제**: 외부 모델을 자사 모델로 변환 (Anti-Corruption Layer)
- **비즈니스 규칙**:
  - 외부 숙소는 자사 숙소와 동일한 검색 결과에 통합 노출
  - 외부 숙소 예약은 Supplier API를 통해 처리
  - Supplier 장애 시 자사 숙소 검색에는 영향 없어야 함 (Circuit Breaker 패턴)

---

## 4. 도메인 분리 근거

각 도메인을 별도 모듈로 분리한 이유를 기술한다. 실제 OTA 서비스의 구조 조사(섹션 2)를 근거로 한다.
구현 과정에서 판단이 달라지면 Progress Journal에 변경 이유를 기록한다.

### Accommodation ↔ Room 분리

Booking.com, Agoda 모두 Property(숙소)와 Room Type(객실 유형)을 별도 엔티티로 관리한다. Booking.com에서는 `OTA_HotelInvNotif`로 Room Type을, `OTA_HotelRatePlanNotif`로 Rate Plan을 별도 생성한다.

하나의 숙소에 여러 객실 유형이 있고, 객실은 자체적인 속성(인원, 침대 유형, 편의시설)을 갖는다. 숙소 정보 변경(이름, 주소)과 객실 유형 변경(추가/삭제)은 독립적인 사유로 발생한다.

또한 업계에서 "고객은 객실 유형을 예약하고, 물리적 객실은 체크인 시 배정된다"는 것이 표준이다. Room은 물리적 방이 아닌 **유형**이다.

### Room ↔ Inventory / Rate 분리

Booking.com의 Rates & Availability API에서 Inventory(판매 가능 객실 수)와 Rate(가격)는 명확히 분리된 도메인이다. 파트너가 날짜별로 재고(`roomstosell`)와 가격을 **별도로** 설정한다. Agoda도 Availability Center에서 객실 수와 요금을 별도 설정한다.

이 분리가 필요한 기술적 이유:

- **변경 빈도가 다르다**: Room 정보는 거의 바뀌지 않지만, 요금과 재고는 매일 바뀔 수 있다
- **접근 패턴이 다르다**: Rate는 검색 시 대량 읽기 (read-heavy), Inventory는 예약 시 쓰기 경합 (write-contention)
- **동시성 요구가 다르다**: Inventory는 비관적 락이 필요하지만 Rate는 락이 필요 없다. 하나의 테이블에 합치면 요금 조회에도 불필요한 락 경합이 발생할 수 있다
- **캐싱 전략이 다르다**: Rate는 캐싱 대상이지만, Inventory는 실시간 정합성이 중요하여 캐싱에 부적합하다

업계 아키텍처 자료에서도 "Separate your inventory service from your booking service"를 권장한다.

### Booking 독립 모듈

예약은 고객(Guest) 관점의 행위이고, 숙소 관리(Extranet)와는 사용자도 흐름도 다르다. 업계에서도 "The booking service handles the user and payment data, while the inventory service strictly handles the counts"로 분리를 권장한다. Booking은 roomId(Long)로만 참조하고 재고 차감은 InventoryService를 통해 수행한다.

### Search 독립 모듈

검색은 Accommodation, Room, Rate, Inventory, Supplier 5개 도메인의 데이터를 **읽기 전용으로 조합**한다. 특정 도메인에 속하지 않는 횡단 관심사이므로 독립 모듈로 분리한다. 자체 Entity가 없고 다른 도메인의 데이터를 읽기만 하므로, 향후 CQRS 적용 시 읽기 모델로 자연스럽게 전환 가능하다.

### Supplier 독립 모듈

외부 시스템 연동이라는 본질적으로 다른 성격의 코드이다. 자사 도메인 모델과 외부 모델 간의 변환(ACL)을 격리하기 위해 독립 모듈로 분리한다. 표준 레이어(domain/service/repository)를 따르지 않고 client/adapter/dto/config 구조를 사용한다. Supplier가 장애를 일으켜도 자사 도메인에 전파되지 않아야 하므로, 장애 격리를 위해서도 분리가 필요하다.

### Admin 독립 모듈

Admin은 자체 비즈니스 규칙이 거의 없고, 여러 도메인의 데이터를 **횡단 조회/관리**하는 역할이다. 각 도메인의 Service를 통해서만 작업하며(Repository 직접 접근 금지), 이를 통해 비즈니스 규칙 우회를 방지한다.

### Partner / Guest가 핵심이 아닌 이유

Partner와 Guest는 인증 주체이지 복잡한 비즈니스 규칙을 갖지 않는다. 현재 범위에서는 단순 CRUD이며, 인증/인가가 본격적으로 도입되면 별도 Auth 모듈로 확장될 수 있다.

---

## 5. 도메인 관계도 (변경 가능)

```
Partner (1) ──owns──> (N) Accommodation (1) ──has──> (N) Room
                                                          │
                                                   ┌──────┴──────┐
                                                   │             │
                                              (N) Rate    (N) Inventory
                                                          │
                                                          │ (차감/복구)
                                                          │
Guest (1) ──makes──> (N) Booking ─────references──> Room
                                                    │
                           Supplier ──provides──> (N) Accommodation (외부)
```

---

## 6. 바운디드 컨텍스트 (Bounded Context)

| 컨텍스트 | 포함 도메인 | 책임 |
|---------|-----------|------|
| **숙소 관리** (Extranet) | Accommodation, Room, Rate, Inventory, Partner | 파트너가 숙소 정보를 등록·관리 |
| **예약** (Booking) | Booking, Guest | 고객의 예약·취소 생명주기 관리 |
| **검색** (Search) | 읽기 전용 조합 뷰 | 숙소 검색, 요금 조회 (자사 + Supplier 통합) |
| **공급사 연동** (Supplier) | Supplier, 어댑터 | 외부 공급사 API 연동, 데이터 변환 |
| **관리** (Admin) | 횡단 조회 | 운영 모니터링, 승인, 분쟁 처리 |

### 컨텍스트 간 통신

- **숙소 관리 → 검색**: 숙소/요금/재고 데이터를 검색이 조회 (DB 공유, 읽기 전용)
- **검색 → 공급사 연동**: 검색 시 Supplier 결과를 병합
- **예약 → 숙소 관리**: 예약 시 재고 차감 (트랜잭션)
- **예약 → 공급사 연동**: 외부 숙소 예약 시 Supplier API 호출
- 모놀리식 내에서 직접 호출하되, 도메인 이벤트로 느슨한 결합 지향

---

## 7. 기술적 도전과제

### 7-1. 동시성 제어 (재고 차감)

**문제**: 같은 객실, 같은 날짜에 동시에 여러 예약 요청이 들어오면 초과 판매(overbooking) 발생 가능

**선택**: 비관적 락 (Pessimistic Lock)
- `SELECT FOR UPDATE`로 재고 행을 잠금
- 트랜잭션이 끝날 때까지 다른 요청은 대기
- 이유: 숙소 재고는 일반적으로 적은 수량(1~수십 개)이며, 충돌 빈도가 높을 수 있어 낙관적 락보다 비관적 락이 안전

**대안 고려**:
- 낙관적 락(version 컬럼): 충돌 시 재시도 필요, 높은 동시성에서 재시도 폭주 가능
- Redis 분산 락: 인프라 복잡도 증가, 현재 프로젝트 규모에서는 과도

### 7-2. 대규모 요금 조회

**문제**: 검색 시 수많은 숙소의 날짜별 요금을 동시에 조회해야 함

**전략**:
- DB 인덱스 최적화 (room_id + date 복합 인덱스)
- 검색 쿼리 최적화 (N+1 방지, 한 번의 쿼리로 다수 숙소의 요금 집계)
- 향후 확장: 읽기 전용 캐시 레이어 도입 가능 (설계 문서에 기술)

### 7-3. Supplier 통합

**문제**: 외부 API의 응답 형식이 자사 모델과 다르며, 장애가 전파될 수 있음

**전략**:
- Anti-Corruption Layer (어댑터 패턴): 외부 모델을 자사 모델로 변환
- Timeout + Fallback: Supplier 응답 지연/실패 시 자사 결과만 반환
- 비동기 병합: 자사 DB 조회와 Supplier API 호출을 병렬로 수행

---

## 8. 구현 우선순위

과제의 "선택과 집중" 원칙에 따라 다음 순서로 구현한다:

1. **Extranet (숙소/객실/요금/재고 관리)** — 모든 흐름의 시작점
2. **검색 + 요금 조회** — 고객 가치의 핵심
3. **예약 + 취소 + 동시성 제어** — 비즈니스 핵심 + 기술적 도전
4. **Supplier 연동** — 플랫폼 차별화
5. **Admin** — 운영 지원 (기본 CRUD)
6. **인증/인가, 이벤트, 모니터링** — 설계 위주
