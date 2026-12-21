# City Restaurant & Favorites AI Agent (`city-restaurant-ai-agent`)

🇺🇸 **English** | 🇧🇷 **[Leia em Português (README.pt-BR.md)](README.pt-BR.md)**

Built on top of [`hansmelo/spring-boot-harness`](https://github.com/hansmelo/spring-boot-harness), this application is a **Clean Architecture Spring Boot 4.2 + Spring AI 2.0** restaurant concierge agent backed by a **Vector Database (`pgvector` / `SimpleVectorStore`)**, **Google Maps (Places API v1)**, **Micrometer LLM Usage Telemetry**, and a **tenant-scoped personal Visit & Favorite Meals journal**—with full **English (`en`)** and **Brazilian Portuguese (`pt-BR`)** support across the AI Agent, REST API, and Web UI.

![Spring AI Restaurant & Favorites Agent Architecture](docs/images/city-restaurant-ai-agent-architecture-en.jpg)

---

## Key Features

1. **Zone-Based Restaurant Discovery (`North`, `South`, `East`, `West`)**
   - Semantic search + metadata filtering (`city` + `zone`) in the Spring AI `VectorStore` (`PgVectorStore` on PostgreSQL or `SimpleVectorStore` locally).
   - Understands both English (`north`, `south`, `east`, `west`, including typos like `noth`) and Portuguese (`zona norte`, `zona sul`, `zona leste`, `zona oeste`).
   - Ranked by **best Google Maps review score** (`googleRating` & `googleReviewCount`), returning top review quotes, full street address, coordinates, and direct **Google Maps links**.
2. **Live Google Places API (New) Sync + Offline Seed Catalog**
   - Pre-seeded across all 4 zones so the app works immediately out of the box without API keys.
   - Set `GOOGLE_MAPS_API_KEY` to pull live Google Maps restaurants, ratings, reviews, and locations into the Vector Database on demand (`POST /api/v1/restaurants/sync` or automatic sync).
3. **Personal Visit Reviews, Meal Log & Favorites List**
   - Record visits with the **meal eaten**, personal star rating (`1–5 ★`), review comment, zone, and restaurant location—via the Web UI, REST API, or natural-language chat with the Spring AI `@Tool` agent.
   - Strict `Principal` tenant scoping prevents cross-user IDOR (`(id, principal.getName())`), backed by JPA `@Version` optimistic locking.
4. **Bilingual English & Portuguese (`EN` / `PT-BR`)**
   - One-click **EN 🇺🇸 / PT-BR 🇧🇷** switcher in the Web UI (`http://localhost:8080`).
   - Automatic prompt language detection + `Accept-Language` / `language` support on every endpoint and RFC 7807 `ProblemDetail` error response.
5. **Live LLM & Embedding Usage Monitoring**
   - Tracks prompt, completion, total, and embedding tokens, live vs. fallback chat calls, average latency, and estimated USD cost—displayed live in the Web UI (`GET /api/v1/monitoring/llm-usage`) and exported to Spring Boot Actuator / Micrometer (`/actuator/metrics/llm.tokens.total`, `/actuator/metrics/llm.chat.requests`, `/actuator/metrics/llm.chat.latency`).
6. **Unhobbled `spring-boot-harness` Quality & Security Gates**
   - Enforces **ArchUnit** (`CleanArchTest`), **Spotless** (`google-java-format` AOSP), **JaCoCo >= 80%** instruction & branch coverage, **PMD + CPD**, and **SpotBugs + FindSecBugs** at `git commit`, `git push`, and CI.

---

## Quick Start

### Option A: Zero-Config Local Run (In-Memory Vector DB + H2 + Seed Data)

```bash
./mvnw spring-boot:run
```

Open **http://localhost:8080** in your browser (demo accounts: `foodie` / `foodie123` and `maria` / `maria123`).

### Option B: Production Mode with PostgreSQL `pgvector` + Google Gemini + Google Maps

1. Start PostgreSQL with `pgvector`:
   ```bash
   docker compose up -d
   ```
2. Export your API keys and run with the `pgvector` profile:
   ```bash
   export GEMINI_API_KEY="your-google-ai-studio-key"
   export GOOGLE_MAPS_API_KEY="your-google-places-api-key"
   export APP_DEFAULT_CITY="São Paulo"
   ./mvnw spring-boot:run -Dspring-boot.run.profiles=pgvector
   ```

---

## REST API Examples (English & Portuguese)

### 1. Ask the AI Agent (`POST /api/v1/agent/chat`)

```bash
# English
curl -u foodie:foodie123 -X POST http://localhost:8080/api/v1/agent/chat \
  -H "Content-Type: application/json" \
  -d '{"message":"Best seafood restaurants in the East zone","city":"São Paulo","language":"en"}'

# Português (salvar visita + prato comido nos favoritos via conversa)
curl -u foodie:foodie123 -X POST http://localhost:8080/api/v1/agent/chat \
  -H "Content-Type: application/json" \
  -d '{"message":"Fui ao Coco Bambu na zona leste, comi Camarão Internacional, nota 5, atendimento incrível!","city":"São Paulo","language":"pt"}'
```

### 2. Query Top Google Maps Restaurants by Zone (`GET /api/v1/restaurants`)

```bash
curl -u foodie:foodie123 "http://localhost:8080/api/v1/restaurants?zone=NORTH&city=S%C3%A3o%20Paulo&lang=pt"
```

### 3. Save a Visit Review with Meal Eaten (`POST /api/v1/favorites`)

```bash
curl -u foodie:foodie123 -X POST http://localhost:8080/api/v1/favorites \
  -H "Content-Type: application/json" \
  -d '{
    "restaurantName": "Mocotó Bar e Restaurante",
    "city": "São Paulo",
    "zone": "NORTH",
    "locationAddress": "Av. Nossa Sra. do Loreto, 1100 - Vila Medeiros",
    "mealEaten": "Baião de Dois & Dadinhos de Tapioca",
    "personalRating": 5,
    "reviewComment": "Unforgettable Northeastern flavors!",
    "favorite": true,
    "language": "en"
  }'
```

---

## Running Harness Quality Gates

```bash
./mvnw spotless:apply
./mvnw verify
```
