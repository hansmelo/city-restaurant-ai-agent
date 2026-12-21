package com.example.restaurant.domain.model;

import java.util.List;
import java.util.Objects;

/** Structured bilingual reply from the Restaurant AI Agent. */
public record AgentChatReply(
        String answer,
        AppLanguage language,
        String city,
        CityZone detectedZone,
        List<Restaurant> recommendedRestaurants,
        List<FavoriteVisitReview> referencedFavorites) {

    public AgentChatReply {
        if (answer == null || answer.isBlank()) {
            throw new DomainValidationException("Agent reply answer must not be blank");
        }
        Objects.requireNonNull(language, "Agent reply language must not be null");
        if (city == null || city.isBlank()) {
            throw new DomainValidationException("Agent reply city must not be blank");
        }
        recommendedRestaurants =
                recommendedRestaurants == null ? List.of() : List.copyOf(recommendedRestaurants);
        referencedFavorites =
                referencedFavorites == null ? List.of() : List.copyOf(referencedFavorites);
    }
}
