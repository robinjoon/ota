# Day 3 — Extranet 구현 (Partner + Accommodation + Room + Rate + Inventory)

## 수행 내용

- Partner 모듈 구현: Service(TDD) + Controller + 이메일 중복 검증
- Accommodation 모듈 구현: Service(TDD) + Controller + 소유권 검증
- Codex 리뷰 반영: Partner URL 변경, ForbiddenException 도입, 예외 계층 전면 재정비
- DTO 네이밍 컨벤션 통일: Request(Controller) / Command(Service) / Response(Controller) 3계층 분리
- AccommodationStatus 단순화: PENDING/APPROVED/INACTIVE → ACTIVE/INACTIVE 2단계로 변경
- Room 모듈 구현: Service(TDD) + Controller + Entity name 불변식 보호 + accommodation_id 인덱스
- Rate 모듈 구현: Service(TDD) + Controller + 날짜별 요금 upsert + 날짜 범위 검증
- Codex + 자체 리뷰 2차 수행 후 반영: 소유권 검증 통합, N+1 개선, 중복 인덱스 제거, 가격 불변식 통일
- Inventory 모듈 구현: Service(TDD) + Controller + 날짜별 재고 upsert + 조회. 비관적 락은 Day 4 예약에서 사용 예정
- Inventory Codex 리뷰 반영: changeTotalCount() 도메인 메서드 도입(기예약 보존), 중복 인덱스 제거, 희소 날짜 과조회 해결(findByRoomIdAndDateIn)
- Extranet 통합 테스트 작성: 4개 시나리오(전체 흐름/소유권/upsert/에러 응답), 28개 테스트. H2 in-memory + MockMvc + @Transactional 롤백
- 통합 테스트 Codex + 자체 리뷰 반영: 누락 케이스 6건 추가(maxOccupancy 검증, 0원, roomId 404, checkIn==checkOut), 403 검증 헬퍼 통합, 전 에러 응답에 success=false 검증

## 의사결정

### 파트너 등록을 Admin API로 배치한 이유

처음에는 `/api/partners`로 공개 회원가입 형태로 구현했는데, Codex 리뷰에서 URL 구조가 문서와 맞지 않다고 지적했다. OTA의 파트너 등록은 제휴 계약 기반의 B2B 프로세스이므로 Admin이 등록하는 `/api/admin/partners`가 맞다고 판단했다.

### DTO 네이밍을 Request / Command / Response로 분리한 이유

구현 중 DTO 네이밍이 모듈마다 달랐다. Partner는 Service의 `CreatePartnerRequest`를 Controller에서 직접 사용(validation이 Service에 섞임), Accommodation은 Controller에 `HttpRequest` + Service에 `Request`로 이중 DTO. 아키텍처 문서를 확인했더니 "Controller에 Request, Service에서 직접 받는 구조"였지만, Service가 Controller를 import하면 역방향 의존이 발생한다.

최종 결정:
- **Controller**: `{Action}{Resource}Request` — validation 포함, `toCommand()` 메서드로 변환
- **Service**: `{Action}{Resource}Command` — 순수 데이터, validation 없음
- **Controller**: `{Resource}Response` — `from()` 팩토리로 Entity 변환

이 패턴을 아키텍처 문서(controller.md, service.md)에 명시했다.

### AccommodationStatus를 ACTIVE/INACTIVE 2단계로 단순화한 이유

원래 PENDING → APPROVED → INACTIVE 3단계 상태였는데, 과제 필수 요구사항을 다시 확인하니 "숙소 파트너가 Extranet을 통해 숙소 정보를 등록하고 관리할 수 있어야 한다"였다.

그동안의 실무 경험으로 볼 때, Admin 이 제휴사의 행위를 검증하고 승인하는 행위는 업무 및 코드 복잡도 대비 얻는 실익이 낮은 편이었다. 이에 여기서도 Admin 승인 플로우를 제거하고, 숙소 등록 시 바로 ACTIVE 상태가 되도록 단순화했다. 숙소 비활성화는 INACTIVE로 관리한다.

### Extranet 모듈에 동시성 제어를 넣지 않은 이유

코드 리뷰에서 Room/Rate Extranet 모듈에 낙관적 락(@Version)이 없다는 지적이 반복되었다. 이에 대해 Claude, 서브에이전트, Codex 세 곳에 동시에 분석을 요청한 결과, 세 곳 모두 같은 결론을 내렸다:

1. **Extranet 동시 수정은 비현실적**: 파트너별 데이터가 격리되어 있고, 같은 숙소를 두 명이 동시에 수정하는 시나리오는 극히 드물다
2. **Extranet은 N+1 방지와 인덱스만 신경 쓰면 충분**: 이미 bulk read(associateBy), 복합 인덱스, readOnly 트랜잭션이 적용되어 있다
3. **진짜 핵심은 Rate 대량 읽기 + Inventory 쓰기 동시성**: 과제 필수 요구사항이 정확히 이것을 명시하고 있다

domain-research.md에서도 Rate는 read-heavy/캐싱 대상, Inventory는 write-contention/비관적 락으로 분리한 이유가 이것이다. Extranet 동시성 제어는 "5분짜리 보험"이지만, 7일 과제에서 우선순위를 역전시킬 이유가 없다.

