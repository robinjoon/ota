# Extranet 통합 테스트 시나리오

## 목적

파트너가 Extranet을 통해 숙소 정보를 등록하고 관리하는 전체 흐름을 검증한다.
`@SpringBootTest` + 실제 DB(PostgreSQL)로 API 요청/응답 형식까지 검증.

## 테스트 환경

- `@SpringBootTest(webEnvironment = RANDOM_PORT)` + `TestRestTemplate`
- 테스트 간 데이터 격리: `@Transactional` 롤백 또는 `@BeforeEach` 초기화
- 모든 응답은 `ApiResponse<T>` 래퍼 형식 검증

---

## 시나리오 1: Extranet 전체 흐름 (Happy Path)

파트너 등록부터 재고 설정까지 전체 흐름이 정상 동작하는지 검증.

```
1. Admin이 파트너 등록         POST /api/admin/partners
2. 파트너가 숙소 등록          POST /api/extranet/accommodations
3. 파트너가 객실 유형 등록      POST /api/extranet/accommodations/{id}/rooms
4. 파트너가 요금 설정          PUT  /api/extranet/rooms/{roomId}/rates
5. 파트너가 재고 설정          PUT  /api/extranet/rooms/{roomId}/inventory
6. 파트너가 설정 결과 확인      GET  각 조회 API
```

### 검증 포인트
- 각 단계의 HTTP 상태코드 (201 Created / 200 OK)
- 응답 body의 `success: true` + `data` 필드
- 요금 조회 시 설정한 날짜별 가격이 정확히 반환
- 재고 조회 시 설정한 날짜별 totalCount/availableCount 정확히 반환
- 각 엔티티 간 참조 관계 (accommodation → room → rate/inventory)

---

## 시나리오 2: 소유권 검증

다른 파트너의 리소스에 접근하면 403이 반환되는지 검증.

```
1. Admin이 파트너 A, B 등록
2. 파트너 A가 숙소 + 객실 등록
3. 파트너 B가 파트너 A의 숙소 조회 시도      → 403
4. 파트너 B가 파트너 A의 객실 목록 조회 시도   → 403
5. 파트너 B가 파트너 A의 객실 요금 설정 시도   → 403
6. 파트너 B가 파트너 A의 객실 재고 설정 시도   → 403
```

### 검증 포인트
- 모든 Extranet API에서 소유권 위반 시 `success: false`, 적절한 에러 코드
- 파트너 A의 데이터는 변경되지 않음

---

## 시나리오 3: 요금·재고 upsert

이미 설정된 요금/재고를 다시 설정하면 기존 데이터가 올바르게 갱신되는지 검증.

```
1. 파트너가 4/10~12 요금을 10만원으로 설정
2. 파트너가 4/11만 12만원으로 재설정
3. 조회 시 4/10=10만, 4/11=12만, 4/12=10만 확인

4. 파트너가 4/10~12 재고를 5개로 설정
5. 파트너가 4/11만 3개로 재설정
6. 조회 시 4/10=5, 4/11=3, 4/12=5 확인
```

### 검증 포인트
- 기존 데이터가 있을 때 UPDATE, 없을 때 INSERT
- 다른 날짜의 데이터에 영향 없음

---

## 시나리오 4: Validation 실패

잘못된 요청이 적절한 에러 응답을 반환하는지 검증.

```
1. 숙소 등록 시 name 빈 값                    → 400
2. 객실 등록 시 maxOccupancy < standardOccupancy → 400 또는 도메인 예외
3. 요금 설정 시 빈 rates map                   → 400
4. 요금 설정 시 가격 0원                       → 400
5. 재고 설정 시 빈 inventories map             → 400
6. 재고 조회 시 checkIn >= checkOut             → 400 또는 도메인 예외
7. 존재하지 않는 파트너 ID로 숙소 등록           → 404
8. 존재하지 않는 숙소에 객실 등록               → 404
```

### 검증 포인트
- `success: false` + 적절한 에러 코드/메시지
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
| 1 | 시나리오 1: 전체 흐름 | ✅ |
| 2 | 시나리오 2: 소유권 검증 | ✅ |
| 3 | 시나리오 3: upsert 검증 | ✅ |
| 4 | 시나리오 4: validation 실패 | ✅ |
| 5 | 시나리오 5: 기예약 보존 | ❌ (Day 4 예약 구현 후) |
