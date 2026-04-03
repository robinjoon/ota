# Extranet 통합 테스트 시나리오

## 목적

파트너가 Extranet을 통해 숙소 정보를 등록하고 관리하는 전체 흐름을 검증한다.
`@SpringBootTest` + 실제 DB(PostgreSQL)로 API 요청/응답 형식까지 검증.

## 테스트 환경

- `@SpringBootTest(webEnvironment = RANDOM_PORT)` + `TestRestTemplate`
- 테스트 간 데이터 격리: `@Transactional` 롤백 또는 `@BeforeEach` 초기화
- 모든 응답은 `ApiResponse<T>` 래퍼 형식 검증 (`success`, `data`, `error`)
- 필수 헤더: Admin API는 `X-User-Role: ADMIN`, Extranet API는 `X-User-Id: {partnerId}`

---

## 시나리오 1: Extranet 전체 흐름 (Happy Path)

파트너 등록부터 재고 설정, 수정까지 전체 흐름이 정상 동작하는지 검증.

```
 1. Admin이 파트너 등록              POST /api/admin/partners            → 201, success=true
 2. Admin이 파트너 상세 조회          GET  /api/admin/partners/{id}       → 200, success=true
 3. 파트너가 숙소 등록               POST /api/extranet/accommodations   → 201, success=true
 4. 파트너가 내 숙소 목록 조회        GET  /api/extranet/accommodations   → 200, data=[1건]
 5. 파트너가 숙소 정보 수정           PUT  /api/extranet/accommodations/{id} → 200, 변경된 name 확인
 6. 파트너가 숙소 상세 조회           GET  /api/extranet/accommodations/{id} → 200, 수정된 정보 확인
 7. 파트너가 객실 유형 등록           POST /api/extranet/accommodations/{id}/rooms → 201
 8. 파트너가 객실 정보 수정           PUT  /api/extranet/rooms/{roomId}   → 200, 변경된 name 확인
 9. 파트너가 객실 목록 조회           GET  /api/extranet/accommodations/{id}/rooms → 200, data=[1건]
10. 파트너가 요금 설정               PUT  /api/extranet/rooms/{roomId}/rates → 200
11. 파트너가 요금 조회               GET  /api/extranet/rooms/{roomId}/rates?checkIn=&checkOut= → 200, 날짜별 가격 정확
12. 파트너가 재고 설정               PUT  /api/extranet/rooms/{roomId}/inventory → 200
13. 파트너가 재고 조회               GET  /api/extranet/rooms/{roomId}/inventory?checkIn=&checkOut= → 200, totalCount/availableCount 정확
```

### 검증 포인트
- 각 단계의 HTTP 상태코드 (201 Created / 200 OK)
- 응답 body: `success=true`, `data` 필드에 id/name/partnerId 등 핵심 필드 검증, `error=null`
- 요금 조회 시 설정한 날짜별 가격이 정확히 반환
- 재고 조회 시 설정한 날짜별 totalCount/availableCount 정확히 반환
- 수정 API 후 조회 시 변경된 값 확인

---

## 시나리오 2: 소유권 검증

다른 파트너의 리소스에 접근하면 403이 반환되는지 검증.

```
 1. Admin이 파트너 A, B 등록
 2. 파트너 A가 숙소 + 객실 등록 + 요금/재고 설정
 3. 파트너 B가 파트너 A의 숙소 상세 조회         GET  accommodations/{id}      → 403, error.code=FORBIDDEN
 4. 파트너 B가 파트너 A의 숙소 수정              PUT  accommodations/{id}      → 403
 5. 파트너 B가 파트너 A의 객실 목록 조회          GET  accommodations/{id}/rooms → 403
 6. 파트너 B가 파트너 A의 객실 수정              PUT  rooms/{roomId}           → 403
 7. 파트너 B가 파트너 A의 요금 설정              PUT  rooms/{roomId}/rates     → 403
 8. 파트너 B가 파트너 A의 요금 조회              GET  rooms/{roomId}/rates     → 403
 9. 파트너 B가 파트너 A의 재고 설정              PUT  rooms/{roomId}/inventory → 403
10. 파트너 B가 파트너 A의 재고 조회              GET  rooms/{roomId}/inventory → 403
```

### 검증 포인트
- 모든 Extranet API에서 소유권 위반 시 `success=false`, `error.code=FORBIDDEN`
- 파트너 A의 데이터는 변경되지 않음 (403 후 다시 파트너 A로 조회하여 원본 확인)

