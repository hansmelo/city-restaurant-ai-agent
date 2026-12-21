package com.example.restaurant.domain.port;

import com.example.restaurant.domain.model.FavoriteVisitReview;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Tenant-scoped persistence port for personal restaurant visit reviews and favorite meals. */
public interface FavoriteReviewRepositoryPort {

    FavoriteVisitReview save(FavoriteVisitReview review);

    List<FavoriteVisitReview> findByUserId(String userId, boolean favoritesOnly);

    Optional<FavoriteVisitReview> findByIdAndUserId(UUID id, String userId);

    boolean eraseByIdAndUserId(UUID id, String userId);
}
