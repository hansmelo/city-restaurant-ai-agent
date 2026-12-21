package com.example.restaurant.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class DomainModelsUnitTest {

    private static final Instant NOW = Instant.parse("2026-12-21T12:00:00Z");

    @Test
    void appLanguageDetectsExplicitAndTextualPortugueseAndEnglish() {
        assertThat(AppLanguage.fromCodeOrDetect("pt-BR", "hello")).isEqualTo(AppLanguage.PT);
        assertThat(AppLanguage.fromCodeOrDetect("en-US", "olá")).isEqualTo(AppLanguage.EN);
        assertThat(AppLanguage.fromCodeOrDetect(null, "Quais são os melhores restaurantes?"))
                .isEqualTo(AppLanguage.PT);
        assertThat(AppLanguage.fromCodeOrDetect(" ", "melhores na zona leste"))
                .isEqualTo(AppLanguage.PT);
        assertThat(AppLanguage.fromCodeOrDetect("es", "Best restaurants in east zone"))
                .isEqualTo(AppLanguage.EN);
        assertThat(AppLanguage.detectFromText(null)).isEqualTo(AppLanguage.EN);
        assertThat(AppLanguage.detectFromText("   ")).isEqualTo(AppLanguage.EN);
        assertThat(AppLanguage.PT.code()).isEqualTo("pt");
        assertThat(AppLanguage.EN.code()).isEqualTo("en");
        assertThat(AppLanguage.PT.toLocale().getLanguage()).isEqualTo("pt");
        assertThat(AppLanguage.EN.toLocale().getLanguage()).isEqualTo("en");
    }

    @Test
    void cityZoneParsesEnglishPortugueseAndCommonTypos() {
        assertThat(CityZone.parseFlexible("NORTH")).contains(CityZone.NORTH);
        assertThat(CityZone.parseFlexible("noth")).contains(CityZone.NORTH);
        assertThat(CityZone.parseFlexible("Zona Norte")).contains(CityZone.NORTH);
        assertThat(CityZone.parseFlexible("zona sul")).contains(CityZone.SOUTH);
        assertThat(CityZone.parseFlexible("leste")).contains(CityZone.EAST);
        assertThat(CityZone.parseFlexible("west")).contains(CityZone.WEST);
        assertThat(CityZone.parseFlexible(null)).isEmpty();
        assertThat(CityZone.parseFlexible("  ")).isEmpty();
        assertThat(CityZone.parseFlexible("downtown")).isEmpty();
        assertThat(CityZone.detectInText("restaurantes na zona oeste por favor"))
                .contains(CityZone.WEST);
        assertThat(CityZone.detectInText("best pizza in noth area")).contains(CityZone.NORTH);
        assertThat(CityZone.detectInText("")).isEmpty();
        assertThat(CityZone.EAST.label(AppLanguage.EN)).isEqualTo("East Zone");
        assertThat(CityZone.EAST.label(AppLanguage.PT)).isEqualTo("Zona Leste");
    }

    @Test
    void geoLocationValidatesBoundsAndGeneratesFallbackMapsUrl() {
        GeoLocation autoUrl = new GeoLocation("Av. Paulista, 1000", -23.56, -46.65, null);
        assertThat(autoUrl.googleMapsUrl()).contains("-23.56,-46.65");

        GeoLocation explicitUrl =
                new GeoLocation("Rua A, 10", -5.08, -42.80, "https://maps.google.com/?cid=1");
        assertThat(explicitUrl.googleMapsUrl()).isEqualTo("https://maps.google.com/?cid=1");

        assertThatThrownBy(() -> new GeoLocation(" ", 0.0, 0.0, null))
                .isInstanceOf(DomainValidationException.class);
        assertThatThrownBy(() -> new GeoLocation("Rua A", -91.0, 0.0, null))
                .isInstanceOf(DomainValidationException.class);
        assertThatThrownBy(() -> new GeoLocation("Rua A", 91.0, 0.0, null))
                .isInstanceOf(DomainValidationException.class);
        assertThatThrownBy(() -> new GeoLocation("Rua A", Double.NaN, 0.0, null))
                .isInstanceOf(DomainValidationException.class);
        assertThatThrownBy(() -> new GeoLocation("Rua A", 0.0, 181.0, null))
                .isInstanceOf(DomainValidationException.class);
        assertThatThrownBy(() -> new GeoLocation("Rua A", 0.0, -181.0, null))
                .isInstanceOf(DomainValidationException.class);
    }

    @Test
    void restaurantValidatesInvariantsAndLocalizesFields() {
        GeoLocation loc = new GeoLocation("Rua X, 100", -23.5, -46.6, "");
        Restaurant r =
                new Restaurant(
                        "r1",
                        "Casa Teste",
                        "São Paulo",
                        CityZone.EAST,
                        "Seafood",
                        4.9,
                        500,
                        "Amazing shrimp!",
                        "Camarão incrível!",
                        "Great seafood spot.",
                        "Ótimo restaurante de frutos do mar.",
                        loc);

        assertThat(r.localizedBestReview(AppLanguage.EN)).isEqualTo("Amazing shrimp!");
        assertThat(r.localizedBestReview(AppLanguage.PT)).isEqualTo("Camarão incrível!");
        assertThat(r.localizedSummary(AppLanguage.EN)).isEqualTo("Great seafood spot.");
        assertThat(r.localizedSummary(AppLanguage.PT))
                .isEqualTo("Ótimo restaurante de frutos do mar.");
        assertThat(r.toEmbeddingText()).contains("Casa Teste", "Zona Leste", "East Zone");

        assertThatThrownBy(
                        () ->
                                new Restaurant(
                                        "",
                                        "A",
                                        "City",
                                        CityZone.NORTH,
                                        "C",
                                        4.5,
                                        10,
                                        "en",
                                        "pt",
                                        "sen",
                                        "spt",
                                        loc))
                .isInstanceOf(DomainValidationException.class);
        assertThatThrownBy(
                        () ->
                                new Restaurant(
                                        "1",
                                        "A",
                                        "City",
                                        CityZone.NORTH,
                                        "C",
                                        5.5,
                                        10,
                                        "en",
                                        "pt",
                                        "sen",
                                        "spt",
                                        loc))
                .isInstanceOf(DomainValidationException.class);
        assertThatThrownBy(
                        () ->
                                new Restaurant(
                                        "1",
                                        "A",
                                        "City",
                                        CityZone.NORTH,
                                        "C",
                                        4.5,
                                        -1,
                                        "en",
                                        "pt",
                                        "sen",
                                        "spt",
                                        loc))
                .isInstanceOf(DomainValidationException.class);
    }

    @Test
    void favoriteVisitReviewValidatesInvariantsAndTogglesFavorite() {
        FavoriteVisitReview review =
                FavoriteVisitReview.createNew(
                        "alice",
                        "Mocotó",
                        "São Paulo",
                        CityZone.NORTH,
                        "Av. Loreto, 1100",
                        null,
                        "Baião de Dois",
                        5,
                        "Delicious meal!",
                        true,
                        NOW);

        assertThat(review.id()).isNotNull();
        assertThat(review.userId()).isEqualTo("alice");
        assertThat(review.mealEaten()).isEqualTo("Baião de Dois");
        assertThat(review.googleMapsUrl()).contains("google.com/maps");
        assertThat(review.favorite()).isTrue();
        assertThat(review.visitedAt()).isEqualTo(NOW);

        FavoriteVisitReview unfavorited = review.withFavorite(false);
        assertThat(unfavorited.favorite()).isFalse();
        assertThat(unfavorited.id()).isEqualTo(review.id());

        assertThatThrownBy(
                        () ->
                                new FavoriteVisitReview(
                                        null,
                                        "alice",
                                        "R",
                                        "C",
                                        CityZone.EAST,
                                        "Addr",
                                        "https://maps.example",
                                        "Meal",
                                        5,
                                        "Ok",
                                        true,
                                        NOW))
                .isInstanceOf(DomainValidationException.class);

        assertThatThrownBy(
                        () ->
                                FavoriteVisitReview.createNew(
                                        "alice",
                                        "R",
                                        "C",
                                        CityZone.EAST,
                                        "Addr",
                                        "https://maps.example",
                                        "Meal",
                                        6,
                                        "Too high",
                                        true,
                                        NOW))
                .isInstanceOf(DomainValidationException.class);

        assertThatThrownBy(
                        () ->
                                FavoriteVisitReview.createNew(
                                        "alice",
                                        "R",
                                        "C",
                                        CityZone.EAST,
                                        "Addr",
                                        "https://maps.example",
                                        "Meal",
                                        0,
                                        "Too low",
                                        true,
                                        NOW))
                .isInstanceOf(DomainValidationException.class);
    }

    @Test
    void agentChatReplyEnforcesNonBlankFieldsAndImmutableLists() {
        AgentChatReply reply =
                new AgentChatReply(
                        "Hello!", AppLanguage.EN, "São Paulo", CityZone.SOUTH, null, null);
        assertThat(reply.recommendedRestaurants()).isEmpty();
        assertThat(reply.referencedFavorites()).isEmpty();

        assertThatThrownBy(
                        () ->
                                new AgentChatReply(
                                        " ",
                                        AppLanguage.EN,
                                        "São Paulo",
                                        CityZone.SOUTH,
                                        List.of(),
                                        List.of()))
                .isInstanceOf(DomainValidationException.class);
        assertThatThrownBy(
                        () ->
                                new AgentChatReply(
                                        "Hi",
                                        AppLanguage.EN,
                                        "",
                                        CityZone.SOUTH,
                                        List.of(),
                                        List.of()))
                .isInstanceOf(DomainValidationException.class);
    }

    @Test
    void llmUsageSnapshotValidatesInvariants() {
        LlmUsageSnapshot snap =
                new LlmUsageSnapshot(
                        "gemini-2.5-flash",
                        "gemini-embedding-001",
                        true,
                        3,
                        1,
                        0,
                        12,
                        400,
                        200,
                        600,
                        900,
                        512.4,
                        480.0,
                        0.000198,
                        NOW);
        assertThat(snap.totalTokens()).isEqualTo(600);

        assertThatThrownBy(
                        () ->
                                new LlmUsageSnapshot(
                                        " ", "emb", false, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, NOW))
                .isInstanceOf(DomainValidationException.class);
        assertThatThrownBy(
                        () ->
                                new LlmUsageSnapshot(
                                        "chat", "", false, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, NOW))
                .isInstanceOf(DomainValidationException.class);
    }
}
