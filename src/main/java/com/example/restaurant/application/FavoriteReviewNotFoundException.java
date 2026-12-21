package com.example.restaurant.application;

import java.util.UUID;

public class FavoriteReviewNotFoundException extends RuntimeException {

    public FavoriteReviewNotFoundException(UUID reviewId) {
        super("Favorite restaurant review not found: " + reviewId);
    }
}
