package com.example.restaurant.infrastructure.persistence;

import com.example.restaurant.domain.model.CityZone;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "favorite_visit_reviews")
public class FavoriteVisitJpaEntity {

    @Id private UUID id;

    @Column(nullable = false, updatable = false)
    private String userId;

    @Column(nullable = false, length = 180)
    private String restaurantName;

    @Column(nullable = false, length = 120)
    private String city;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private CityZone zone;

    @Column(nullable = false, length = 320)
    private String locationAddress;

    @Column(nullable = false, length = 512)
    private String googleMapsUrl;

    @Column(nullable = false, length = 240)
    private String mealEaten;

    @Column(nullable = false)
    private int personalRating;

    @Column(nullable = false, length = 1000)
    private String reviewComment;

    @Column(nullable = false)
    private boolean favorite;

    @Column(nullable = false, updatable = false)
    private Instant visitedAt;

    @Version private Long version;

    protected FavoriteVisitJpaEntity() {
        // Required by JPA
    }

    public FavoriteVisitJpaEntity(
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
        this.id = id;
        this.userId = userId;
        this.restaurantName = restaurantName;
        this.city = city;
        this.zone = zone;
        this.locationAddress = locationAddress;
        this.googleMapsUrl = googleMapsUrl;
        this.mealEaten = mealEaten;
        this.personalRating = personalRating;
        this.reviewComment = reviewComment;
        this.favorite = favorite;
        this.visitedAt = visitedAt;
    }

    public UUID getId() {
        return id;
    }

    public String getUserId() {
        return userId;
    }

    public String getRestaurantName() {
        return restaurantName;
    }

    public String getCity() {
        return city;
    }

    public CityZone getZone() {
        return zone;
    }

    public String getLocationAddress() {
        return locationAddress;
    }

    public String getGoogleMapsUrl() {
        return googleMapsUrl;
    }

    public String getMealEaten() {
        return mealEaten;
    }

    public int getPersonalRating() {
        return personalRating;
    }

    public String getReviewComment() {
        return reviewComment;
    }

    public boolean isFavorite() {
        return favorite;
    }

    public void setFavorite(boolean favorite) {
        this.favorite = favorite;
    }

    public void setMealEaten(String mealEaten) {
        this.mealEaten = mealEaten;
    }

    public void setPersonalRating(int personalRating) {
        this.personalRating = personalRating;
    }

    public void setReviewComment(String reviewComment) {
        this.reviewComment = reviewComment;
    }

    public Instant getVisitedAt() {
        return visitedAt;
    }
}
