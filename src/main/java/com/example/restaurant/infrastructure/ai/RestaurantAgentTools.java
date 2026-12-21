package com.example.restaurant.infrastructure.ai;

import com.example.restaurant.application.FavoriteReviewUseCase;
import com.example.restaurant.application.FavoriteReviewUseCase.RecordVisitCommand;
import com.example.restaurant.application.RestaurantDiscoveryUseCase;
import com.example.restaurant.domain.model.AppLanguage;
import com.example.restaurant.domain.model.CityZone;
import com.example.restaurant.domain.model.FavoriteVisitReview;
import com.example.restaurant.domain.model.Restaurant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;

/**
 * Per-request Spring AI @Tool suite bound to the authenticated Principal (userId), preventing
 * cross-tenant IDOR while capturing structured restaurants and favorites touched during tool calls.
 */
public class RestaurantAgentTools {

    private final String userId;
    private final String currentCity;
    private final AppLanguage language;
    private final RestaurantDiscoveryUseCase discoveryUseCase;
    private final Supplier<FavoriteReviewUseCase> favoriteUseCaseSupplier;
    private final List<Restaurant> collectedRestaurants = new ArrayList<>();
    private final List<FavoriteVisitReview> collectedFavorites = new ArrayList<>();
    private CityZone lastQueriedZone;

    public RestaurantAgentTools(
            String userId,
            String currentCity,
            AppLanguage language,
            RestaurantDiscoveryUseCase discoveryUseCase,
            Supplier<FavoriteReviewUseCase> favoriteUseCaseSupplier) {
        this.userId = userId;
        this.currentCity = currentCity;
        this.language = language;
        this.discoveryUseCase = Objects.requireNonNull(discoveryUseCase);
        this.favoriteUseCaseSupplier = Objects.requireNonNull(favoriteUseCaseSupplier);
    }

    @Tool(
            description =
                    "Search the vector database for the best-reviewed Google Maps restaurants in a"
                            + " city and zone (NORTH, SOUTH, EAST, WEST), returning ratings, best"
                            + " reviews, addresses, coordinates, and Google Maps links.")
    public List<RestaurantToolView> searchRestaurantsByZone(
            @ToolParam(
                            description =
                                    "City zone: NORTH, SOUTH, EAST, or WEST (or"
                                            + " norte/sul/leste/oeste)")
                    String zone,
            @ToolParam(
                            description =
                                    "Optional cuisine or dish preference, e.g. seafood, italian,"
                                            + " steak")
                    String cuisineOrPreference,
            @ToolParam(description = "Optional city name override") String city) {
        CityZone parsedZone = CityZone.parseFlexible(zone).orElse(CityZone.EAST);
        this.lastQueriedZone = parsedZone;
        String effectiveCity = (city == null || city.isBlank()) ? currentCity : city;
        List<Restaurant> found =
                discoveryUseCase.findBestRestaurantsByZone(
                        effectiveCity, parsedZone, cuisineOrPreference, 5);
        collectedRestaurants.clear();
        collectedRestaurants.addAll(found);
        return found.stream().map(r -> RestaurantToolView.from(r, language)).toList();
    }

    @Tool(
            description =
                    "Save the user's personal restaurant visit review, including the meal eaten,"
                            + " personal star rating (1 to 5), zone (NORTH, SOUTH, EAST, WEST), and"
                            + " location address into their favorite restaurants list.")
    public FavoriteToolView saveVisitReviewAndFavorite(
            @ToolParam(description = "Name of the restaurant visited") String restaurantName,
            @ToolParam(description = "City zone: NORTH, SOUTH, EAST, or WEST") String zone,
            @ToolParam(description = "Address or neighborhood location of the restaurant")
                    String locationAddress,
            @ToolParam(description = "The meal or dish the user ate at the restaurant")
                    String mealEaten,
            @ToolParam(description = "Personal rating from 1 to 5 stars") int personalRating,
            @ToolParam(description = "User's personal review comment about the visit and meal")
                    String reviewComment) {
        CityZone parsedZone = CityZone.parseFlexible(zone).orElse(CityZone.EAST);
        this.lastQueriedZone = parsedZone;
        String safeAddress =
                (locationAddress == null || locationAddress.isBlank())
                        ? parsedZone.label(language) + ", " + currentCity
                        : locationAddress;
        int clampedRating = Math.min(Math.max(personalRating, 1), 5);
        String safeComment =
                (reviewComment == null || reviewComment.isBlank()) ? mealEaten : reviewComment;
        FavoriteVisitReview saved =
                favoriteUseCaseSupplier
                        .get()
                        .recordVisitReview(
                                userId,
                                new RecordVisitCommand(
                                        restaurantName,
                                        currentCity,
                                        parsedZone,
                                        safeAddress,
                                        null,
                                        mealEaten,
                                        clampedRating,
                                        safeComment,
                                        true));
        collectedFavorites.add(saved);
        return FavoriteToolView.from(saved, language);
    }

    @Tool(
            description =
                    "List the authenticated user's saved favorite restaurants, including the meals"
                            + " they ate, their personal ratings, locations, and review comments.")
    public List<FavoriteToolView> listMyFavoriteRestaurants() {
        List<FavoriteVisitReview> favorites =
                favoriteUseCaseSupplier.get().listUserReviews(userId, true);
        collectedFavorites.clear();
        collectedFavorites.addAll(favorites);
        return favorites.stream().map(f -> FavoriteToolView.from(f, language)).toList();
    }

    public List<Restaurant> collectedRestaurants() {
        return List.copyOf(collectedRestaurants);
    }

    public List<FavoriteVisitReview> collectedFavorites() {
        return List.copyOf(collectedFavorites);
    }

    public CityZone lastQueriedZone() {
        return lastQueriedZone;
    }

    public record RestaurantToolView(
            String name,
            String city,
            String zone,
            String cuisine,
            double googleRating,
            int googleReviewCount,
            String bestGoogleReview,
            String summary,
            String address,
            String googleMapsUrl) {

        static RestaurantToolView from(Restaurant r, AppLanguage lang) {
            return new RestaurantToolView(
                    r.name(),
                    r.city(),
                    r.zone().label(lang),
                    r.cuisine(),
                    r.googleRating(),
                    r.googleReviewCount(),
                    r.localizedBestReview(lang),
                    r.localizedSummary(lang),
                    r.location().address(),
                    r.location().googleMapsUrl());
        }
    }

    public record FavoriteToolView(
            String id,
            String restaurantName,
            String city,
            String zone,
            String mealEaten,
            int personalRating,
            String reviewComment,
            String locationAddress,
            String googleMapsUrl) {

        static FavoriteToolView from(FavoriteVisitReview f, AppLanguage lang) {
            return new FavoriteToolView(
                    f.id().toString(),
                    f.restaurantName(),
                    f.city(),
                    f.zone().label(lang),
                    f.mealEaten(),
                    f.personalRating(),
                    f.reviewComment(),
                    f.locationAddress(),
                    f.googleMapsUrl());
        }
    }
}
