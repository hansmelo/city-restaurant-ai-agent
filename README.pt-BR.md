# Agente IA de Restaurantes & Favoritos da Cidade (`city-restaurant-ai-agent`)

🇧🇷 **Português** | 🇺🇸 **[Read in English (README.md)](README.md)**

Construído sobre a base [`hansmelo/spring-boot-harness`](https://github.com/hansmelo/spring-boot-harness), este projeto implementa um **Agente de IA Gastronômico com Spring Boot 4.2 + Spring AI 2.0**, **Banco de Dados Vetorial (`pgvector` / `SimpleVectorStore`)**, integração com **Google Maps (Places API v1)** e **diário pessoal de visitas, pratos degustados e restaurantes favoritos** — totalmente bilíngue em **Português (`pt-BR`)** e **Inglês (`en`)**.

---

## Funcionalidades Principais

1. **Busca de Restaurantes por Zona da Cidade (`Zona Norte`, `Zona Sul`, `Zona Leste`, `Zona Oeste`)**
   - Busca semântica vetorial combinada com filtro de metadados (`city` + `zone`) no `VectorStore` do Spring AI (`PgVectorStore` no PostgreSQL ou `SimpleVectorStore` em modo local).
   - Compreende comandos em Português (`norte`, `sul`, `leste`, `oeste`, `zona norte`...) e Inglês (`north`, `noth`, `south`, `east`, `west`).
   - Ordena pelos **melhores reviews do Google Maps** (`googleRating` e número de avaliações), exibindo destaque da melhor avaliação, endereço completo, coordenadas e **link direto para o Google Maps**.
2. **Sincronização com Google Places API (New) + Catálogo Vetorial Pré-carregado**
   - Já inicia com restaurantes pré-indexados nas 4 zonas para funcionar imediatamente mesmo sem chaves externas.
   - Ao configurar `GOOGLE_MAPS_API_KEY`, sincroniza restaurantes reais, notas, avaliações e localização diretamente do Google Maps para o banco vetorial (`POST /api/v1/restaurants/sync`).
3. **Registro de Visita com o Prato Comido & Lista de Favoritos**
   - Salve sua avaliação quando for a um restaurante informando **qual refeição/prato comeu**, sua nota (`1 a 5 ★`), comentário, zona e endereço — tanto pelo formulário web quanto conversando naturalmente com o agente Spring AI (`@Tool`).
   - Isolamento multiusuário por `Principal` contra IDOR (`(id, principal.getName())`) e controle de concorrência otimista com `@Version` no JPA.
4. **Interface Web, API e Mensagens em Português e Inglês (`PT-BR` / `EN`)**
   - Seletor instantâneo **PT-BR 🇧🇷 / EN 🇺🇸** na interface web (`http://localhost:8080`).
   - Detecção automática de idioma no chat, suporte ao cabeçalho `Accept-Language` e erros RFC 7807 (`ProblemDetail`) traduzidos.
5. **Monitoramento de Uso de LLM & Embeddings em Tempo Real**
   - Contabiliza tokens de entrada, saída, total e embeddings, chamadas live vs. fallback local, latência média e custo estimado em USD — exibidos ao vivo na interface web (`GET /api/v1/monitoring/llm-usage`) e exportados via Spring Boot Actuator / Micrometer (`/actuator/metrics/llm.tokens.total`, `/actuator/metrics/llm.chat.requests`, `/actuator/metrics/llm.chat.latency`).
6. **Governança e Qualidade `spring-boot-harness`**
   - Validação determinística com **ArchUnit** (`CleanArchTest`), **Spotless** (`google-java-format`), **JaCoCo >= 80%** (instruções e branches), **PMD + CPD** e **SpotBugs + FindSecBugs**.

---

## Como Executar

### Opção A: Execução Local Instantânea (Sem necessidade de chaves ou Docker)

```bash
./mvnw spring-boot:run
```

Acesse **http://localhost:8080** no navegador (contas de demonstração: `foodie` / `foodie123` e `maria` / `maria123`).

### Opção B: Modo Completo com PostgreSQL `pgvector` + Google Gemini + Google Maps

1. Suba o banco vetorial PostgreSQL `pgvector`:
   ```bash
   docker compose up -d
   ```
2. Defina suas variáveis de ambiente e inicie com o perfil `pgvector`:
   ```bash
   export GEMINI_API_KEY="sua-chave-google-ai-studio"
   export GOOGLE_MAPS_API_KEY="sua-chave-google-places"
   export APP_DEFAULT_CITY="São Paulo"
   ./mvnw spring-boot:run -Dspring-boot.run.profiles=pgvector
   ```

---

## Exemplos de Uso da API REST

### 1. Conversar com o Agente IA (`POST /api/v1/agent/chat`)

```bash
# Pedir restaurantes por zona
curl -u foodie:foodie123 -X POST http://localhost:8080/api/v1/agent/chat \
  -H "Content-Type: application/json" \
  -d '{"message":"Me indique os melhores restaurantes na zona leste","city":"São Paulo","language":"pt"}'

# Salvar visita e prato comido nos favoritos conversando
curl -u foodie:foodie123 -X POST http://localhost:8080/api/v1/agent/chat \
  -H "Content-Type: application/json" \
  -d '{"message":"Fui ao Mocotó na zona norte, comi Baião de Dois, nota 5, sensacional!","city":"São Paulo","language":"pt"}'
```

### 2. Registrar Visita e Refeição nos Favoritos (`POST /api/v1/favorites`)

```bash
curl -u foodie:foodie123 -X POST http://localhost:8080/api/v1/favorites \
  -H "Content-Type: application/json" \
  -d '{
    "restaurantName": "Coco Bambu Anália Franco",
    "city": "São Paulo",
    "zone": "Zona Leste",
    "locationAddress": "Rua Azevedo Soares, 2150 - Tatuapé",
    "mealEaten": "Camarão Internacional",
    "personalRating": 5,
    "reviewComment": "Porção generosa e sabor impecável!",
    "favorite": true,
    "language": "pt"
  }'
```

---

## Verificação Determinística (Gates do Harness)

```bash
./mvnw spotless:apply
./mvnw verify
```
