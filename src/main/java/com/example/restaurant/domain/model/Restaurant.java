package com.example.restaurant.domain.model;

import java.util.Objects;

/** Pure domain entity representing a city restaurant with Google Maps ratings and location. */
public record Restaurant(
        String id,
        String name,
        String city,
        CityZone zone,
        String cuisine,
        double googleRating,
        int googleReviewCount,
        String bestGoogleReviewEn,
        String bestGoogleReviewPt,
        String summaryEn,
        String summaryPt,
        GeoLocation location) {

    public Restaurant {
        id = requireText(id, "Restaurant id must not be blank");
        name = requireText(name, "Restaurant name must not be blank");
        city = requireText(city, "Restaurant city must not be blank");
        Objects.requireNonNull(zone, "Restaurant zone must not be null");
        cuisine = requireText(cuisine, "Restaurant cuisine must not be blank");
        if (Double.isNaN(googleRating) || googleRating < 0.0 || googleRating > 5.0) {
            throw new DomainValidationException("Google rating must be between 0.0 and 5.0");
        }
        if (googleReviewCount < 0) {
            throw new DomainValidationException("Google review count must not be negative");
        }
        bestGoogleReviewEn =
                requireText(bestGoogleReviewEn, "English Google review highlight is required");
        bestGoogleReviewPt =
                requireText(bestGoogleReviewPt, "Portuguese Google review highlight is required");
        summaryEn = requireText(summaryEn, "English summary is required");
        summaryPt = requireText(summaryPt, "Portuguese summary is required");
        Objects.requireNonNull(location, "Restaurant location must not be null");
    }

    public String localizedSummary(AppLanguage language) {
        return language == AppLanguage.PT ? summaryPt : summaryEn;
    }

    public String localizedBestReview(AppLanguage language) {
        return language == AppLanguage.PT ? bestGoogleReviewPt : bestGoogleReviewEn;
    }

    public String toEmbeddingText() {
        return name
                + " | "
                + city
                + " | "
                + zone.name()
                + " | "
                + zone.label(AppLanguage.EN)
                + " | "
                + zone.label(AppLanguage.PT)
                + " | "
                + cuisine
                + " | "
                + summaryEn
                + " | "
                + summaryPt
                + " | "
                + bestGoogleReviewEn
                + " | "
                + bestGoogleReviewPt
                + " | "
                + location.address();
    }

    private static String requireText(String value, String message) {
        if (value == null || value.isBlank()) {
            throw new DomainValidationException(message);
        }
        return value.trim();
    }
}
