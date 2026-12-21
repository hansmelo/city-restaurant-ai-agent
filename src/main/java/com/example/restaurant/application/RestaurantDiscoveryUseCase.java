package com.example.restaurant.application;

import com.example.restaurant.domain.model.CityZone;
import com.example.restaurant.domain.model.DomainValidationException;
import com.example.restaurant.domain.model.Restaurant;
import com.example.restaurant.domain.port.GooglePlacesPort;
import com.example.restaurant.domain.port.RestaurantVectorPort;
import java.util.Comparator;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Use case for discovering best-reviewed Google Maps restaurants in a city by zone (North, South,
 * East, West) backed by the Vector Database and optional live Google Places sync.
 */
@Service
public class RestaurantDiscoveryUseCase {

    private static final Comparator<Restaurant> BY_BEST_GOOGLE_REVIEW =
            Comparator.comparingDouble(Restaurant::googleRating)
                    .reversed()
                    .thenComparing(
                            Comparator.comparingInt(Restaurant::googleReviewCount).reversed())
                    .thenComparing(Restaurant::name);

    private final RestaurantVectorPort vectorPort;
    private final GooglePlacesPort googlePlacesPort;
    private final String defaultCity;

    public RestaurantDiscoveryUseCase(
            RestaurantVectorPort vectorPort,
            GooglePlacesPort googlePlacesPort,
            @Value("${app.default-city:São Paulo}") String defaultCity) {
        this.vectorPort = vectorPort;
        this.googlePlacesPort = googlePlacesPort;
        this.defaultCity = defaultCity;
    }

    public List<Restaurant> findBestRestaurantsByZone(
            String city, CityZone zone, String query, int limit) {
        if (zone == null) {
            throw new DomainValidationException("City zone (NORTH, SOUTH, EAST, WEST) is required");
        }
        int safeLimit = Math.min(Math.max(limit, 1), 20);
        String targetCity = resolveCity(city);
        List<Restaurant> matches =
                vectorPort.searchByCityAndZone(targetCity, zone, query, safeLimit * 2);

        if (matches.isEmpty() && googlePlacesPort.isLiveApiConfigured()) {
            syncZoneFromGoogleMaps(targetCity, zone, query);
            matches = vectorPort.searchByCityAndZone(targetCity, zone, query, safeLimit * 2);
        }

        return matches.stream().sorted(BY_BEST_GOOGLE_REVIEW).limit(safeLimit).toList();
    }

    public List<Restaurant> syncZoneFromGoogleMaps(String city, CityZone zone, String cuisineHint) {
        if (zone == null) {
            throw new DomainValidationException("City zone (NORTH, SOUTH, EAST, WEST) is required");
        }
        String targetCity = resolveCity(city);
        List<Restaurant> fetched =
                googlePlacesPort.fetchTopRestaurants(targetCity, zone, cuisineHint);
        if (!fetched.isEmpty()) {
            vectorPort.upsertRestaurants(fetched);
        }
        return fetched.stream().sorted(BY_BEST_GOOGLE_REVIEW).toList();
    }

    public String resolveCity(String candidateCity) {
        if (candidateCity == null || candidateCity.isBlank()) {
            return defaultCity;
        }
        return candidateCity.trim();
    }
}
