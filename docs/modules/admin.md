# Admin 모듈 구현 가이드

이 문서는 `com.ota.admin` 패키지 하위의 모든 코드에 적용된다.

## 역할

사내 운영자가 숙소, 예약, 파트너를 관리하고 모니터링하는 내부 시스템이다.

## 패키지 구조 (비표준 — Entity/Repository 없음)

```
admin/
├── controller/
│   ├── AdminAccommodationController.kt
│   ├── AdminBookingController.kt
│   └── AdminPartnerController.kt
└── service/
    └── AdminService.kt
```

### 금지 사항

- **Entity 생성 금지** — Admin은 자체 도메인 모델이 없다
- **Repository 생성 금지** — 다른 모듈의 Service를 통해서만 데이터 접근
- **domain 패키지 금지** — 표준 도메인 구조를 따르지 않음
- **다른 모듈 Repository 직접 사용 금지** — 반드시 해당 모듈의 Service 경유

### Repository 직접 접근을 금지하는 이유

```kotlin
// X — Repository 직접 접근 (금지)
// 이유: accommodation.approve() 내부의 상태 검증 + 이벤트 발행이 누락됨
fun approveAccommodation(id: Long) {
    val entity = accommodationRepository.findById(id).get()
    entity.status = AccommodationStatus.APPROVED  // 검증 우회!
    accommodationRepository.save(entity)
    // AccommodationApprovedEvent 발행 누락!
}

// O — Service를 통한 접근
fun approveAccommodation(id: Long) {
    accommodationService.approve(id)  // 상태 검증 + 이벤트 발행 포함
}
```

## 의존 구조

```
AdminController
    └──→ AdminService
              ├──→ AccommodationService.approve(id)
              ├──→ AccommodationService.findAll(filter)
              ├──→ BookingService.findAll(filter)
              ├──→ PartnerService.findAll(filter)
              └──→ PartnerService.deactivate(id)
```

## API

### 숙소 관리

| Method | URL | 설명 |
|--------|-----|------|
| GET | `/api/admin/accommodations` | 전체 숙소 목록 (상태별 필터링) |
| GET | `/api/admin/accommodations/{id}` | 숙소 상세 |
| POST | `/api/admin/accommodations/{id}/approve` | 숙소 승인 |
| POST | `/api/admin/accommodations/{id}/reject` | 숙소 반려 |

### 예약 관리

| Method | URL | 설명 |
|--------|-----|------|
| GET | `/api/admin/bookings` | 전체 예약 목록 |
| GET | `/api/admin/bookings/{id}` | 예약 상세 |

### 파트너 관리

| Method | URL | 설명 |
|--------|-----|------|
| GET | `/api/admin/partners` | 파트너 목록 |
| POST | `/api/admin/partners/{id}/deactivate` | 파트너 비활성 |

## 승인 워크플로

```
[파트너]                    [Admin]                    [고객]
숙소 등록 (PENDING) ──→ 승인 (APPROVED) ──→ 검색 결과에 노출
                     └─→ 반려 (REJECTED) ──→ 파트너에게 사유 전달
```
