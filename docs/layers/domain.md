# Domain 레이어 구현 가이드

이 문서는 `{module}/domain/` 패키지 하위의 모든 코드에 적용된다.

## 위치하는 것

- Entity (`@Entity`)
- Enum (상태, 유형 등)
- Value Object (임베디드 또는 별도 클래스)
- 도메인 이벤트 클래스

## 의존 규칙

**허용하는 import:**
- `jakarta.persistence.*` — JPA 어노테이션
- `java.time.*`, `java.math.*` 등 — JDK 표준 라이브러리
- 같은 모듈의 `domain` 패키지 내 다른 클래스
- `com.ota.common.domain.*` — BaseEntity 등 공통 도메인
- `com.ota.common.exception.*` — BusinessException 하위 클래스

**금지하는 import:**
- `..controller..`, `..service..`, `..repository..`, `..config..` — 다른 레이어
- 다른 모듈의 `domain` 클래스 — 모듈 간 직접 참조 금지 (common 제외)
- Spring 어노테이션 (`@Service`, `@Component`, `@Transactional` 등)

## Entity 작성 패턴

```kotlin
@Entity
@Table(name = "accommodations")
class Accommodation(

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long = 0L,

    @Column(nullable = false)
    var name: String,

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    var status: AccommodationStatus = AccommodationStatus.PENDING,

    // 다른 모듈 참조: Entity가 아닌 ID
    @Column(nullable = false)
    val partnerId: Long,

    @Column(nullable = false, updatable = false)
    val createdAt: LocalDateTime = LocalDateTime.now(),

    @Column(nullable = false)
    var updatedAt: LocalDateTime = LocalDateTime.now(),

) {
    // 상태 변경은 반드시 메서드를 통해 (직접 setter 호출 금지)
    fun approve() {
        if (status != AccommodationStatus.PENDING) {
            throw InvalidStateException(message = "PENDING 상태에서만 승인할 수 있습니다. 현재: $status")
        }
        status = AccommodationStatus.APPROVED
    }

    fun deactivate() {
        if (status != AccommodationStatus.APPROVED) {
            throw InvalidStateException(message = "APPROVED 상태에서만 비활성화할 수 있습니다. 현재: $status")
        }
        status = AccommodationStatus.INACTIVE
    }
}
```

### 핵심 원칙

1. **불변식은 엔티티 내부에서 보호한다** — `approve()`, `cancel()` 등 상태 전이 메서드를 제공한다. Kotlin + JPA(`allOpen`)에서는 `private set`이 컴파일 에러이므로 `var`를 사용하되, 외부에서 직접 setter를 호출하지 않는다 (컨벤션으로 관리)
2. **다른 모듈 참조는 ID로** — `val partnerId: Long` (O), `val partner: Partner` (X)
3. **`@ManyToOne`, `@OneToMany` 등 JPA 연관은 같은 모듈 내에서만** — 다른 모듈 간에는 사용하지 않는다
4. **생성자에서 기본값 제공** — `id = 0L`, `createdAt = LocalDateTime.now()` 등
5. **예외는 `BusinessException` 하위 클래스를 사용한다** — 상세 규칙은 [예외 처리 가이드](exception.md) 참조

## Enum 작성 패턴

```kotlin
enum class AccommodationStatus {
    PENDING,    // 등록 대기 (Admin 승인 전)
    APPROVED,   // 승인됨 (고객에게 노출)
    INACTIVE,   // 비활성 (파트너가 비활성화 또는 Admin이 반려)
}
```

## BaseEntity (공통)

반복되는 `id`, `createdAt`, `updatedAt`는 `common/domain/BaseEntity.kt`에 정의한다.
개별 Entity는 이를 상속받는다. Spring Data JPA Auditing을 사용한다.

**필수 조건**: `OtaApplication`에 `@EnableJpaAuditing`이 선언되어 있어야 한다.

```kotlin
@MappedSuperclass
@EntityListeners(AuditingEntityListener::class)
abstract class BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long = 0L

    @CreatedDate
    @Column(nullable = false, updatable = false)
    var createdAt: LocalDateTime = LocalDateTime.MIN
        protected set

    @LastModifiedDate
    @Column(nullable = false)
    var updatedAt: LocalDateTime = LocalDateTime.MIN
        protected set
}
```

- `@CreatedDate` / `@LastModifiedDate`로 자동 설정 — 수동으로 `LocalDateTime.now()`를 넣지 않는다
- `protected set`으로 외부에서 직접 변경 방지
