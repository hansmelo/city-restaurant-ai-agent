package com.example.restaurant.presentation.rest;

import com.example.restaurant.application.FavoriteReviewUseCase;
import com.example.restaurant.application.FavoriteReviewUseCase.RecordVisitCommand;
import com.example.restaurant.domain.model.AppLanguage;
import com.example.restaurant.domain.model.CityZone;
import com.example.restaurant.domain.model.DomainValidationException;
import com.example.restaurant.domain.model.FavoriteVisitReview;
import jakarta.validation.Valid;
import java.net.URI;
import java.security.Principal;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Supplier;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/favorites")
public class FavoriteReviewController {

    private final Supplier<FavoriteReviewUseCase> favoriteUseCaseSupplier;

    public FavoriteReviewController(
            ObjectProvider<FavoriteReviewUseCase> favoriteReviewUseCaseProvider) {
        this.favoriteUseCaseSupplier =
                Objects.requireNonNull(favoriteReviewUseCaseProvider)::getObject;
    }

    @PostMapping
    public ResponseEntity<FavoriteVisitResponse> createVisitReview(
            @Valid @RequestBody CreateFavoriteVisitRequest request,
            Principal principal,
            @RequestHeader(value = HttpHeaders.ACCEPT_LANGUAGE, required = false)
                    String acceptLanguage) {
        CityZone zone =
                CityZone.parseFlexible(request.zone())
                        .orElseThrow(
                                () ->
                                        new DomainValidationException(
                                                "Invalid city zone: " + request.zone()));
        boolean isFavorite = request.favorite() == null || request.favorite();
        FavoriteVisitReview created =
                favoriteUseCaseSupplier
                        .get()
                        .recordVisitReview(
                                principal.getName(),
                                new RecordVisitCommand(
                                        request.restaurantName(),
                                        request.city(),
                                        zone,
                                        request.locationAddress(),
                                        request.googleMapsUrl(),
                                        request.mealEaten(),
                                        request.personalRating(),
                                        request.reviewComment(),
                                        isFavorite));
        AppLanguage language =
                resolveLanguage(request.language(), acceptLanguage, request.reviewComment());
        URI location = URI.create("/api/v1/favorites/" + created.id());
        return ResponseEntity.created(location)
                .body(FavoriteVisitResponse.fromDomain(created, language));
    }

    @GetMapping
    public List<FavoriteVisitResponse> listMyReviews(
            @RequestParam(defaultValue = "true") boolean favoritesOnly,
            @RequestParam(required = false) String lang,
            @RequestHeader(value = HttpHeaders.ACCEPT_LANGUAGE, required = false)
                    String acceptLanguage,
            Principal principal) {
        AppLanguage language = resolveLanguage(lang, acceptLanguage, null);
        return favoriteUseCaseSupplier
                .get()
                .listUserReviews(principal.getName(), favoritesOnly)
                .stream()
                .map(review -> FavoriteVisitResponse.fromDomain(review, language))
                .toList();
    }

    @GetMapping("/{reviewId}")
    public FavoriteVisitResponse getMyReview(
            @PathVariable UUID reviewId,
            @RequestParam(required = false) String lang,
            @RequestHeader(value = HttpHeaders.ACCEPT_LANGUAGE, required = false)
                    String acceptLanguage,
            Principal principal) {
        AppLanguage language = resolveLanguage(lang, acceptLanguage, null);
        FavoriteVisitReview review =
                favoriteUseCaseSupplier.get().getReviewForUser(reviewId, principal.getName());
        return FavoriteVisitResponse.fromDomain(review, language);
    }

    @PatchMapping("/{reviewId}/favorite")
    public FavoriteVisitResponse toggleFavorite(
            @PathVariable UUID reviewId,
            @Valid @RequestBody ToggleFavoriteRequest request,
            @RequestHeader(value = HttpHeaders.ACCEPT_LANGUAGE, required = false)
                    String acceptLanguage,
            Principal principal) {
        AppLanguage language = resolveLanguage(request.language(), acceptLanguage, null);
        FavoriteVisitReview updated =
                favoriteUseCaseSupplier
                        .get()
                        .changeFavoriteStatus(reviewId, principal.getName(), request.favorite());
        return FavoriteVisitResponse.fromDomain(updated, language);
    }

    @DeleteMapping("/{reviewId}")
    public ResponseEntity<Void> eraseMyReview(@PathVariable UUID reviewId, Principal principal) {
        favoriteUseCaseSupplier.get().eraseReviewForUser(reviewId, principal.getName());
        return ResponseEntity.noContent().build();
    }

    private static AppLanguage resolveLanguage(
            String explicitLang, String acceptLanguage, String textHint) {
        String code =
                (explicitLang != null && !explicitLang.isBlank()) ? explicitLang : acceptLanguage;
        return AppLanguage.fromCodeOrDetect(code, textHint);
    }
}
