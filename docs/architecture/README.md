# 아키텍처 설계 문서

## 문서 구조

### 전체 설계 (architecture/)
| 문서 | 내용 |
|------|------|
| [overview.md](overview.md) | 아키텍처 스타일, 패키지 구조, 레이어 규칙, 모듈 간 의존 수칙 |
| [event.md](event.md) | 이벤트 기반 아키텍처 설계 |
| [security.md](security.md) | 인증/인가 설계 |
| [monitoring.md](monitoring.md) | 모니터링 설계 |
| [concurrency.md](concurrency.md) | 동시성 제어 전략 의사결정 (대안 비교 + 비관적 락 선택 근거) |

### 레이어별 구현 가이드 (layers/) — Hook으로 강제 읽기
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
| [../modules/admin.md](../modules/admin.md) | `**/admin/**` |
