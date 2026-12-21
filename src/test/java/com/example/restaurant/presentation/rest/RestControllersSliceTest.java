package com.example.restaurant.presentation.rest;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.restaurant.application.FavoriteReviewNotFoundException;
import com.example.restaurant.application.FavoriteReviewUseCase;
import com.example.restaurant.application.LlmUsageMonitoringUseCase;
import com.example.restaurant.application.RestaurantChatUseCase;
import com.example.restaurant.application.RestaurantDiscoveryUseCase;
import com.example.restaurant.domain.model.AgentChatReply;
import com.example.restaurant.domain.model.AppLanguage;
import com.example.restaurant.domain.model.CityZone;
import com.example.restaurant.domain.model.FavoriteVisitReview;
import com.example.restaurant.domain.model.GeoLocation;
import com.example.restaurant.domain.model.LlmUsageSnapshot;
import com.example.restaurant.domain.model.Restaurant;
import com.example.restaurant.infrastructure.security.SecurityConfig;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.client.RestClientException;

@WebMvcTest({
    RestaurantController.class,
    FavoriteReviewController.class,
    RestaurantAgentChatController.class,
    LlmMonitoringController.class
})
@Import({SecurityConfig.class, GlobalExceptionHandler.class})
class RestControllersSliceTest {

    private static final Instant NOW = Instant.parse("2026-12-21T12:00:00Z");

    @Autowired private MockMvc mockMvc;

    @MockitoBean private RestaurantDiscoveryUseCase discoveryUseCase;
    @MockitoBean private FavoriteReviewUseCase favoriteReviewUseCase;
    @MockitoBean private RestaurantChatUseCase chatUseCase;
    @MockitoBean private LlmUsageMonitoringUseCase monitoringUseCase;

