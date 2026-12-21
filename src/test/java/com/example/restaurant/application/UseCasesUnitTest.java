package com.example.restaurant.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.restaurant.application.FavoriteReviewUseCase.RecordVisitCommand;
import com.example.restaurant.domain.model.AgentChatReply;
import com.example.restaurant.domain.model.AppLanguage;
import com.example.restaurant.domain.model.CityZone;
import com.example.restaurant.domain.model.DomainValidationException;
import com.example.restaurant.domain.model.FavoriteVisitReview;
import com.example.restaurant.domain.model.GeoLocation;
import com.example.restaurant.domain.model.LlmUsageSnapshot;
import com.example.restaurant.domain.model.Restaurant;
import com.example.restaurant.domain.port.FavoriteReviewRepositoryPort;
import com.example.restaurant.domain.port.GooglePlacesPort;
import com.example.restaurant.domain.port.LlmUsageMonitorPort;
import com.example.restaurant.domain.port.RestaurantAiAgentPort;
import com.example.restaurant.domain.port.RestaurantVectorPort;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class UseCasesUnitTest {

    private static final Instant NOW = Instant.parse("2026-12-21T12:00:00Z");
    private static final Clock FIXED_CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);

    @Mock private RestaurantVectorPort vectorPort;
    @Mock private GooglePlacesPort googlePlacesPort;
    @Mock private FavoriteReviewRepositoryPort favoriteRepository;
    @Mock private RestaurantAiAgentPort aiAgentPort;
    @Mock private LlmUsageMonitorPort llmUsageMonitorPort;

    @Test
    void discoverySortsByBestGoogleRatingAndAutoSyncsWhenEmpty() {
        RestaurantDiscoveryUseCase useCase =
                new RestaurantDiscoveryUseCase(vectorPort, googlePlacesPort, "São Paulo");

        Restaurant lower = sampleRestaurant("r1", "Bistro B", 4.6, 900);
        Restaurant higher = sampleRestaurant("r2", "Bistro A", 4.9, 1200);

        when(vectorPort.searchByCityAndZone("São Paulo", CityZone.EAST, "pasta", 10))
                .thenReturn(List.of())
                .thenReturn(List.of(lower, higher));
        when(googlePlacesPort.isLiveApiConfigured()).thenReturn(true);
        when(googlePlacesPort.fetchTopRestaurants("São Paulo", CityZone.EAST, "pasta"))
                .thenReturn(List.of(lower, higher));

        List<Restaurant> results =
                useCase.findBestRestaurantsByZone(null, CityZone.EAST, "pasta", 5);

        assertThat(results).extracting(Restaurant::name).containsExactly("Bistro A", "Bistro B");
        verify(vectorPort).upsertRestaurants(List.of(lower, higher));

        when(googlePlacesPort.fetchTopRestaurants("Campinas", CityZone.WEST, null))
                .thenReturn(List.of());
        assertThat(useCase.syncZoneFromGoogleMaps("Campinas", CityZone.WEST, null)).isEmpty();

        assertThatThrownBy(() -> useCase.findBestRestaurantsByZone("SP", null, null, 5))
                .isInstanceOf(DomainValidationException.class);
        assertThatThrownBy(() -> useCase.syncZoneFromGoogleMaps("SP", null, null))
                .isInstanceOf(DomainValidationException.class);
    }

    @Test
    void favoriteReviewUseCaseEnforcesTenantScopeAndNotFoundHandling() {
        FavoriteReviewUseCase useCase =
                new FavoriteReviewUseCase(() -> favoriteRepository, FIXED_CLOCK, "São Paulo");

        when(favoriteRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        FavoriteVisitReview saved =
                useCase.recordVisitReview(
                        "alice",
                        new RecordVisitCommand(
                                "Coco Bambu",
                                " ",
                                CityZone.EAST,
                                "Rua A, 10",
                                null,
                                "Camarão Internacional",
                                5,
                                "Amazing!",
                                true));
        assertThat(saved.city()).isEqualTo("São Paulo");
        assertThat(saved.userId()).isEqualTo("alice");

        FavoriteVisitReview savedCustomCity =
                useCase.recordVisitReview(
                        "alice",
                        new RecordVisitCommand(
                                "Mocotó",
                                "Teresina",
                                CityZone.NORTH,
                                "Rua B, 20",
                                "https://maps.example",
                                "Carne de Sol",
                                5,
                                "Great!",
                                true));
        assertThat(savedCustomCity.city()).isEqualTo("Teresina");

        when(favoriteRepository.findByIdAndUserId(saved.id(), "alice"))
                .thenReturn(Optional.of(saved));
        FavoriteVisitReview toggled = useCase.changeFavoriteStatus(saved.id(), "alice", false);
        assertThat(toggled.favorite()).isFalse();

        UUID missingId = UUID.randomUUID();
        when(favoriteRepository.findByIdAndUserId(missingId, "alice")).thenReturn(Optional.empty());
        assertThatThrownBy(() -> useCase.getReviewForUser(missingId, "alice"))
                .isInstanceOf(FavoriteReviewNotFoundException.class);

        when(favoriteRepository.eraseByIdAndUserId(saved.id(), "alice")).thenReturn(true);
        useCase.eraseReviewForUser(saved.id(), "alice");

        when(favoriteRepository.eraseByIdAndUserId(missingId, "alice")).thenReturn(false);
        assertThatThrownBy(() -> useCase.eraseReviewForUser(missingId, "alice"))
                .isInstanceOf(FavoriteReviewNotFoundException.class);
    }

    @Test
    void chatUseCaseDetectsLanguageAndZoneAndValidatesInputs() {
        RestaurantChatUseCase useCase = new RestaurantChatUseCase(aiAgentPort, "São Paulo");
        AgentChatReply expected =
                new AgentChatReply(
                        "Melhores da Zona Norte!",
                        AppLanguage.PT,
                        "São Paulo",
                        CityZone.NORTH,
                        List.of(),
                        List.of());
        when(aiAgentPort.chat(
                        eq("alice"),
                        eq("Melhores restaurantes na zona norte"),
                        eq("São Paulo"),
                        eq(CityZone.NORTH),
                        eq(AppLanguage.PT)))
                .thenReturn(expected);

        AgentChatReply reply =
                useCase.askAgent("alice", "Melhores restaurantes na zona norte", " ", null, null);
        assertThat(reply.language()).isEqualTo(AppLanguage.PT);
        assertThat(reply.detectedZone()).isEqualTo(CityZone.NORTH);

        when(aiAgentPort.chat(
                        eq("alice"),
                        eq("Best places"),
                        eq("Curitiba"),
                        eq(CityZone.SOUTH),
                        eq(AppLanguage.EN)))
                .thenReturn(expected);
        assertThat(useCase.askAgent("alice", "Best places", "Curitiba", "SOUTH", "en")).isNotNull();

        assertThatThrownBy(() -> useCase.askAgent("", "hello", null, null, "en"))
                .isInstanceOf(DomainValidationException.class);
        assertThatThrownBy(() -> useCase.askAgent(null, "hello", null, null, "en"))
                .isInstanceOf(DomainValidationException.class);
        assertThatThrownBy(() -> useCase.askAgent("alice", "  ", null, null, "en"))
                .isInstanceOf(DomainValidationException.class);
        assertThatThrownBy(() -> useCase.askAgent("alice", null, null, null, "en"))
                .isInstanceOf(DomainValidationException.class);

        LlmUsageSnapshot snap =
                new LlmUsageSnapshot(
                        "gemini-2.5-flash",
                        "gemini-embedding-001",
                        true,
                        2,
                        0,
                        0,
                        10,
                        300,
                        150,
                        450,
                        800,
                        420.0,
                        410.0,
                        0.00015,
                        NOW);
        when(llmUsageMonitorPort.currentSnapshot()).thenReturn(snap);
        LlmUsageMonitoringUseCase monitoringUseCase =
                new LlmUsageMonitoringUseCase(llmUsageMonitorPort);
        assertThat(monitoringUseCase.getUsageSnapshot()).isEqualTo(snap);
    }

    private static Restaurant sampleRestaurant(
            String id, String name, double rating, int reviewCount) {
        return new Restaurant(
                id,
                name,
                "São Paulo",
                CityZone.EAST,
                "Italian",
                rating,
                reviewCount,
                "Top pasta",
                "Melhor massa",
                "Summary EN",
                "Resumo PT",
                new GeoLocation("Rua X, 1", -23.5, -46.5, null));
    }
}
