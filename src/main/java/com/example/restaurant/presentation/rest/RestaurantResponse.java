package com.example.restaurant.presentation.rest;

import com.example.restaurant.domain.model.AppLanguage;
import com.example.restaurant.domain.model.Restaurant;

public record RestaurantResponse(
        String id,
        String name,
        String city,
        String zone,
        String zoneLabel,
        String cuisine,
        double googleRating,
        int googleReviewCount,
        String bestGoogleReview,
        String summary,
        String address,
        double latitude,
        double longitude,
        String googleMapsUrl) {

    public static RestaurantResponse fromDomain(Restaurant restaurant, AppLanguage language) {
        return new RestaurantResponse(
                restaurant.id(),
                restaurant.name(),
                restaurant.city(),
                restaurant.zone().name(),
                restaurant.zone().label(language),
                restaurant.cuisine(),
                restaurant.googleRating(),
                restaurant.googleReviewCount(),
                restaurant.localizedBestReview(language),
                restaurant.localizedSummary(language),
                restaurant.location().address(),
                restaurant.location().latitude(),
                restaurant.location().longitude(),
                restaurant.location().googleMapsUrl());
    }
}