    @Test
    void unauthenticatedApiRequestsReturn401ForBrowserAndAjax() throws Exception {
        mockMvc.perform(get("/api/v1/favorites")).andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/v1/favorites").header("X-Requested-With", "XMLHttpRequest"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser(username = "foodie")
    void searchAndSyncRestaurantsSupportEnglishAndPortugueseAndValidateZone() throws Exception {
        Restaurant r = sampleRestaurant();

        when(discoveryUseCase.findBestRestaurantsByZone("São Paulo", CityZone.EAST, null, 6))
                .thenReturn(List.of(r));

        mockMvc.perform(
                        get("/api/v1/restaurants")
                                .param("zone", "leste")
                                .param("city", "São Paulo")
                                .param("lang", "pt"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].zoneLabel").value("Zona Leste"))
                .andExpect(jsonPath("$[0].bestGoogleReview").value("Melhor camarão!"));

        mockMvc.perform(
                        get("/api/v1/restaurants")
                                .param("zone", "EAST")
                                .param("city", "São Paulo")
                                .header(HttpHeaders.ACCEPT_LANGUAGE, "en-US"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].zoneLabel").value("East Zone"));

        mockMvc.perform(
                        get("/api/v1/restaurants")
                                .param("zone", "invalid-zone")
                                .header(HttpHeaders.ACCEPT_LANGUAGE, "pt-BR"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").isNotEmpty());

        when(discoveryUseCase.syncZoneFromGoogleMaps("São Paulo", CityZone.NORTH, "steak"))
                .thenReturn(List.of(r));

        mockMvc.perform(
                        post("/api/v1/restaurants/sync")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        """
{"zone":"NORTH","city":"São Paulo","cuisineHint":"steak","language":"en"}
"""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Coco Bambu"));

        mockMvc.perform(
                        post("/api/v1/restaurants/sync")
                                .contentType(MediaType.APPLICATION_JSON)
                                .header(HttpHeaders.ACCEPT_LANGUAGE, "pt-BR")
                                .content("{\"zone\":\"bad-zone\"}"))
                .andExpect(status().isBadRequest());

        when(discoveryUseCase.syncZoneFromGoogleMaps("Rio", CityZone.SOUTH, null))
                .thenThrow(new RestClientException("Upstream Google Maps error"));

        mockMvc.perform(
                        post("/api/v1/restaurants/sync")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"zone\":\"SOUTH\",\"city\":\"Rio\"}"))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.title").value("External Maps API Error"));
    }

    @Test
    @WithMockUser(username = "foodie")
    void favoriteReviewEndpointsEnforcePrincipalScopeAndValidation() throws Exception {
        FavoriteVisitReview saved = sampleFavorite();

        when(favoriteReviewUseCase.recordVisitReview(eq("foodie"), any())).thenReturn(saved);
        when(favoriteReviewUseCase.listUserReviews("foodie", true)).thenReturn(List.of(saved));
        when(favoriteReviewUseCase.getReviewForUser(saved.id(), "foodie")).thenReturn(saved);
        when(favoriteReviewUseCase.changeFavoriteStatus(saved.id(), "foodie", false))
                .thenReturn(saved.withFavorite(false));

        mockMvc.perform(
                        post("/api/v1/favorites")
                                .contentType(MediaType.APPLICATION_JSON)
                                .header(HttpHeaders.ACCEPT_LANGUAGE, "pt-BR")
                                .content(
                                        """
                                        {
                                          "restaurantName": "Mocotó",
                                          "city": "São Paulo",
                                          "zone": "Zona Norte",
                                          "locationAddress": "Av. Loreto, 1100",
                                          "mealEaten": "Baião de Dois",
                                          "personalRating": 5,
                                          "reviewComment": "Sensacional!"
                                        }
                                        """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.userId").value("foodie"))
                .andExpect(jsonPath("$.mealEaten").value("Baião de Dois"))
                .andExpect(jsonPath("$.zoneLabel").value("Zona Norte"));

        mockMvc.perform(
                        post("/api/v1/favorites")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        """
                                        {
                                          "restaurantName": "Mocotó",
                                          "zone": "INVALID",
                                          "locationAddress": "Av. Loreto, 1100",
                                          "mealEaten": "Baião de Dois",
                                          "personalRating": 5,
                                          "reviewComment": "Sensacional!",
                                          "favorite": false
                                        }
                                        """))
                .andExpect(status().isBadRequest());

        mockMvc.perform(
                        post("/api/v1/favorites")
                                .contentType(MediaType.APPLICATION_JSON)
                                .header(HttpHeaders.ACCEPT_LANGUAGE, "pt-BR")
                                .content("{\"restaurantName\":\"\",\"personalRating\":9}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));

        mockMvc.perform(get("/api/v1/favorites").param("lang", "en"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].zoneLabel").value("North Zone"));

        mockMvc.perform(get("/api/v1/favorites/" + saved.id()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.restaurantName").value("Mocotó"));

        mockMvc.perform(
                        patch("/api/v1/favorites/" + saved.id() + "/favorite")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"favorite\":false,\"language\":\"en\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.favorite").value(false));

        mockMvc.perform(delete("/api/v1/favorites/" + saved.id()))
                .andExpect(status().isNoContent());

        UUID missing = UUID.randomUUID();
        doThrow(new FavoriteReviewNotFoundException(missing))
                .when(favoriteReviewUseCase)
                .eraseReviewForUser(missing, "foodie");

        mockMvc.perform(delete("/api/v1/favorites/" + missing).param("lang", "pt"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    @WithMockUser(username = "foodie")
    void chatEndpointReturnsStructuredBilingualReplyWithCardsAndHeaderFallback() throws Exception {
        AgentChatReply replyWithCards =
                new AgentChatReply(
                        "Melhores da Zona Sul!",
                        AppLanguage.PT,
                        "São Paulo",
                        CityZone.SOUTH,
                        List.of(sampleRestaurant()),
                        List.of(sampleFavorite()));
        when(chatUseCase.askAgent("foodie", "Restaurantes na zona sul", "São Paulo", null, "pt"))
                .thenReturn(replyWithCards);

        mockMvc.perform(
                        post("/api/v1/agent/chat")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        """
{"message":"Restaurantes na zona sul","city":"São Paulo","language":"pt"}
"""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.language").value("pt"))
                .andExpect(jsonPath("$.detectedZone").value("SOUTH"))
                .andExpect(jsonPath("$.detectedZoneLabel").value("Zona Sul"))
                .andExpect(jsonPath("$.recommendedRestaurants[0].name").value("Coco Bambu"))
                .andExpect(jsonPath("$.referencedFavorites[0].restaurantName").value("Mocotó"));

        AgentChatReply noZoneReply =
                new AgentChatReply(
                        "Pick a zone", AppLanguage.EN, "São Paulo", null, List.of(), List.of());
        when(chatUseCase.askAgent("foodie", "Hello", null, null, "en-US")).thenReturn(noZoneReply);

        mockMvc.perform(
                        post("/api/v1/agent/chat")
                                .contentType(MediaType.APPLICATION_JSON)
                                .header(HttpHeaders.ACCEPT_LANGUAGE, "en-US")
                                .content("{\"message\":\"Hello\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.detectedZone").isEmpty());

        LlmUsageSnapshot snapshot =
                new LlmUsageSnapshot(
                        "gemini-2.5-flash",
                        "gemini-embedding-001",
                        true,
                        5,
                        1,
                        0,
                        16,
                        500,
                        250,
                        750,
                        1200,
                        615.2,
                        590.0,
                        0.000249,
                        NOW);
        when(monitoringUseCase.getUsageSnapshot()).thenReturn(snapshot);

        mockMvc.perform(get("/api/v1/monitoring/llm-usage"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.chatModel").value("gemini-2.5-flash"))
                .andExpect(jsonPath("$.totalTokens").value(750))
                .andExpect(jsonPath("$.liveGeminiActive").value(true));
    }

    private static Restaurant sampleRestaurant() {
        return new Restaurant(
                "sp-east-1",
                "Coco Bambu",
                "São Paulo",
                CityZone.EAST,
                "Seafood",
                4.8,
                2000,
                "Top shrimp!",
                "Melhor camarão!",
                "Summary EN",
                "Resumo PT",
                new GeoLocation("Rua A, 100", -23.55, -46.56, null));
    }

    private static FavoriteVisitReview sampleFavorite() {
        return FavoriteVisitReview.createNew(
                "foodie",
                "Mocotó",
                "São Paulo",
                CityZone.NORTH,
                "Av. Loreto, 1100",
                null,
                "Baião de Dois",
                5,
                "Sensacional!",
                true,
                NOW);
    }
}
