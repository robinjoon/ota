# 모니터링 설계

> 구현 불필요. 운영 환경 기준의 설계만 기술한다.

## 1. 핵심 모니터링 지표

| 카테고리 | 지표 | 알림 기준 |
|---------|------|----------|
| **API** | 응답 시간 (p50, p95, p99) | p99 > 3초 |
| **API** | 에러율 (4xx, 5xx) | 5xx > 1% |
| **예약** | 동시성 충돌 횟수 | 급증 시 |
| **예약** | 예약 성공/실패 비율 | 실패율 > 10% |
| **재고** | 재고 부족 발생 빈도 | 특정 숙소 집중 시 |
| **Supplier** | API 응답 시간 | > 3초 |
| **Supplier** | 호출 실패율 | > 5% |
| **DB** | 커넥션 풀 사용률 | > 80% |
| **DB** | 슬로우 쿼리 수 | 발생 시 |

---

## 2. 기술 스택

```
[Application] → Micrometer → Prometheus → Grafana (대시보드 + 알림)
     │
     └─→ Logback → ELK Stack (Elasticsearch + Logstash + Kibana)
```

| 계층 | 도구 | 역할 |
|------|------|------|
| 메트릭 수집 | Micrometer | Spring Boot에 내장, 코드 변경 최소화 |
| 메트릭 저장 | Prometheus | 시계열 데이터 저장, 스크레이핑 방식 |
| 시각화 | Grafana | 대시보드, 알림 설정 |
| 로그 수집 | ELK Stack | 구조화된 로그 검색, 분석 |
| 알림 | Grafana Alerting | Slack/PagerDuty 연동 |

---

## 3. Spring Boot Actuator 설정

```yaml
management:
  endpoints:
    web:
      exposure:
        include: health, metrics, prometheus
  endpoint:
    health:
      show-details: when-authorized
  metrics:
    tags:
      application: ota-platform
```

---

## 4. 커스텀 메트릭 (설계)

표준 메트릭 외에 비즈니스 메트릭을 추가로 수집한다.

```kotlin
// 예약 성공/실패 카운터
@Service
class BookingService(
    private val meterRegistry: MeterRegistry
) {
    fun createBooking(...) {
        try {
            // ...
            meterRegistry.counter("booking.created", "status", "success").increment()
        } catch (e: InventoryNotAvailableException) {
            meterRegistry.counter("booking.created", "status", "inventory_exhausted").increment()
            throw e
        }
    }
}

// Supplier 응답 시간
@Component
class SupplierMetricsInterceptor {
    fun measure(supplier: String, block: () -> T): T {
        val timer = Timer.builder("supplier.api.duration")
            .tag("supplier", supplier)
            .register(meterRegistry)
        return timer.recordCallable(block)
    }
}
```

---

## 5. 대시보드 구성 (Grafana)

| 패널 | 지표 | 목적 |
|------|------|------|
| API Overview | RPS, 응답 시간 분포, 에러율 | 전체 트래픽 상태 파악 |
| Booking Funnel | 검색 → 예약 시도 → 성공/실패 | 전환율 모니터링 |
| Inventory Pressure | 재고 부족 발생 빈도, 숙소별 분포 | 인기 숙소 재고 관리 |
| Supplier Health | 응답 시간, 실패율, Circuit Breaker 상태 | 외부 연동 안정성 |
| DB Health | 커넥션 풀, 슬로우 쿼리, 락 대기 시간 | DB 병목 감지 |
