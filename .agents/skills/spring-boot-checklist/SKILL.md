---
name: spring-boot-checklist
description: High-signal Spring Boot 4.2 + Java 21 engineering checklist covering architectural trade-offs, @Transactional/JPA pitfalls, IDOR security, and slice testing. Load on demand for non-trivial backend features without spawning subagents.
---

# Spring Boot 4.2 Engineering Checklist (Zero-Handoff Reference)

Use this checklist directly in your own context when designing or implementing non-trivial Spring Boot features—no mandatory subagent handoff required.

## 1. Architectural Trade-off Check (Before Coding Major Features)
Compare the simplest YAGNI baseline against alternatives across:
- **Consistency vs. Latency**: Synchronous DB transaction vs. transactional outbox / async events.
- **Concurrency Strategy**: Optimistic locking (`@Version`) vs. pessimistic row locks vs. idempotency keys.
- **Explicit Breakpoint**: Note the traffic or data threshold where the chosen design will need revisiting.

## 2. Spring & JPA Runtime Pitfalls (Things `javac` Won't Catch)
- **`@Transactional` Proxies**: Never self-invoke `@Transactional` methods within the same class; never hold a DB transaction open during external `RestClient` / broker I/O.
- **JPA & Hibernate**: Avoid N+1 queries (use explicit projections or fetch joins), ensure `spring.jpa.open-in-view=false`, and include `@Version` on mutable aggregates.
- **Java 21 Precision**: Compare `BigDecimal` with `compareTo()`, inject `java.time.Clock` for `Instant.now(clock)`, and configure explicit connect/read timeouts on outbound HTTP clients.

## 3. Security & API Surface
- **IDOR / Tenant Scoping**: Query repositories by `(id, principal.getName())` or `(id, tenantId)`, never by path `{id}` alone.
- **Boundary Validation**: Use Java `record` DTOs with Jakarta `@Valid` constraints (`@NotNull`, `@Positive`, `@Size`, `@DecimalMax`) and return RFC 7807 `ProblemDetail` errors without leaking stack traces or PII.

## 4. Spring Boot 4.2 Test Pyramid (>= 80% JaCoCo Gate)
- **Domain & Use Cases**: Pure JUnit 5 + AssertJ + Mockito tests (millisecond execution, cover edge/error branches).
- **REST Slice**: `@WebMvcTest` (`org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest`) + `@Import(SecurityConfig.class)` covering 200/201, 400 validation, and 401/403 auth.
- **Persistence Slice**: `@DataJpaTest` (`org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest`) or `@ServiceConnection` Testcontainers PostgreSQL.
