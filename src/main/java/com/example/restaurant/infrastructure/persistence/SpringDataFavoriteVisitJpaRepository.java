package com.example.restaurant.infrastructure.persistence;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SpringDataFavoriteVisitJpaRepository
        extends JpaRepository<FavoriteVisitJpaEntity, UUID> {

    List<FavoriteVisitJpaEntity> findByUserIdOrderByVisitedAtDesc(String userId);

    List<FavoriteVisitJpaEntity> findByUserIdAndFavoriteTrueOrderByVisitedAtDesc(String userId);

    Optional<FavoriteVisitJpaEntity> findByIdAndUserId(UUID id, String userId);
}
