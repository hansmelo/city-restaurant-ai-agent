package com.example.restaurant.application;

import com.example.restaurant.domain.model.CityZone;
import com.example.restaurant.domain.model.FavoriteVisitReview;
import com.example.restaurant.domain.port.FavoriteReviewRepositoryPort;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Supplier;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Tenant-scoped use case for recording personal restaurant visits with the meal eaten and managing
 * the user's favorites list.
 */
@Service
public class FavoriteReviewUseCase {

    private final Supplier<FavoriteReviewRepositoryPort> repositorySupplier;
    private final Clock clock;
    private final String defaultCity;

    @Autowired
    public FavoriteReviewUseCase(
            ObjectProvider<FavoriteReviewRepositoryPort> repositoryProvider,
            Clock clock,
            @Value("${app.default-city:São Paulo}") String defaultCity) {
        this(Objects.requireNonNull(repositoryProvider)::getObject, clock, defaultCity);
    }

    public FavoriteReviewUseCase(
            Supplier<FavoriteReviewRepositoryPort> repositorySupplier,
            Clock clock,
            String defaultCity) {
        this.repositorySupplier = Objects.requireNonNull(repositorySupplier);
        this.clock = Objects.requireNonNull(clock);
        this.defaultCity = defaultCity;
    }

    public record RecordVisitCommand(
            String restaurantName,
            String city,
            CityZone zone,
            String locationAddress,
            String googleMapsUrl,
            String mealEaten,
            int personalRating,
            String reviewComment,
            boolean favorite) {}

    @Transactional
    public FavoriteVisitReview recordVisitReview(String userId, RecordVisitCommand command) {
        String resolvedCity =
                (command.city() == null || command.city().isBlank())
                        ? defaultCity
                        : command.city().trim();
        FavoriteVisitReview review =
                FavoriteVisitReview.createNew(
                        userId,
                        command.restaurantName(),
                        resolvedCity,
                        command.zone(),
                        command.locationAddress(),
                        command.googleMapsUrl(),
                        command.mealEaten(),
                        command.personalRating(),
                        command.reviewComment(),
                        command.favorite(),
                        Instant.now(clock));
        return repositorySupplier.get().save(review);
    }

    @Transactional(readOnly = true)
    public List<FavoriteVisitReview> listUserReviews(String userId, boolean favoritesOnly) {
        return repositorySupplier.get().findByUserId(userId, favoritesOnly);
    }

    @Transactional(readOnly = true)
    public FavoriteVisitReview getReviewForUser(UUID reviewId, String userId) {
        return repositorySupplier
                .get()
                .findByIdAndUserId(reviewId, userId)
                .orElseThrow(() -> new FavoriteReviewNotFoundException(reviewId));
    }

    @Transactional
    public FavoriteVisitReview changeFavoriteStatus(
            UUID reviewId, String userId, boolean favorite) {
        FavoriteVisitReview existing = getReviewForUser(reviewId, userId);
        return repositorySupplier.get().save(existing.withFavorite(favorite));
    }

    @Transactional
    public void eraseReviewForUser(UUID reviewId, String userId) {
        boolean erased = repositorySupplier.get().eraseByIdAndUserId(reviewId, userId);
        if (!erased) {
            throw new FavoriteReviewNotFoundException(reviewId);
        }
    }
}
