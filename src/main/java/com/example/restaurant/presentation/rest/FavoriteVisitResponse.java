package com.example.restaurant.presentation.rest;

import com.example.restaurant.domain.model.AppLanguage;
import com.example.restaurant.domain.model.FavoriteVisitReview;
import java.time.Instant;
import java.util.UUID;

public record FavoriteVisitResponse(
        UUID id,
        String userId,
        String restaurantName,
        String city,
        String zone,
        String zoneLabel,
        String locationAddress,
        String googleMapsUrl,
        String mealEaten,
        int personalRating,
        String reviewComment,
        boolean favorite,
        Instant visitedAt) {

    public static FavoriteVisitResponse fromDomain(
            FavoriteVisitReview review, AppLanguage language) {
        return new FavoriteVisitResponse(
                review.id(),
                review.userId(),
                review.restaurantName(),
                review.city(),
                review.zone().name(),
                review.zone().label(language),
                review.locationAddress(),
                review.googleMapsUrl(),
                review.mealEaten(),
                review.personalRating(),
                review.reviewComment(),
                review.favorite(),
                review.visitedAt());
    }
}
