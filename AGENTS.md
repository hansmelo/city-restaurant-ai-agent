# Spring Boot Engineering Contract (`city-restaurant-ai-agent`)

## Stack
Java 21, Spring Boot 4.2+, Spring AI 2.0 (Google GenAI Gemini + PGVector), Maven Wrapper (`./mvnw`), Clean Architecture.

## Architecture Boundaries (Enforced by `CleanArchTest`)
- `domain.model` / `domain.port`: Pure Java entities (`Restaurant`, `FavoriteVisitReview`, `GeoLocation`, `CityZone`, `AppLanguage`), domain exceptions, and ports (zero Spring, JPA, or Jackson dependencies).
- `application`: Use cases (`RestaurantDiscoveryUseCase`, `FavoriteReviewUseCase`, `RestaurantChatUseCase`) and `@Transactional` boundaries.
- `infrastructure`: JPA entities (`*JpaEntity` with `@Version`), Spring AI `VectorStore` (`PgVectorStore` / `SimpleVectorStore`) & `@Tool` adapters, Google Places API v1 `RestClient` adapter, `SecurityConfig`, and `ClockConfig`.
- `presentation.rest`: `@RestController`, `@Valid` `record` DTOs, authenticated `Principal` scoping, bilingual (`en` / `pt-BR`) responses, and RFC 7807 `ProblemDetail` error handling.

## Domain & Security Invariants
- Scope favorite review reads and mutations by the authenticated `Principal` (`userId`) to prevent IDOR.
- Use constructor injection (`private final` fields) and `Instant` with an injected `Clock` for timestamps.
- Do not expose `domain` objects or `*JpaEntity` classes directly in REST responses.

## Completion Criteria (Enforced at Commit / Push / CI)
Before committing, run:
1. `./mvnw spotless:apply`
2. `./mvnw spotless:check pmd:check pmd:cpd-check test jacoco:report jacoco:check spotbugs:check` (>= 80% instruction & branch coverage, CleanArchTest, PMD/CPD, SpotBugs/FindSecBugs)
