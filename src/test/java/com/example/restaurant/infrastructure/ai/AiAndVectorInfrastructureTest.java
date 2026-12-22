package com.example.restaurant.infrastructure.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.example.restaurant.application.FavoriteReviewUseCase;
import com.example.restaurant.application.RestaurantDiscoveryUseCase;
import com.example.restaurant.domain.model.AgentChatReply;
import com.example.restaurant.domain.model.AppLanguage;
import com.example.restaurant.domain.model.CityZone;
import com.example.restaurant.domain.model.FavoriteVisitReview;
import com.example.restaurant.domain.model.LlmUsageSnapshot;
import com.example.restaurant.domain.model.Restaurant;
import com.example.restaurant.domain.port.FavoriteReviewRepositoryPort;
import com.example.restaurant.domain.port.GooglePlacesPort;
import com.example.restaurant.infrastructure.config.ClockConfig;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.metadata.ChatResponseMetadata;
import org.springframework.ai.chat.metadata.Usage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.vectorstore.SimpleVectorStore;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.context.support.ResourceBundleMessageSource;
import org.springframework.jdbc.core.JdbcTemplate;

class AiAndVectorInfrastructureTest {

    private static final Instant NOW = Instant.parse("2026-12-21T12:00:00Z");

    private VectorStoreRestaurantAdapter vectorAdapter;
    private RestaurantDiscoveryUseCase discoveryUseCase;
    private FavoriteReviewUseCase favoriteUseCase;
    private ResourceBundleMessageSource messageSource;
    private SimpleMeterRegistry meterRegistry;
    private MicrometerLlmUsageTracker usageTracker;

    @BeforeEach
    void setUp() {
        DeterministicMultilingualEmbeddingModel embeddingModel =
                new DeterministicMultilingualEmbeddingModel(128);
        assertThat(embeddingModel.embed((Document) null)).hasSize(128);
        assertThat(embeddingModel.embed("   ")).hasSize(128);
        assertThat(embeddingModel.embed("a !")).hasSize(128);

        VectorStore simpleStore = SimpleVectorStore.builder(embeddingModel).build();
        vectorAdapter = new VectorStoreRestaurantAdapter(singleObjectProvider(simpleStore));

        RestaurantVectorSeedInitializer seeder =
                new RestaurantVectorSeedInitializer(vectorAdapter, "São Paulo");
        seeder.run(new DefaultApplicationArguments());
        seeder.run(new DefaultApplicationArguments());

        GooglePlacesPort noOpMaps =
                new GooglePlacesPort() {
                    @Override
                    public List<Restaurant> fetchTopRestaurants(
                            String city, CityZone zone, String cuisineHint) {
                        return List.of();
                    }

                    @Override
                    public boolean isLiveApiConfigured() {
                        return false;
                    }
                };
        discoveryUseCase = new RestaurantDiscoveryUseCase(vectorAdapter, noOpMaps, "São Paulo");

        InMemoryFavoriteRepo favRepo = new InMemoryFavoriteRepo();
        favoriteUseCase =
                new FavoriteReviewUseCase(
                        singleObjectProvider(favRepo),
                        Clock.fixed(NOW, ZoneOffset.UTC),
                        "São Paulo");

        messageSource = new ResourceBundleMessageSource();
        messageSource.setBasename("messages");
        messageSource.setDefaultEncoding("UTF-8");

        meterRegistry = new SimpleMeterRegistry();
        usageTracker =
                new MicrometerLlmUsageTracker(
                        singleObjectProvider(meterRegistry),
                        Clock.fixed(NOW, ZoneOffset.UTC),
                        "test-gemini-key",
                        "gemini-2.5-flash",
                        "gemini-embedding-001");
    }

    @Test
    void vectorStoreSearchesAllFourZonesAndHandlesIdempotentUpserts() {
        assertThat(new ClockConfig().systemClock()).isNotNull();
        assertThat(vectorAdapter.countIndexed()).isEqualTo(12);

        List<Restaurant> north =
                discoveryUseCase.findBestRestaurantsByZone("São Paulo", CityZone.NORTH, null, 5);
        List<Restaurant> south =
                discoveryUseCase.findBestRestaurantsByZone(
                        "São Paulo", CityZone.SOUTH, "frutos do mar", 5);
        List<Restaurant> east =
                discoveryUseCase.findBestRestaurantsByZone("São Paulo", CityZone.EAST, "pizza", 5);
        List<Restaurant> west =
                discoveryUseCase.findBestRestaurantsByZone("São Paulo", CityZone.WEST, "vegano", 5);
        List<Restaurant> unseededCity =
                discoveryUseCase.findBestRestaurantsByZone(
                        "UnknownCity", CityZone.NORTH, "sushi", 5);

        assertThat(north).isNotEmpty().allMatch(r -> r.zone() == CityZone.NORTH);
        assertThat(south).isNotEmpty().allMatch(r -> r.zone() == CityZone.SOUTH);
        assertThat(east).isNotEmpty().allMatch(r -> r.zone() == CityZone.EAST);
        assertThat(west).isNotEmpty().allMatch(r -> r.zone() == CityZone.WEST);
        assertThat(unseededCity).isEmpty();

        vectorAdapter.upsertRestaurants(List.of(north.get(0)));
        vectorAdapter.upsertRestaurants(List.of());
        vectorAdapter.upsertRestaurants(null);
        assertThat(vectorAdapter.countIndexed()).isEqualTo(12);
    }

