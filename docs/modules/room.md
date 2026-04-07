# Room 모듈 구현 가이드

이 문서는 `com.ota.room` 패키지 하위의 모든 코드에 적용된다.

## 역할

숙소 내의 객실 유형(Room Type)을 관리한다. 물리적 객실(301호, 302호)이 아닌 "디럭스 더블", "스탠다드 트윈" 같은 유형 단위이다.

OTA 플랫폼은 예약까지만 담당하고, 실제 물리적 객실 배정은 숙소 현장의 PMS(Property Management System)에서 수행하는 것을 전제로 한다. 따라서 물리적 객실을 모델링하지 않으며, Inventory는 객실 유형별 가용 수량만 관리한다.

## 패키지 구조 (표준 레이어)

```
room/
├── controller/
│   └── ExtranetRoomController.kt
├── service/
│   └── RoomService.kt
├── domain/
│   ├── Room.kt
│   └── BedType.kt
└── repository/
    └── RoomRepository.kt
```

## 동시성 전략

Extranet(파트너 관리) 모듈이므로 **동시성 제어가 불필요**하다.

- 파트너별 데이터가 격리되어 있어 파트너 간 경합 없음
- 같은 숙소를 두 명이 동시에 수정하는 시나리오는 현실적으로 극히 드뭄
- `@Version`(낙관적 락)은 도입하지 않음 — 투자 대비 효과 낮음

대신 다음에 집중:
- **N+1 방지**: bulk read (associateBy)
- **인덱스**: `accommodation_id` 인덱스로 목록 조회 최적화
- **readOnly 트랜잭션**: 읽기 메서드에 `@Transactional(readOnly = true)`

## 소유권 검증

Room은 `accommodationId`만 저장하므로, 소유권 검증은 `AccommodationService.verifyOwnership(accommodationId, partnerId)`를 호출한다. Room/Rate 모듈에서 검증 로직을 자체 구현하지 않는다.

## API

| Method | URL | 설명 |
|--------|-----|------|
| POST | `/api/extranet/accommodations/{accommodationId}/rooms` | 객실 유형 등록 |
| GET | `/api/extranet/accommodations/{accommodationId}/rooms` | 객실 목록 |
| PUT | `/api/extranet/rooms/{roomId}` | 객실 정보 수정 |
