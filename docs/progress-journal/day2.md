# Day 2 — 테스트 정책 수립 + 도메인 Entity 구현

## 수행 내용

- 테스트 정책 문서(`docs/layers/test.md`)를 작성했다
- 계획서(PLAN.md)를 업데이트했다: Day 2를 ERD 선행에서 Entity 코드 선행으로 변경, 테스트를 각 Day에 분산
- PreToolUse 훅 settings.json 형식 오류를 수정했다 (Day 1에서 발견 못한 문제)
- Progress Journal 워크플로를 정리했다: AI 초안 → 사용자 검토·수정 → 사용자 커밋
- 전체 도메인 Entity를 TDD로 작성했다 (테스트 먼저 → 구현)
  - Accommodation, Room, RoomRate, RoomInventory, Booking (핵심 도메인)
  - Partner, Guest (지원 도메인)
- 전체 도메인 Repository 인터페이스를 작성했다
- Codex에게 코드 리뷰를 받고 반영했다.
  - 실제 API 구현을 진행할 때 세부적인 비즈니스 로직이 추가될 수 있어서 간단한 검토만 진행했다.
- 도메인 리서치 문서에 실제 OTA 서비스의 도메인 구조 조사 내용을 추가했다. AI 에게 자료조사를 지시했고, 직접 출처로 들어가 인용문이 있는지 확인했다. 스크린샷을 찍어서 함께 기록했다.

## 의사결정

### TDD 적용 범위를 단위 테스트로 한정한 이유

처음에는 모든 테스트에 TDD를 적용하려 했으나, 통합 테스트와 성능 테스트는 TDD에 적합하지 않다고 판단했다. TDD의 핵심은 빠른 피드백 루프인데, Spring Context + DB를 띄우는 통합 테스트는 느리고 성능 테스트는 아예 성격이 다르다. 단위 테스트(domain 엔티티 로직, service 로직)에만 TDD를 적용하고, 통합/동시성/성능 테스트는 구현 후 작성하는 것으로 정리했다.

### ERD보다 Entity 코드를 먼저 작성하기로 한 이유

Day 2 계획에 ERD가 먼저 있었는데, 도메인 주도 설계에서는 테이블 스키마가 아니라 도메인 모델이 먼저다. JPA `ddl-auto=create-drop`으로 Entity에서 스키마가 자동 생성되니, Entity를 먼저 작성하고 ERD는 구현이 끝난 후 도출하는 것으로 순서를 바꿨다.

### Entity var 필드에 private set을 적용하지 않은 이유

Codex 리뷰에서 Entity의 `var` 필드가 외부에서 직접 변경 가능하다는 지적을 받았다. `private set`을 시도했으나:
1. Kotlin primary constructor에서는 `private set` 구문 자체가 불가
2. body로 이동하면 `allOpen` 플러그인이 Entity를 open으로 만들기 때문에 "Private setters are not allowed for open properties" 컴파일 에러

JetBrains, JPA Buddy 등의 베스트 프랙티스 문서를 조사한 결과, Kotlin + JPA에서는 `var`를 그대로 사용하고 도메인 메서드(`approve()`, `cancel()` 등)를 통해서만 변경하는 컨벤션 방식이 표준이었다. setter 접근 제한은 JPA 호환성과 충돌하므로 시도하지 않는 것이 맞다.

참고 자료:
- [How to Avoid Common Pitfalls With JPA and Kotlin - JetBrains (2026.01)](https://blog.jetbrains.com/idea/2026/01/how-to-avoid-common-pitfalls-with-jpa-and-kotlin/)
- [Best Practices and Common Pitfalls of Using JPA with Kotlin - JPA Buddy](https://jpa-buddy.com/blog/best-practices-and-common-pitfalls/)

### Codex 리뷰 반영 내역

| 리뷰 항목 | 판단 | 조치 |
|----------|------|------|
| var setter 제한 | JPA/Kotlin 제약으로 불가 | 미반영 (컨벤션으로 관리) |
| RoomRate unique 제약 누락 | 타당 | `@UniqueConstraint(room_id, date)` 추가 |
| Accommodation 인덱스 누락 | 타당 | `(status, region)` 복합 인덱스 추가 |
| `findByRoomIdAndDateBetween` 반개방 위반 | 타당 | `@Query`로 `>= / <` 명시적 범위 쿼리로 변경 |
| 속성 누락 (편의시설, 이미지) | 나중에 | Day 3 Extranet 구현 시 필요하면 추가 |
| 테스트 fixture 미분리 | 타당 | 공용 fixture 패키지 생성, Given-When-Then 명시 |

## AI 활용 기록

- Claude에게 테스트 정책 문서 초안을 작성시키고, 내가 TDD 원칙과 적용 범위를 지정했다
- Claude가 모든 테스트에 TDD를 적용하려 해서, 통합/성능 테스트는 TDD 대상이 아님을 지적하고 수정시켰다
- 계획서에서 ERD를 먼저 만들려는 흐름을 보고, 도메인 주도 관점에서 순서가 맞지 않음을 지적해서 변경시켰다
- 도메인 Entity를 중요도순으로 TDD 작성하도록 지시했다 (Accommodation → Room → Rate → Inventory → Booking → Partner → Guest)
- 커밋 전 Codex에게 리뷰를 시켰고, 6개 항목을 받아서 판단 후 반영했다
- Entity setter 제한 시도 시 Claude가 `private set` → 컴파일 에러 → `protected set` → 또 에러로 헤매서, 강제로 작업을 중지한 뒤, 직접 베스트 프랙티스를 검색하도록 지시했다. JetBrains/JPA Buddy 문서를 근거로 `var` 유지가 표준임을 확인하고 원복했다
- Codex 리뷰를 총 4차까지 반복 수행시켰다. 리뷰 → 반영 → 재리뷰 사이클:
  - 1차: 6건 (setter 제한, unique 제약, 인덱스, 반개방 범위, 속성 누락, fixture)
  - 2차: 3건 (complete() 체크인 검증, totalPrice 음수 검증, fixture bookingNumber 고정)
  - 3차: 2건 (complete() 경계값 checkIn==today, booking.md 문서 동기화)
  - 4차: 1건 (에러 메시지 동기화 미비) → 반영 후 리뷰 이슈 모두 해소
- 도메인 리서치 문서에 실제 OTA 서비스의 도메인 구조 조사 결과를 추가시켰다. Booking.com Connectivity API, Agoda Partner API, 업계 아키텍처 자료를 근거로 사용. 우리 도메인 모델이 "그냥 논리적으로 나눈 것"이 아니라 실제 서비스에서 확인된 구조임을 뒷받침하도록 했다.
  - 거짓 출처를 제시하는 것은 흔히 알려진 AI 의 문제이므로, 직접 출처로 들어가서 인용문이 있는지 확인했다. 스크린샷을 찍어서 함께 기록했다.
- Claude Code의 Remote Control 기능을 활용해 이동 중에도 모바일에서 간단한 작업 지시(Codex 리뷰 요청, 도메인 리서치 근거 보강 등)를 내렸다. 시간이 한정된 상황에서 자리에 앉아있지 않아도 AI에게 작업을 시킬 수 있어 효율적이었다.