    @Test
    void agentToolsSearchSaveAndListFavoritesScopedToUser() {
        RestaurantAgentTools tools =
                new RestaurantAgentTools(
                        "alice",
                        "São Paulo",
                        AppLanguage.PT,
                        discoveryUseCase,
                        () -> favoriteUseCase);

        var zoneResults = tools.searchRestaurantsByZone("Zona Leste", "camarão", "São Paulo");
        assertThat(zoneResults).isNotEmpty();
        assertThat(tools.collectedRestaurants()).isNotEmpty();
        assertThat(tools.lastQueriedZone()).isEqualTo(CityZone.EAST);

        var savedView =
                tools.saveVisitReviewAndFavorite(
                        "Coco Bambu Anália Franco", "leste", "", "Camarão Internacional", 5, "");
        assertThat(savedView.mealEaten()).isEqualTo("Camarão Internacional");
        assertThat(savedView.zone()).isEqualTo("Zona Leste");

        var savedCustomAddr =
                tools.saveVisitReviewAndFavorite(
                        "Maní",
                        "WEST",
                        "Rua Joaquim Antunes, 210",
                        "Peixe no Tucupi",
                        5,
                        "Sublime!");
        assertThat(savedCustomAddr.locationAddress()).isEqualTo("Rua Joaquim Antunes, 210");

        var myFavs = tools.listMyFavoriteRestaurants();
        assertThat(myFavs).hasSize(2);
        assertThat(tools.collectedFavorites()).hasSize(2);
    }

    @Test
    void localBilingualOrchestratorHandlesEnglishAndPortugueseFlows() {
        ObjectProvider<ChatModel> emptyProvider = emptyObjectProvider();
        SpringAiRestaurantAgentAdapter agent =
                new SpringAiRestaurantAgentAdapter(
                        emptyProvider,
                        discoveryUseCase,
                        singleObjectProvider(favoriteUseCase),
                        singleObjectProvider(usageTracker),
                        messageSource);

        AgentChatReply askZonePt =
                agent.chat("alice", "Quero jantar hoje", "São Paulo", null, AppLanguage.PT);
        assertThat(askZonePt.answer()).contains("Zona Norte", "Zona Sul");

        AgentChatReply askZoneEn =
                agent.chat(
                        "alice", "Where should I eat tonight?", "São Paulo", null, AppLanguage.EN);
        assertThat(askZoneEn.answer()).contains("North", "South", "East", "West");

        AgentChatReply emptyFavs =
                agent.chat(
                        "alice", "Show my favorite restaurants", "São Paulo", null, AppLanguage.EN);
        assertThat(emptyFavs.referencedFavorites()).isEmpty();

        AgentChatReply emptyCityZone =
                agent.chat(
                        "alice",
                        "Best restaurants in east zone",
                        "Atlantis",
                        CityZone.EAST,
                        AppLanguage.EN);
        assertThat(emptyCityZone.recommendedRestaurants()).isEmpty();

        AgentChatReply eastEn =
                agent.chat(
                        "alice",
                        "Best restaurants in the East zone",
                        "São Paulo",
                        null,
                        AppLanguage.EN);
        assertThat(eastEn.recommendedRestaurants()).isNotEmpty();
        assertThat(eastEn.answer()).contains("Google Maps");

        AgentChatReply savePt =
                agent.chat(
                        "alice",
                        "Fui ao Mocotó na zona norte, comi Baião de Dois, nota 5, sensacional!",
                        "São Paulo",
                        CityZone.NORTH,
                        AppLanguage.PT);
        assertThat(savePt.referencedFavorites()).hasSize(1);
        assertThat(savePt.referencedFavorites().get(0).mealEaten()).contains("Baião de Dois");

        AgentChatReply saveEnDefaultRating =
                agent.chat(
                        "alice",
                        "Save my review: had Steak Tartare, awesome!",
                        "São Paulo",
                        null,
                        AppLanguage.EN);
        assertThat(saveEnDefaultRating.referencedFavorites()).hasSize(1);

        AgentChatReply saveEnStars =
                agent.chat(
                        "alice",
                        "I went to Fogo de Chão in south zone, 4 stars!",
                        "São Paulo",
                        CityZone.SOUTH,
                        AppLanguage.EN);
        assertThat(saveEnStars.referencedFavorites().get(0).personalRating()).isEqualTo(4);

        AgentChatReply listPt =
                agent.chat(
                        "alice",
                        "Quais são meus restaurantes favoritos?",
                        "São Paulo",
                        null,
                        AppLanguage.PT);
        assertThat(listPt.referencedFavorites()).hasSize(3);
        assertThat(listPt.answer()).contains("Mocotó", "Prato:");

        AgentChatReply listEn =
                agent.chat("alice", "Show my favorites list", "São Paulo", null, AppLanguage.EN);
        assertThat(listEn.answer()).contains("Meal:");
    }

