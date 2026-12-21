package com.example.restaurant.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.restaurant.domain.model.CityZone;
import com.example.restaurant.domain.model.FavoriteVisitReview;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;

@DataJpaTest
@Import(JpaFavoriteReviewRepositoryAdapter.class)
class JpaFavoriteReviewRepositoryAdapterDataJpaTest {

    private static final Instant NOW = Instant.parse("2026-12-21T12:00:00Z");

    @Autowired private JpaFavoriteReviewRepositoryAdapter adapter;

    @Test
    void saveUpdateListAndEraseRespectsTenantIsolation() {
        FavoriteVisitReview created =
                FavoriteVisitReview.createNew(
                        "alice",
                        "Mocotó",
                        "São Paulo",
                        CityZone.NORTH,
                        "Av. Loreto, 1100",
                        null,
                        "Baião de Dois",
                        5,
                        "Incredible meal!",
                        true,
                        NOW);

        FavoriteVisitReview saved = adapter.save(created);
        assertThat(saved.favorite()).isTrue();
        assertThat(adapter.findByUserId("alice", true)).hasSize(1);
        assertThat(adapter.findByUserId("other-user", false)).isEmpty();
        assertThat(adapter.findByIdAndUserId(saved.id(), "other-user")).isEmpty();

        FavoriteVisitReview updated = adapter.save(saved.withFavorite(false));
        assertThat(updated.favorite()).isFalse();
        assertThat(adapter.findByUserId("alice", true)).isEmpty();
        assertThat(adapter.findByUserId("alice", false)).hasSize(1);

        assertThat(adapter.eraseByIdAndUserId(saved.id(), "other-user")).isFalse();
        assertThat(adapter.eraseByIdAndUserId(saved.id(), "alice")).isTrue();
        assertThat(adapter.findByIdAndUserId(saved.id(), "alice")).isEmpty();
    }
}
