package com.example.restaurant.domain.model;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Pure domain entity capturing a user's personal restaurant visit, meal eaten, rating, review, and
 * favorite status. Scoped to userId (Principal) to prevent IDOR.
 */
public final class FavoriteVisitReview {

    private final UUID id;
    private final String userId;
    private final String restaurantName;
    private final String city;
    private final CityZone zone;
    private final String locationAddress;
    private final String googleMapsUrl;
    private final String mealEaten;
    private final int personalRating;
    private final String reviewComment;
    private final boolean favorite;
    private final Instant visitedAt;

    public FavoriteVisitReview(
            UUID id,
            String userId,
            String restaurantName,
            String city,
            CityZone zone,
            String locationAddress,
            String googleMapsUrl,
            String mealEaten,
            int personalRating,
            String reviewComment,
            boolean favorite,
            Instant visitedAt) {
        if (id == null) {
            throw new DomainValidationException("Visit review id must not be null");
        }
        this.id = id;
        this.userId = requireText(userId, "User id must not be blank");
        this.restaurantName = requireText(restaurantName, "Restaurant name must not be blank");
        this.city = requireText(city, "City must not be blank");
        this.zone = Objects.requireNonNull(zone, "City zone must not be null");
        this.locationAddress = requireText(locationAddress, "Location address must not be blank");
        this.mealEaten = requireText(mealEaten, "Meal eaten must not be blank");
        if (personalRating < 1 || personalRating > 5) {
            throw new DomainValidationException("Personal rating must be between 1 and 5");
        }
        this.personalRating = personalRating;
        this.reviewComment = requireText(reviewComment, "Review comment must not be blank");
        this.favorite = favorite;
        this.visitedAt = Objects.requireNonNull(visitedAt, "Visited timestamp must not be null");
        this.googleMapsUrl = resolveMapsUrl(googleMapsUrl, this.restaurantName, this.city);
    }

    public static FavoriteVisitReview createNew(
            String userId,
            String restaurantName,
            String city,
            CityZone zone,
            String locationAddress,
            String googleMapsUrl,
            String mealEaten,
            int personalRating,
            String reviewComment,
            boolean favorite,
            Instant now) {
        return new FavoriteVisitReview(
                UUID.randomUUID(),
                userId,
                restaurantName,
                city,
                zone,
                locationAddress,
                googleMapsUrl,
                mealEaten,
                personalRating,
                reviewComment,
                favorite,
                now);
    }

    public FavoriteVisitReview withFavorite(boolean updatedFavorite) {
        return new FavoriteVisitReview(
                this.id,
                this.userId,
                this.restaurantName,
                this.city,
                this.zone,
                this.locationAddress,
                this.googleMapsUrl,
                this.mealEaten,
                this.personalRating,
                this.reviewComment,
                updatedFavorite,
                this.visitedAt);
    }

    public UUID id() {
        return id;
    }

    public String userId() {
        return userId;
    }

    public String restaurantName() {
        return restaurantName;
    }

    public String city() {
        return city;
    }

    public CityZone zone() {
        return zone;
    }

    public String locationAddress() {
        return locationAddress;
    }

    public String googleMapsUrl() {
        return googleMapsUrl;
    }

    public String mealEaten() {
        return mealEaten;
    }

    public int personalRating() {
        return personalRating;
    }

    public String reviewComment() {
        return reviewComment;
    }

    public boolean favorite() {
        return favorite;
    }

    public Instant visitedAt() {
        return visitedAt;
    }

    private static String resolveMapsUrl(String candidateUrl, String name, String cityName) {
        if (candidateUrl != null && !candidateUrl.isBlank()) {
            return candidateUrl.trim();
        }
        String encoded = URLEncoder.encode(name + " " + cityName, StandardCharsets.UTF_8);
        return "https://www.google.com/maps/search/?api=1&query=" + encoded;
    }

    private static String requireText(String value, String message) {
        if (value == null || value.isBlank()) {
            throw new DomainValidationException(message);
        }
        return value.trim();
    }
}