    @Test
    void springAiChatClientIntegrationUsesConfiguredChatModelAndHandlesBlankReply() {
        ChatResponseMetadata metadata =
                ChatResponseMetadata.builder()
                        .usage(
                                new Usage() {
                                    @Override
                                    public Integer getPromptTokens() {
                                        return 140;
                                    }

                                    @Override
                                    public Integer getCompletionTokens() {
                                        return 60;
                                    }

                                    @Override
                                    public Object getNativeUsage() {
                                        return null;
                                    }
                                })
                        .build();
        ChatModel stubModel =
                (Prompt prompt) ->
                        new ChatResponse(
                                List.of(
                                        new Generation(
                                                new AssistantMessage(
                                                        "Top pick in East Zone: Coco Bambu"
                                                                + " (4.8★)!"))),
                                metadata);
        SpringAiRestaurantAgentAdapter agent =
                new SpringAiRestaurantAgentAdapter(
                        singleObjectProvider(stubModel),
                        discoveryUseCase,
                        singleObjectProvider(favoriteUseCase),
                        singleObjectProvider(usageTracker),
                        messageSource);

        AgentChatReply reply =
                agent.chat(
                        "alice",
                        "Best restaurants in East zone",
                        "São Paulo",
                        CityZone.EAST,
                        AppLanguage.EN);
        assertThat(reply.answer()).contains("Coco Bambu");
        ChatModel wrapped =
                SpringAiRestaurantAgentAdapter.instrumentChatModel(stubModel, usageTracker);
        assertThat(wrapped.getOptions()).isNotNull();

        ChatModel blankModel =
                (Prompt prompt) ->
                        new ChatResponse(List.of(new Generation(new AssistantMessage("   "))));
        SpringAiRestaurantAgentAdapter blankAgent =
                new SpringAiRestaurantAgentAdapter(
                        singleObjectProvider(blankModel),
                        discoveryUseCase,
                        singleObjectProvider(favoriteUseCase),
                        emptyObjectProvider(),
                        messageSource);
        AgentChatReply fallbackReply =
                blankAgent.chat("alice", "Melhores da zona sul", "São Paulo", null, AppLanguage.PT);
        assertThat(fallbackReply.answer()).isNotBlank();
        ChatModel failingModel =
                (Prompt prompt) -> {
                    throw new IllegalStateException("Temporary high demand 503");
                };
        SpringAiRestaurantAgentAdapter resilientAgent =
                new SpringAiRestaurantAgentAdapter(
                        singleObjectProvider(failingModel),
                        discoveryUseCase,
                        singleObjectProvider(favoriteUseCase),
                        singleObjectProvider(usageTracker),
                        messageSource);
        assertThat(
                        resilientAgent
                                .chat(
                                        "alice",
                                        "Best restaurants in East zone",
                                        "São Paulo",
                                        CityZone.EAST,
                                        AppLanguage.EN)
                                .recommendedRestaurants())
                .isNotEmpty();

        usageTracker.recordEmbeddingCall(true, 100);
        LlmUsageSnapshot snapshot = usageTracker.currentSnapshot();
        assertThat(snapshot.liveGeminiActive()).isTrue();
        assertThat(snapshot.liveChatRequests()).isEqualTo(1);
        assertThat(snapshot.failedChatRequests()).isEqualTo(1);
        assertThat(snapshot.fallbackChatRequests()).isEqualTo(1);
        assertThat(snapshot.promptTokens()).isEqualTo(140);
        assertThat(snapshot.completionTokens()).isEqualTo(60);
        assertThat(snapshot.totalTokens()).isEqualTo(200);
        assertThat(snapshot.embeddingTokens()).isEqualTo(100);
        assertThat(snapshot.estimatedCostUsd()).isPositive();
        assertThat(meterRegistry.find("llm.tokens.total").counter().count()).isEqualTo(200.0);
    }

