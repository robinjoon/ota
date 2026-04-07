# 아키텍처 설계 문서

## 문서 구조

### 전체 설계 (architecture/)
| 문서 | 내용 |
|------|------|
| [overview.md](overview.md) | 아키텍처 스타일, 패키지 구조, 레이어 규칙, 모듈 간 의존 수칙 |
| [event.md](event.md) | 이벤트 기반 아키텍처 설계 |
| [monitoring.md](monitoring.md) | 모니터링 설계 |
| [concurrency.md](concurrency.md) | 동시성 제어 전략 의사결정 (대안 비교 + 비관적 락 선택 근거) |

### 레이어별 구현 가이드 (layers/) — AI 에이전트용

> 이 문서들은 AI 에이전트가 코드를 생성할 때 아키텍처 규칙을 준수하도록 작성한 가이드입니다. PreToolUse 훅이 파일 수정 시 해당 레이어 문서를 자동으로 주입하여 일관성을 보장합니다.
| 문서 | 트리거 경로 |
|------|------------|
| [../layers/domain.md](../layers/domain.md) | `**/domain/**` |
| [../layers/service.md](../layers/service.md) | `**/service/**` |
| [../layers/controller.md](../layers/controller.md) | `**/controller/**` |
| [../layers/repository.md](../layers/repository.md) | `**/repository/**` |
| [../layers/exception.md](../layers/exception.md) | 예외 처리 가이드 (예외 계층, 상태코드 매핑) |
| [../layers/test.md](../layers/test.md) | 테스트 정책 (Hook 비적용, CLAUDE.md에서 참조) |

### 모듈별 구현 가이드 (modules/) — Hook으로 강제 읽기
| 문서 | 트리거 경로 |
|------|------------|
| [../modules/inventory.md](../modules/inventory.md) | `**/inventory/**` |
| [../modules/booking.md](../modules/booking.md) | `**/booking/**` |
| [../modules/search.md](../modules/search.md) | `**/search/**` |
| [../modules/supplier.md](../modules/supplier.md) | `**/supplier/**` |
| [../modules/payment.md](../modules/payment.md) | `**/payment/**` |
