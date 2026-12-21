# Spring Boot Engineering Contract

Follow `@AGENTS.md` for architecture boundaries, domain invariants, and completion criteria.

## Key Commands
- Auto-format: `./mvnw spotless:apply`
- End-of-task verification: `./mvnw verify` (runs tests, `CleanArchTest`, Spotless check, JaCoCo >= 80% coverage, PMD/CPD, and SpotBugs/FindSecBugs)
