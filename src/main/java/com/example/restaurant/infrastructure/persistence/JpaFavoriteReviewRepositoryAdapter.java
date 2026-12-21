package com.example.restaurant.infrastructure.persistence;

import com.example.restaurant.domain.model.FavoriteVisitReview;
import com.example.restaurant.domain.port.FavoriteReviewRepositoryPort;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;

@Repository
public class JpaFavoriteReviewRepositoryAdapter implements FavoriteReviewRepositoryPort {

    private final SpringDataFavoriteVisitJpaRepository jpaRepository;

    public JpaFavoriteReviewRepositoryAdapter(SpringDataFavoriteVisitJpaRepository jpaRepository) {
        this.jpaRepository = jpaRepository;
    }

    @Override
    public FavoriteVisitReview save(FavoriteVisitReview review) {
        FavoriteVisitJpaEntity entity =
                jpaRepository
                        .findByIdAndUserId(review.id(), review.userId())
                        .map(
                                existing -> {
                                    existing.setFavorite(review.favorite());
                                    existing.setMealEaten(review.mealEaten());
                                    existing.setPersonalRating(review.personalRating());
                                    existing.setReviewComment(review.reviewComment());
                                    return existing;
                                })
                        .orElseGet(
                                () ->
                                        new FavoriteVisitJpaEntity(
                                                review.id(),
                                                review.userId(),
                                                review.restaurantName(),
                                                review.city(),
                                                review.zone(),
                                                review.locationAddress(),
                                                review.googleMapsUrl(),
                                                review.mealEaten(),
                                                review.personalRating(),
                                                review.reviewComment(),
                                                review.favorite(),
                                                review.visitedAt()));
        return toDomain(jpaRepository.save(entity));
    }

    @Override
    public List<FavoriteVisitReview> findByUserId(String userId, boolean favoritesOnly) {
        List<FavoriteVisitJpaEntity> entities =
                favoritesOnly
                        ? jpaRepository.findByUserIdAndFavoriteTrueOrderByVisitedAtDesc(userId)
                        : jpaRepository.findByUserIdOrderByVisitedAtDesc(userId);
        return entities.stream().map(JpaFavoriteReviewRepositoryAdapter::toDomain).toList();
    }

    @Override
    public Optional<FavoriteVisitReview> findByIdAndUserId(UUID id, String userId) {
        return jpaRepository
                .findByIdAndUserId(id, userId)
                .map(JpaFavoriteReviewRepositoryAdapter::toDomain);
    }

    @Override
    public boolean eraseByIdAndUserId(UUID id, String userId) {
        Optional<FavoriteVisitJpaEntity> existing = jpaRepository.findByIdAndUserId(id, userId);
        if (existing.isEmpty()) {
            return false;
        }
        jpaRepository.delete(existing.get());
        return true;
    }

    private static FavoriteVisitReview toDomain(FavoriteVisitJpaEntity entity) {
        return new FavoriteVisitReview(
                entity.getId(),
                entity.getUserId(),
                entity.getRestaurantName(),
                entity.getCity(),
                entity.getZone(),
                entity.getLocationAddress(),
                entity.getGoogleMapsUrl(),
                entity.getMealEaten(),
                entity.getPersonalRating(),
                entity.getReviewComment(),
                entity.isFavorite(),
                entity.getVisitedAt());
    }
}
