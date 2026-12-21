package com.example.restaurant.presentation.rest;

import com.example.restaurant.domain.model.AgentChatReply;
import com.example.restaurant.domain.model.AppLanguage;
import java.util.List;

public record ChatAgentResponse(
        String answer,
        String language,
        String city,
        String detectedZone,
        String detectedZoneLabel,
        List<RestaurantResponse> recommendedRestaurants,
        List<FavoriteVisitResponse> referencedFavorites) {

    public ChatAgentResponse {
        recommendedRestaurants =
                recommendedRestaurants == null ? List.of() : List.copyOf(recommendedRestaurants);
        referencedFavorites =
                referencedFavorites == null ? List.of() : List.copyOf(referencedFavorites);
    }

    public static ChatAgentResponse fromDomain(AgentChatReply reply) {
        AppLanguage lang = reply.language();
        String zoneCode = reply.detectedZone() == null ? null : reply.detectedZone().name();
        String zoneLabel = reply.detectedZone() == null ? null : reply.detectedZone().label(lang);
        List<RestaurantResponse> restaurants =
                reply.recommendedRestaurants().stream()
                        .map(r -> RestaurantResponse.fromDomain(r, lang))
                        .toList();
        List<FavoriteVisitResponse> favorites =
                reply.referencedFavorites().stream()
                        .map(f -> FavoriteVisitResponse.fromDomain(f, lang))
                        .toList();
        return new ChatAgentResponse(
                reply.answer(),
                lang.code(),
                reply.city(),
                zoneCode,
                zoneLabel,
                restaurants,
                favorites);
    }
}
