package com.example.restaurant.infrastructure.maps;

import com.example.restaurant.domain.model.AppLanguage;
import com.example.restaurant.domain.model.CityZone;
import com.example.restaurant.domain.model.GeoLocation;
import com.example.restaurant.domain.model.Restaurant;
import com.example.restaurant.domain.port.GooglePlacesPort;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * Outbound adapter for Google Places API (New) v1 text search. Resolves the city's urban center &
 * viewport first and enforces pairwise-disjoint cardinal locationRestriction rectangles (NORTH,
 * SOUTH, EAST, WEST) so restaurants from one zone never leak into another zone.
 */
@Component
public class GooglePlacesRestAdapter implements GooglePlacesPort {

    private static final String CITY_BOUNDS_FIELD_MASK =
            "places.location,places.viewport,places.formattedAddress";

    private static final String PLACES_FIELD_MASK =
            "places.id,places.displayName,places.formattedAddress,places.location,"
                    + "places.rating,places.userRatingCount,places.googleMapsUri,"
                    + "places.primaryTypeDisplayName,places.reviews";

    private final RestClient restClient;
    private final String apiKey;
    private final Map<String, Optional<CityBounds>> cityBoundsCache = new ConcurrentHashMap<>();

    @Autowired
    public GooglePlacesRestAdapter(
            @Value("${app.google-maps.base-url:https://places.googleapis.com}") String baseUrl,
            @Value("${app.google-maps.api-key:}") String apiKey,
            @Value("${app.google-maps.connect-timeout-ms:3000}") int connectTimeoutMs,
            @Value("${app.google-maps.read-timeout-ms:5000}") int readTimeoutMs) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofMillis(connectTimeoutMs));
        requestFactory.setReadTimeout(Duration.ofMillis(readTimeoutMs));
        this.restClient =
                RestClient.builder().baseUrl(baseUrl).requestFactory(requestFactory).build();
        this.apiKey = apiKey == null ? "" : apiKey.trim();
    }

    GooglePlacesRestAdapter(RestClient restClient, String apiKey) {
        this.restClient = restClient;
        this.apiKey = apiKey == null ? "" : apiKey.trim();
    }

    @Override
    public boolean isLiveApiConfigured() {
        return !apiKey.isBlank();
    }

    @Override
    public List<Restaurant> fetchTopRestaurants(String city, CityZone zone, String cuisineHint) {
        if (!isLiveApiConfigured()) {
            return List.of();
        }
        Optional<CityBounds> cityBounds = resolveCityBounds(city);
        Optional<BoundingBox> zoneBox = cityBounds.map(bounds -> buildZoneRectangle(bounds, zone));
        boolean lusophone = cityBounds.map(CityBounds::lusophone).orElse(false);

        String textQuery =
                buildLocalizedTextQuery(city, zone, cuisineHint, lusophone, zoneBox.isPresent());
        Map<String, Object> requestBody = new LinkedHashMap<>();
        requestBody.put("textQuery", textQuery);
        requestBody.put("maxResultCount", 15);
        zoneBox.ifPresent(box -> requestBody.put("locationRestriction", box.toApiMap()));

        PlacesSearchResponse response =
                restClient
                        .post()
                        .uri("/v1/places:searchText")
                        .header("X-Goog-Api-Key", apiKey)
                        .header("X-Goog-FieldMask", PLACES_FIELD_MASK)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(requestBody)
                        .retrieve()
                        .body(PlacesSearchResponse.class);

        if (response == null || response.places() == null) {
            return List.of();
        }

        List<Restaurant> mapped = new ArrayList<>();
        for (PlaceItem item : response.places()) {
            Restaurant restaurant = mapPlaceToRestaurant(item, city, zone, zoneBox.orElse(null));
            if (restaurant != null) {
                mapped.add(restaurant);
            }
        }
        return List.copyOf(mapped);
    }

    private Optional<CityBounds> resolveCityBounds(String city) {
        String key = city == null ? "" : city.trim().toLowerCase(Locale.ROOT);
        return cityBoundsCache.computeIfAbsent(key, ignored -> queryCityBounds(city));
    }

    private Optional<CityBounds> queryCityBounds(String city) {
        PlacesSearchResponse response =
                restClient
                        .post()
                        .uri("/v1/places:searchText")
                        .header("X-Goog-Api-Key", apiKey)
                        .header("X-Goog-FieldMask", CITY_BOUNDS_FIELD_MASK)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(Map.of("textQuery", city, "maxResultCount", 1))
                        .retrieve()
                        .body(PlacesSearchResponse.class);

        if (response == null || response.places() == null || response.places().isEmpty()) {
            return Optional.empty();
        }
        PlaceItem cityPlace = response.places().get(0);
        if (cityPlace == null || cityPlace.location() == null) {
            return Optional.empty();
        }
        double cLat = cityPlace.location().latitude();
        double cLng = cityPlace.location().longitude();
        Viewport vp = cityPlace.viewport();
        double lowLat = (vp != null && vp.low() != null) ? vp.low().latitude() : cLat - 0.12;
        double lowLng = (vp != null && vp.low() != null) ? vp.low().longitude() : cLng - 0.12;
        double highLat = (vp != null && vp.high() != null) ? vp.high().latitude() : cLat + 0.12;
        double highLng = (vp != null && vp.high() != null) ? vp.high().longitude() : cLng + 0.12;

        String addr =
                cityPlace.formattedAddress() == null
                        ? ""
                        : cityPlace.formattedAddress().toLowerCase(Locale.ROOT);
        boolean lusophone =
                addr.contains("brazil") || addr.contains("brasil") || addr.contains("portugal");
        return Optional.of(new CityBounds(cLat, cLng, lowLat, lowLng, highLat, highLng, lusophone));
    }

    static BoundingBox buildZoneRectangle(CityBounds b, CityZone zone) {
        double northSpan = Math.max(b.highLat() - b.cLat(), 0.03);
        double southSpan = Math.max(b.cLat() - b.lowLat(), 0.03);
        double eastSpan = Math.max(b.highLng() - b.cLng(), 0.03);
        double westSpan = Math.max(b.cLng() - b.lowLng(), 0.03);

        double latNorthCut = b.cLat() + 0.12 * northSpan;
        double latSouthCut = b.cLat() - 0.04 * southSpan;
        double lngEastCut =
                (eastSpan > 2.0 * westSpan)
                        ? (b.cLng() + 0.03 * eastSpan)
                        : (b.cLng() + 0.15 * eastSpan);

        return switch (zone) {
            case SOUTH -> BoundingBox.of(b.lowLat(), b.lowLng(), latSouthCut, b.highLng());
            case NORTH -> BoundingBox.of(latNorthCut, b.lowLng(), b.highLat(), lngEastCut);
            case EAST -> BoundingBox.of(latSouthCut, lngEastCut, b.highLat(), b.highLng());
            case WEST -> BoundingBox.of(latSouthCut, b.lowLng(), latNorthCut, b.cLng());
        };
    }

    private static String buildLocalizedTextQuery(
            String city,
            CityZone zone,
            String cuisineHint,
            boolean lusophone,
            boolean hasBoundingBox) {
        boolean hasHint = cuisineHint != null && !cuisineHint.isBlank();
        String defaultPhrase = lusophone ? "melhores restaurantes" : "best restaurants";
        String base = hasHint ? cuisineHint.trim() : defaultPhrase;
        if (hasBoundingBox) {
            return base + " " + city;
        }
        return base + " in " + zone.label(AppLanguage.EN) + " " + city;
    }

    private static Restaurant mapPlaceToRestaurant(
            PlaceItem item, String city, CityZone zone, BoundingBox zoneBox) {
        if (item == null || item.displayName() == null || item.displayName().text() == null) {
            return null;
        }
        if (item.location() == null || item.formattedAddress() == null) {
            return null;
        }
        double lat = item.location().latitude();
        double lng = item.location().longitude();
        if (zoneBox != null && !zoneBox.contains(lat, lng)) {
            return null;
        }

        String id =
                (item.id() == null || item.id().isBlank())
                        ? "gmaps-" + UUID.randomUUID()
                        : item.id();
        String name = item.displayName().text();
        String cuisine =
                (item.primaryTypeDisplayName() != null
                                && item.primaryTypeDisplayName().text() != null
                                && !item.primaryTypeDisplayName().text().isBlank())
                        ? item.primaryTypeDisplayName().text()
                        : "Restaurant";
        double rating = item.rating() == null ? 4.5 : Math.min(Math.max(item.rating(), 0.0), 5.0);
        int count = item.userRatingCount() == null ? 0 : Math.max(item.userRatingCount(), 0);
        String topReview = extractTopReviewText(item.reviews(), name);

        GeoLocation geo = new GeoLocation(item.formattedAddress(), lat, lng, item.googleMapsUri());

        String summaryEn =
                cuisine + " in " + zone.label(AppLanguage.EN) + " (" + city + ") on Google Maps.";
        String summaryPt =
                cuisine + " na " + zone.label(AppLanguage.PT) + " (" + city + ") no Google Maps.";

        return new Restaurant(
                id, name, city, zone, cuisine, rating, count, topReview, topReview, summaryEn,
                summaryPt, geo);
    }

    private static String extractTopReviewText(List<ReviewItem> reviews, String fallbackName) {
        if (reviews != null) {
            for (ReviewItem review : reviews) {
                if (review != null
                        && review.text() != null
                        && review.text().text() != null
                        && !review.text().text().isBlank()) {
                    return review.text().text().trim();
                }
            }
        }
        return "Highly rated on Google Maps: " + fallbackName;
    }

    record CityBounds(
            double cLat,
            double cLng,
            double lowLat,
            double lowLng,
            double highLat,
            double highLng,
            boolean lusophone) {}

    record BoundingBox(double lowLat, double lowLng, double highLat, double highLng) {

        static BoundingBox of(double lat1, double lng1, double lat2, double lng2) {
            double minLat = Math.min(lat1, lat2);
            double maxLat = Math.max(lat1, lat2);
            double minLng = Math.min(lng1, lng2);
            double maxLng = Math.max(lng1, lng2);
            if (maxLat - minLat < 0.005) {
                maxLat = minLat + 0.005;
            }
            if (maxLng - minLng < 0.005) {
                maxLng = minLng + 0.005;
            }
            return new BoundingBox(minLat, minLng, maxLat, maxLng);
        }

        boolean contains(double lat, double lng) {
            double eps = 0.001;
            return lat >= (lowLat - eps)
                    && lat <= (highLat + eps)
                    && lng >= (lowLng - eps)
                    && lng <= (highLng + eps);
        }

        Map<String, Object> toApiMap() {
            return Map.of(
                    "rectangle",
                    Map.of(
                            "low", Map.of("latitude", lowLat, "longitude", lowLng),
                            "high", Map.of("latitude", highLat, "longitude", highLng)));
        }
    }

    record PlacesSearchResponse(List<PlaceItem> places) {}

    record PlaceItem(
            String id,
            LocalizedText displayName,
            String formattedAddress,
            LatLng location,
            Viewport viewport,
            Double rating,
            Integer userRatingCount,
            String googleMapsUri,
            LocalizedText primaryTypeDisplayName,
            List<ReviewItem> reviews) {}

    record Viewport(LatLng low, LatLng high) {}

    record LocalizedText(String text) {}

    record LatLng(double latitude, double longitude) {}

    record ReviewItem(LocalizedText text, Double rating) {}
}