### 예외 설계를 전면 재정비한 이유

근본 원인은 도메인 예외가 HTTP를 몰라야 한다는 것이다.

처음에는 `BusinessException(code, message, status: HttpStatus)`로 예외 클래스가 HTTP 상태코드를 직접 들고 있었고, Entity에서는 `require()`를 사용했다 (Entity가 Spring에 의존하면 안 되니까). `HttpStatus`를 예외에서 제거하고 핸들러에서 타입별로 매핑하는 구조로 바꾸자, `BusinessException`이 더 이상 Spring에 의존하지 않게 되었고, Entity에서도 `BusinessException` 하위 클래스를 직접 던질 수 있게 되었다. 예외 타입으로 의미를 구분할 수 있어 `require()`보다 낫다.

이 과정에서 예외 관련 규칙이 domain.md, service.md, controller.md에 흩어져 있어서 변경할 때마다 3개 문서를 다 수정해야 했고, 빠뜨리면 문서 간 불일치가 생겼다. 예외 처리 내용을 `docs/layers/exception.md`로 통합하고, 각 레이어 문서에서는 참조만 남겨서 단일 소스로 관리하기로 했다.

## AI 활용 기록

- Partner, Accommodation 모듈을 순서대로 TDD(Service 테스트 → Service → Controller) 방식으로 구현하도록 지시했다
- 구현 완료 후 Codex에게 백그라운드 리뷰를 시키고, 리뷰 결과를 받아 판단 후 반영했다
- DTO 네이밍 불일치를 발견하고 아키텍처 문서를 확인시킨 뒤, Request/Command/Response 분리를 결정했다. 처음 Claude가 Service가 Controller DTO를 직접 import하는 코드를 작성해서, 역방향 의존 문제를 지적하고 Command 패턴으로 수정시켰다
- 예외 설계에서 "예외 클래스에 HttpStatus를 넣지 말고 핸들러에서 매핑하라"는 방향을 직접 지시했다. 이후 Entity에서 `require()` 대신 `BusinessException` 하위 클래스를 사용하도록 추가 지시. Claude가 처음에 `require()` 유지를 제안했으나, HttpStatus 제거 이후 근거가 사라졌음을 지적하여 전면 교체
- Claude Code Remote Control로 이동 중에도 Codex 리뷰 요청 등 간단한 작업을 지시했다
- AccommodationStatus 단순화: 과제 요구사항을 다시 확인하고 Claude에게 PENDING/APPROVED 승인 플로우가 필수인지 질문. 필수 요구사항에 Admin 승인이 없음을 확인한 뒤, ACTIVE/INACTIVE 2단계로 단순화하도록 지시했다
- Room + Rate 모듈을 TDD로 구현시킨 뒤, Codex와 Claude 자체 리뷰를 각 모듈별로 병렬 수행시켰다 (총 4개 에이전트). 1차 리뷰에서 소유권 검증 중복, GET /rates 소유권 누락, 빈 map 500 에러, N+1 쿼리 등 주요 이슈를 잡고 반영했다
- 2차 리뷰(Codex 2건 + 자체 2건, 총 4건 병렬)에서 추가 이슈를 발견했다. 날짜 범위 검증 누락, 중복 인덱스, protected set 제안 등. protected set은 Day 2에서 이미 시도·실패한 경로임을 지적해서 기각시켰다
- Rate 모듈의 Extranet GET이 소유권 검증 없이 아무 객실 요금을 조회할 수 있는 문제에 대해, "고객도 검색으로 요금을 볼 수 있으니 의미 있는가"를 Claude에게 물었다. Extranet은 관리 도구이므로 소유권 검증을 넣되, 고객용 조회는 Day 4에서 별도 API로 분리하는 방향으로 결정했다
- Extranet 동시성 제어 필요성에 근본적 의문을 제기하고 Claude/서브에이전트/Codex에게 동시에 분석을 요청했다. 세 곳 모두 "Extranet 동시성 제어 불필요, 진짜 핵심은 Rate 대량 읽기 + Inventory 쓰기 동시성"이라는 결론. domain-research.md의 분리 근거와도 일치
- Inventory Codex 1차 리뷰에서 setInventory가 Entity 필드를 직접 덮어쓰는 문제를 잡았다. availableCount = totalCount로 기예약 수량이 증발하는 버그를 changeTotalCount() 도메인 메서드로 해결
- 통합 테스트 시나리오를 먼저 문서로 작성한 뒤 Codex 리뷰를 받았다. 누락 엔드포인트(숙소 수정, 객실 수정, 내 숙소 목록), Given-When-Then 모호함, 에러 코드 미명시 등 지적받아 반영 후 구현
- 통합 테스트 구현 후 Codex + 자체 리뷰를 동시 백그라운드로 수행. 양쪽 리뷰에서 누락 케이스(maxOccupancy, 0원, roomId 404, checkIn==checkOut), 403 error.code 검증 불완전, success=false 미검증 등 지적받아 반영. H2→PostgreSQL 전환은 Day 4 동시성 테스트에서 수행 예정이므로 기각
