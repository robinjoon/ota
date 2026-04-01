# 인증/인가 설계

## 1. Role 기반 접근 제어

| Role | 접근 가능 API | 설명 |
|------|-------------|------|
| `PARTNER` | `/api/extranet/**` | 자신의 숙소만 관리 가능 |
| `GUEST` | `/api/accommodations/**`, `/api/bookings/**` | 검색, 자신의 예약만 관리 |
| `ADMIN` | `/api/admin/**` | 전체 데이터 조회/관리 |
| 비인증 | `GET /api/accommodations/search`, `GET /api/accommodations/{id}/rates` | 검색/요금 조회는 비인증 허용 |

---

## 2. 구현 수준

프로젝트 범위 내에서는 간소화된 인증을 사용한다.

### 현재 구현: 헤더 기반 역할 전달

```
# 요청 예시
GET /api/extranet/accommodations
X-User-Id: 42
X-User-Role: PARTNER
```

```kotlin
@Component
class AuthInterceptor : HandlerInterceptor {
    override fun preHandle(request: HttpServletRequest, ...): Boolean {
        val userId = request.getHeader("X-User-Id")?.toLongOrNull()
        val role = request.getHeader("X-User-Role")
            ?.let { UserRole.valueOf(it) }

        SecurityContextHolder.set(AuthContext(userId, role))
        return true
    }
}
```

### 운영 환경 설계 (미구현)

```
[Client] → [API Gateway] → [Auth Server (JWT 발급)] → [Backend]
                                  │
                           JWT 검증 + Role 추출
                                  │
                           SecurityFilter에서 권한 확인
```

| 항목 | 설계 |
|------|------|
| 인증 방식 | JWT (Access Token + Refresh Token) |
| 토큰 발급 | Auth Server 별도 분리 |
| 토큰 검증 | 각 서비스에서 공개키로 검증 (stateless) |
| 인가 | Spring Security + `@PreAuthorize` |
| 파트너 인증 | 사업자 등록 후 별도 승인 프로세스 |

---

## 3. 리소스 소유권 검증

Role이 맞더라도 자기 리소스만 접근 가능해야 한다.

```kotlin
// 파트너: 자기 숙소만 수정 가능
fun updateAccommodation(accommodationId: Long, request: UpdateRequest) {
    val accommodation = accommodationRepository.findById(accommodationId)
    val currentPartnerId = SecurityContextHolder.get().userId

    if (accommodation.partnerId != currentPartnerId) {
        throw ForbiddenException("자신의 숙소만 수정할 수 있습니다.")
    }
    // ...
}

// 고객: 자기 예약만 조회 가능
fun getBooking(bookingId: Long): BookingResponse {
    val booking = bookingRepository.findById(bookingId)
    val currentGuestId = SecurityContextHolder.get().userId

    if (booking.guestId != currentGuestId) {
        throw ForbiddenException("자신의 예약만 조회할 수 있습니다.")
    }
    // ...
}
```