    @Test
    void infrastructureConfigCreatesFallbackAndGeminiBeansAndValidatesPgVectorJdbc() {
        SpringAiInfrastructureConfig config = new SpringAiInfrastructureConfig();
        EmbeddingModel emb =
                config.embeddingModel(
                        "", "text-embedding-004", 64, singleObjectProvider(usageTracker));
        assertThat(emb.dimensions()).isEqualTo(64);
        assertThat(emb.embed("seafood camarão")).hasSize(64);
        assertThat(emb.embed(new Document("local doc"))).hasSize(64);

        EmbeddingModel geminiEmb =
                config.embeddingModel(
                        "dummy-gemini-key",
                        "gemini-embedding-001",
                        64,
                        singleObjectProvider(usageTracker));
        assertThat(geminiEmb.dimensions()).isEqualTo(64);
        assertThat(geminiEmb.embed("fallback when offline")).hasSize(64);
        assertThat(geminiEmb.embed(new Document("doc fallback"))).hasSize(64);

        EmbeddingModel workingPrimary =
                SpringAiInfrastructureConfig.wrapWithFallbackAndTelemetry(
                        new DeterministicMultilingualEmbeddingModel(64),
                        new DeterministicMultilingualEmbeddingModel(64),
                        64,
                        true,
                        usageTracker::recordEmbeddingCall);
        assertThat(workingPrimary.embed("live primary success")).hasSize(64);
        assertThat(workingPrimary.embed(new Document("live doc success"))).hasSize(64);

        EmbeddingModel noTrackerEmb =
                config.embeddingModel("", "text-embedding-004", 64, emptyObjectProvider());
        assertThat(noTrackerEmb.embed("no tracker")).hasSize(64);

        MicrometerLlmUsageTracker localTracker =
                new MicrometerLlmUsageTracker(
                        emptyObjectProvider(),
                        Clock.fixed(NOW, ZoneOffset.UTC),
                        "",
                        "gemini-2.5-flash",
                        "gemini-embedding-001");
        localTracker.recordFallbackChat();
        localTracker.recordEmbeddingCall(false, 0);
        localTracker.trackChatCall(
                () -> new ChatResponse(List.of(new Generation(new AssistantMessage("ok")))));
        assertThatThrownBy(
                        () ->
                                localTracker.trackChatCall(
                                        () -> {
                                            throw new IllegalStateException("fail");
                                        }))
                .isInstanceOf(IllegalStateException.class);
        assertThat(localTracker.currentSnapshot().liveGeminiActive()).isFalse();
        assertThat(localTracker.currentSnapshot().failedChatRequests()).isEqualTo(1);

        ChatModel geminiChat =
                config.googleGenAiChatModel("dummy-gemini-key", "gemini-2.5-flash", 0.2);
        assertThat(geminiChat).isNotNull();

        VectorStore simple = config.vectorStore(emb, emptyObjectProvider(), "simple", 64);
        assertThat(simple).isInstanceOf(SimpleVectorStore.class);

        assertThatThrownBy(() -> config.vectorStore(emb, emptyObjectProvider(), "pgvector", 64))
                .isInstanceOf(IllegalStateException.class);

        JdbcTemplate mockJdbc = mock(JdbcTemplate.class);
        VectorStore pgStore =
                config.vectorStore(emb, singleObjectProvider(mockJdbc), "pgvector", 64);
        assertThat(pgStore).isNotNull();
    }

    @SuppressWarnings("unchecked")
    private static <T> ObjectProvider<T> emptyObjectProvider() {
        ObjectProvider<T> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(null);
        return provider;
    }

    @SuppressWarnings("unchecked")
    private static <T> ObjectProvider<T> singleObjectProvider(T instance) {
        ObjectProvider<T> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(instance);
        when(provider.getObject()).thenReturn(instance);
        return provider;
    }

    private static final class InMemoryFavoriteRepo implements FavoriteReviewRepositoryPort {
        private final List<FavoriteVisitReview> items = new ArrayList<>();

        @Override
        public FavoriteVisitReview save(FavoriteVisitReview review) {
            items.removeIf(i -> i.id().equals(review.id()));
            items.add(review);
            return review;
        }

        @Override
        public List<FavoriteVisitReview> findByUserId(String userId, boolean favoritesOnly) {
            return items.stream()
                    .filter(i -> i.userId().equals(userId))
                    .filter(i -> !favoritesOnly || i.favorite())
                    .toList();
        }

        @Override
        public Optional<FavoriteVisitReview> findByIdAndUserId(UUID id, String userId) {
            return items.stream()
                    .filter(i -> i.id().equals(id) && i.userId().equals(userId))
                    .findFirst();
        }

        @Override
        public boolean eraseByIdAndUserId(UUID id, String userId) {
            return items.removeIf(i -> i.id().equals(id) && i.userId().equals(userId));
        }
    }
}
