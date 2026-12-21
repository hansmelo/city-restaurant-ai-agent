package com.example.restaurant.presentation.rest;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateFavoriteVisitRequest(
        @NotBlank @Size(max = 180) String restaurantName,
        @Size(max = 120) String city,
        @NotBlank @Size(max = 32) String zone,
        @NotBlank @Size(max = 320) String locationAddress,
        @Size(max = 512) String googleMapsUrl,
        @NotBlank @Size(max = 240) String mealEaten,
        @Min(1) @Max(5) int personalRating,
        @NotBlank @Size(max = 1000) String reviewComment,
        Boolean favorite,
        @Size(max = 10) String language) {}
