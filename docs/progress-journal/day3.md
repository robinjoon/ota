# Day 3 — Extranet 구현 시작 (Partner + Accommodation)

## 수행 내용

- Partner 모듈 구현: Service(TDD) + Controller + 이메일 중복 검증
- Accommodation 모듈 구현: Service(TDD) + Controller + 소유권 검증
- Codex 리뷰 반영: Partner URL 변경, ForbiddenException 도입, 예외 계층 전면 재정비
- DTO 네이밍 컨벤션 통일: Request(Controller) / Command(Service) / Response(Controller) 3계층 분리
- API 명세에 파트너 등록 엔드포인트 추가
- AccommodationStatus 단순화: PENDING/APPROVED/INACTIVE → ACTIVE/INACTIVE 2단계로 변경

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

### 예외 설계를 전면 재정비한 이유

근본 원인은 도메인 예외가 HTTP를 몰라야 한다는 것이다.

처음에는 `BusinessException(code, message, status: HttpStatus)`로 예외 클래스가 HTTP 상태코드를 직접 들고 있었고, Entity에서는 `require()`를 사용했다 (Entity가 Spring에 의존하면 안 되니까). `HttpStatus`를 예외에서 제거하고 핸들러에서 타입별로 매핑하는 구조로 바꾸자, `BusinessException`이 더 이상 Spring에 의존하지 않게 되었고, Entity에서도 `BusinessException` 하위 클래스를 직접 던질 수 있게 되었다. 예외 타입으로 의미를 구분할 수 있어 `require()`보다 낫다.

이 과정에서 예외 관련 규칙이 domain.md, service.md, controller.md에 흩어져 있어서 변경할 때마다 3개 문서를 다 수정해야 했고, 빠뜨리면 문서 간 불일치가 생겼다. 예외 처리 내용을 `docs/layers/exception.md`로 통합하고, 각 레이어 문서에서는 참조만 남겨서 단일 소스로 관리하기로 했다.

## AI 활용 기록

- Partner, Accommodation 모듈을 순서대로 TDD(Service 테스트 → Service → Controller) 방식으로 구현하도록 지시했다
- 구현 완료 후 Codex에게 백그라운드 리뷰를 시키고, 리뷰 결과를 받아 판단 후 반영했다
- DTO 네이밍 불일치를 발견하고 아키텍처 문서를 확인시킨 뒤, Request/Command/Response 분리를 결정했다. 처음 Claude가 Service가 Controller DTO를 직접 import하는 코드를 작성해서, 역방향 의존 문제를 지적하고 Command 패턴으로 수정시켰다
- 예외 설계에서 "예외 클래스에 HttpStatus를 넣지 말고 핸들러에서 매핑하라"는 방향을 직접 지시했다. 이후 Entity에서 `require()` 대신 `BusinessException` 하위 클래스를 사용하도록 추가 지시. Claude가 처음에 `require()` 유지를 제안했으나, HttpStatus 제거 이후 근거가 사라졌음을 지적하여 전면 교체
- 예외 관련 규칙이 여러 문서에 흩어져 변경 시 불일치가 생기는 문제를 발견하고, 별도 문서(`exception.md`)로 통합하도록 지시했다
- Claude Code Remote Control로 이동 중에도 Codex 리뷰 요청 등 간단한 작업을 지시했다
- AccommodationStatus 단순화: 과제 요구사항을 다시 확인하고 Claude에게 PENDING/APPROVED 승인 플로우가 필수인지 질문. 필수 요구사항에 Admin 승인이 없음을 확인한 뒤, ACTIVE/INACTIVE 2단계로 단순화하도록 지시했다
