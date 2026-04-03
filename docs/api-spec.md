# API 명세 초안

> 구현 과정에서 변경될 수 있다. 최종 API는 SpringDoc(Swagger UI)에서 확인.

## 공통

- 응답 형식: `ApiResponse<T>` 래퍼 (`success`, `data`, `error`)
- 인증: `X-User-Id`, `X-User-Role` 헤더
- 페이징: Spring `Pageable` (`page`, `size`, `sort`)

---

## Extranet (파트너용) — `/api/extranet`

### 숙소 관리

| Method | URL | 설명 |
|--------|-----|------|
| POST | `/api/extranet/accommodations` | 숙소 등록 |
| GET | `/api/extranet/accommodations` | 내 숙소 목록 |
| GET | `/api/extranet/accommodations/{id}` | 숙소 상세 |
| PUT | `/api/extranet/accommodations/{id}` | 숙소 정보 수정 |

### 객실 관리

| Method | URL | 설명 |
|--------|-----|------|
| POST | `/api/extranet/accommodations/{accommodationId}/rooms` | 객실 유형 등록 |
| GET | `/api/extranet/accommodations/{accommodationId}/rooms` | 객실 목록 |
| PUT | `/api/extranet/rooms/{roomId}` | 객실 정보 수정 |

### 요금·재고 설정

| Method | URL | 설명 |
|--------|-----|------|
| PUT | `/api/extranet/rooms/{roomId}/rates` | 날짜 범위 요금 일괄 설정 |
| GET | `/api/extranet/rooms/{roomId}/rates` | 요금 조회 (날짜 범위) |
| PUT | `/api/extranet/rooms/{roomId}/inventory` | 날짜 범위 재고 일괄 설정 |
| GET | `/api/extranet/rooms/{roomId}/inventory` | 재고 조회 (날짜 범위) |

---

## 고객 서비스 — `/api`

### 숙소 검색

| Method | URL | 설명 |
|--------|-----|------|
| GET | `/api/accommodations/search` | 조건별 숙소 검색 (비인증 허용) |

파라미터: `checkIn`, `checkOut` (필수), `region`, `guestCount`, `minPrice`, `maxPrice`, `accommodationType` (선택)

### 숙소 상세·요금

| Method | URL | 설명 |
|--------|-----|------|
| GET | `/api/accommodations/{id}` | 숙소 상세 (비인증 허용) |
| GET | `/api/accommodations/{id}/rates` | 날짜별 요금 조회 (비인증 허용) |

### 예약

| Method | URL | 설명 |
|--------|-----|------|
| POST | `/api/bookings` | 예약 생성 |
| GET | `/api/bookings/{id}` | 예약 상세 (본인만) |
| GET | `/api/bookings` | 내 예약 목록 |
| POST | `/api/bookings/{id}/cancel` | 예약 취소 |

---

## Admin — `/api/admin`

| Method | URL | 설명 |
|--------|-----|------|
| GET | `/api/admin/accommodations` | 전체 숙소 목록 (상태별 필터) |
| POST | `/api/admin/accommodations/{id}/approve` | 숙소 승인 |
| POST | `/api/admin/accommodations/{id}/reject` | 숙소 반려 |
| GET | `/api/admin/bookings` | 전체 예약 목록 |
| POST | `/api/admin/partners` | 파트너 등록 (Admin이 제휴 계약 기반으로 등록) |
| GET | `/api/admin/partners` | 파트너 목록 |
| GET | `/api/admin/partners/{id}` | 파트너 상세 |
| POST | `/api/admin/partners/{id}/deactivate` | 파트너 비활성 |
