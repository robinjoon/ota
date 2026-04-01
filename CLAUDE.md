# OTA 숙박 플랫폼

## 기술 스택

- Java 21, Kotlin 1.9, Spring Boot 3.5, Gradle Kotlin DSL
- Spring Data JPA, PostgreSQL
- SpringDoc 2.8.16 (API 문서 자동화)

## 아키텍처

모듈러 모놀리스. 상세는 `docs/architecture/overview.md` 참조.
레이어/모듈별 구현 가이드는 `docs/layers/`, `docs/modules/` — **PreToolUse 훅이 자동으로 읽기를 강제함.**

## 컨벤션

- 패키지: `com.ota.{module}.{layer}` (e.g., `com.ota.booking.domain`)
- 커밋: `{prefix}: 한국어 메시지` (feat, fix, docs, test, refactor, chore)
- API 응답: `ApiResponse<T>` 래퍼 필수
- 에러: `GlobalExceptionHandler`에서 처리, Controller에서 try-catch 금지
- 다른 모듈 참조: ID(Long)로만, cross-module JPA association 금지

## 테스트

단위 테스트는 TDD로 작성한다 (RED → GREEN → REFACTOR).
통합/동시성/성능 테스트는 구현 후 작성한다.
상세 정책은 `docs/layers/test.md` 참조.

## Progress Journal

- 위치: `docs/progress-journal/day{N}.md`
- **Progress Journal 파일은 커밋하지 않는다.** 사용자가 직접 커밋한다.
- 작업 종료 시 해당 일차의 저널을 갱신 또는 생성한다.
- 초안은 AI가 작성하고, 사용자가 검토·수정한다.
