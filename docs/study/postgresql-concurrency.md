# PostgreSQL 동시성 제어 공부 순서

동시성 제어 의사결정 문서의 Codex 리뷰 피드백을 이해하기 위한 학습 순서.

## 공부 순서

1. **PostgreSQL MVCC** — PostgreSQL이 동시 접근을 처리하는 근본 원리. 행 버전 관리, 스냅샷 격리 등. 이걸 모르면 나머지가 다 공중에 뜸

2. **행 수준 잠금 (Row-Level Lock)** — `FOR UPDATE`가 실제로 뭘 잠그는지, 대기 큐가 어떻게 동작하는지, 왜 엄밀한 FIFO가 아닌지

3. **`FOR UPDATE` 변형 옵션** — `NOWAIT`(못 잡으면 즉시 에러), `SKIP LOCKED`(잠긴 행 건너뜀) 등. 잠금 실패 시 전략의 선택지

4. **Gap Lock 부재** — MySQL InnoDB에는 있고 PostgreSQL에는 없는 개념. "존재하지 않는 행은 잠글 수 없다"는 의미와 그 영향

5. **lock_timeout** — 잠금 대기를 무한정 하지 않도록 제한하는 PostgreSQL 설정

## 추천 자료

- PostgreSQL 공식 문서 [Chapter 13. Concurrency Control](https://www.postgresql.org/docs/current/mvcc.html) — 1~2번의 원전
- PostgreSQL 공식 문서 [13.3.2. Row-Level Locks](https://www.postgresql.org/docs/current/explicit-locking.html#LOCKING-ROWS) — 2~3번
- MySQL과 PostgreSQL 잠금 비교 글 — 4번 (Gap Lock 차이)

## 배경

동시성 제어 의사결정 문서(`docs/architecture/concurrency.md`)를 Codex로 리뷰한 결과, 보완 권장 사항 4건이 나왔다. 모두 PostgreSQL 내부 잠금 메커니즘에 대한 이해가 필요한 내용이다.