### 파트너 격리
```
11. 파트너 B가 내 숙소 목록 조회  GET /api/extranet/accommodations → 200, data=[] (A의 숙소 안 보임)
```

---

## 시나리오 3: 요금·재고 upsert

이미 설정된 요금/재고를 다시 설정하면 기존 데이터가 올바르게 갱신되는지 검증.

```
1. 파트너가 4/10~12 요금을 각각 10만원으로 설정  PUT rates  → 200, 3건 반환
2. 파트너가 4/11만 12만원으로 재설정             PUT rates  → 200, 1건 반환
3. 조회 시 4/10=10만, 4/11=12만, 4/12=10만 확인  GET rates  → 200, 3건, 각 가격 정확

4. 파트너가 4/10~12 재고를 각각 5개로 설정       PUT inventory → 200, 3건 반환
5. 파트너가 4/11만 3개로 재설정                  PUT inventory → 200, 1건 반환
6. 조회 시 4/10=5, 4/11=3, 4/12=5 확인          GET inventory → 200, 3건, 각 수량 정확
```

### 검증 포인트
- 기존 데이터가 있을 때 UPDATE, 없을 때 INSERT
- 다른 날짜의 데이터에 영향 없음

---

## 시나리오 4: Validation 및 에러 응답

잘못된 요청이 적절한 에러 응답을 반환하는지 검증. 모든 실패 응답은 `success=false`, `data=null`.

### 400 Bad Request (입력 검증 실패)
```
 1. 숙소 등록 시 name 빈 값                         POST accommodations     → 400
 2. 객실 등록 시 maxOccupancy < standardOccupancy     POST rooms              → 400
 3. 요금 설정 시 빈 rates map                        PUT  rates              → 400
 4. 요금 설정 시 가격 0원                            PUT  rates              → 400
 5. 재고 설정 시 빈 inventories map                  PUT  inventory          → 400
 6. 요금 조회 시 checkIn >= checkOut                  GET  rates              → 400
 7. 재고 조회 시 checkIn >= checkOut                  GET  inventory          → 400
```

### 404 Not Found (존재하지 않는 리소스)
```
 8. 존재하지 않는 파트너 ID로 숙소 등록               POST accommodations     → 404, error.code=PARTNER_NOT_FOUND
 9. 존재하지 않는 숙소에 객실 등록                    POST rooms              → 404, error.code=ACCOMMODATION_NOT_FOUND
10. 존재하지 않는 roomId로 요금 설정                  PUT  rates              → 404, error.code=ROOM_NOT_FOUND
11. 존재하지 않는 roomId로 재고 설정                  PUT  inventory          → 404, error.code=ROOM_NOT_FOUND
12. 존재하지 않는 roomId로 객실 수정                  PUT  rooms/{roomId}     → 404, error.code=ROOM_NOT_FOUND
```

### 409 Conflict (중복)
```
13. 파트너 등록 시 중복 이메일                        POST partners           → 409, error.code=DUPLICATE_EMAIL
```

### 검증 포인트
- 각 에러 응답의 HTTP 상태코드, `error.code`, `error.message` 검증
- 잘못된 요청으로 데이터가 생성/변경되지 않음

---

## 시나리오 5: 재고 변경 시 기예약 보존

재고 totalCount 변경 시 이미 차감된 수량이 보존되는지 검증.
(Day 4 예약 기능 구현 후 실행 가능)

```
1. 파트너가 재고 5개 설정 (totalCount=5, availableCount=5)
2. 고객이 예약 → 재고 차감 (availableCount=4)
3. 파트너가 재고를 10개로 변경
4. 확인: totalCount=10, availableCount=9 (기예약 1개 보존)

5. 파트너가 재고를 0개로 변경 시도 → 예외 (예약 1개 존재)
```

### 검증 포인트
- `changeTotalCount()`의 기예약 보존 로직이 실제 DB에서 동작
- 예약 수량보다 적게 줄이려 하면 예외

---

## 우선순위

| 순위 | 시나리오 | Day 3에서 실행 가능 |
|------|---------|-------------------|
| 1 | 시나리오 1: 전체 흐름 (13개 엔드포인트 전수) | ✅ |
| 2 | 시나리오 2: 소유권 검증 + 파트너 격리 | ✅ |
| 3 | 시나리오 3: upsert 검증 | ✅ |
| 4 | 시나리오 4: validation + 404 + 409 | ✅ |
| 5 | 시나리오 5: 기예약 보존 | ❌ (Day 4 예약 구현 후) |
