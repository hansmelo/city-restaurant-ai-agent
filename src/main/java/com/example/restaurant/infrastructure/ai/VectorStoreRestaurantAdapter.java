package com.example.restaurant.infrastructure.ai;

import com.example.restaurant.domain.model.CityZone;
import com.example.restaurant.domain.model.GeoLocation;
import com.example.restaurant.domain.model.Restaurant;
import com.example.restaurant.domain.port.RestaurantVectorPort;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.filter.FilterExpressionBuilder;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * Vector database adapter backed by Spring AI VectorStore (PgVectorStore in production/Docker,
 * SimpleVectorStore in local/test profiles).
 */
@Component
public class VectorStoreRestaurantAdapter implements RestaurantVectorPort {

    private final Supplier<VectorStore> vectorStoreSupplier;
    private final Set<String> indexedDocIds = ConcurrentHashMap.newKeySet();

    @Autowired
    public VectorStoreRestaurantAdapter(ObjectProvider<VectorStore> vectorStoreProvider) {
        this(Objects.requireNonNull(vectorStoreProvider)::getObject);
    }

    VectorStoreRestaurantAdapter(Supplier<VectorStore> vectorStoreSupplier) {
        this.vectorStoreSupplier = Objects.requireNonNull(vectorStoreSupplier);
    }

    @Override
    public void upsertRestaurants(List<Restaurant> restaurants) {
        if (restaurants == null || restaurants.isEmpty()) {
            return;
        }
        VectorStore vectorStore = vectorStoreSupplier.get();
        List<String> existingToReplace = new ArrayList<>();
        List<Document> docs = new ArrayList<>(restaurants.size());
        for (Restaurant restaurant : restaurants) {
            String docId = toDeterministicUuid(restaurant.city(), restaurant.id());
            if (indexedDocIds.contains(docId)) {
                existingToReplace.add(docId);
            }
            docs.add(toDocument(docId, restaurant));
        }
        if (!existingToReplace.isEmpty()) {
            vectorStore.delete(existingToReplace);
        }
        vectorStore.add(docs);
        for (Document doc : docs) {
            indexedDocIds.add(doc.getId());
        }
    }

    @Override
    public List<Restaurant> searchByCityAndZone(
            String city, CityZone zone, String semanticQuery, int limit) {
        String effectiveQuery =
                (semanticQuery == null || semanticQuery.isBlank())
                        ? "best rated restaurant food dining " + zone.name() + " " + city
                        : semanticQuery.trim();
        String cityKey = normalizeCityKey(city);

        FilterExpressionBuilder builder = new FilterExpressionBuilder();
        SearchRequest request =
                SearchRequest.builder()
                        .query(effectiveQuery)
                        .topK(Math.max(limit, 5))
                        .similarityThresholdAll()
                        .filterExpression(
                                builder.and(
                                                builder.eq("cityKey", cityKey),
                                                builder.eq("zone", zone.name()))
                                        .build())
                        .build();

        List<Document> documents = vectorStoreSupplier.get().similaritySearch(request);
        if (documents == null || documents.isEmpty()) {
            return List.of();
        }
        List<Restaurant> results = new ArrayList<>(documents.size());
        for (Document doc : documents) {
            results.add(fromDocument(doc));
        }
        return List.copyOf(results);
    }

    @Override
    public int countIndexed() {
        return indexedDocIds.size();
    }

    static String normalizeCityKey(String city) {
        return Normalizer.normalize(
                        Objects.toString(city, "").trim().toLowerCase(Locale.ROOT),
                        Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "")
                .replaceAll("[^a-z0-9]+", "-");
    }

    private static String toDeterministicUuid(String city, String restaurantId) {
        String raw = normalizeCityKey(city) + "::" + restaurantId;
        return UUID.nameUUIDFromBytes(raw.getBytes(StandardCharsets.UTF_8)).toString();
    }

    private static Document toDocument(String docId, Restaurant restaurant) {
        Map<String, Object> meta = new HashMap<>();
        meta.put("restaurantId", restaurant.id());
        meta.put("name", restaurant.name());
        meta.put("city", restaurant.city());
        meta.put("cityKey", normalizeCityKey(restaurant.city()));
        meta.put("zone", restaurant.zone().name());
        meta.put("cuisine", restaurant.cuisine());
        meta.put("googleRating", restaurant.googleRating());
        meta.put("googleReviewCount", restaurant.googleReviewCount());
        meta.put("bestGoogleReviewEn", restaurant.bestGoogleReviewEn());
        meta.put("bestGoogleReviewPt", restaurant.bestGoogleReviewPt());
        meta.put("summaryEn", restaurant.summaryEn());
        meta.put("summaryPt", restaurant.summaryPt());
        meta.put("address", restaurant.location().address());
        meta.put("latitude", restaurant.location().latitude());
        meta.put("longitude", restaurant.location().longitude());
        meta.put("googleMapsUrl", restaurant.location().googleMapsUrl());
        return new Document(docId, restaurant.toEmbeddingText(), meta);
    }

    private static Restaurant fromDocument(Document doc) {
        Map<String, Object> m = doc.getMetadata();
        GeoLocation location =
                new GeoLocation(
                        String.valueOf(m.get("address")),
                        ((Number) m.get("latitude")).doubleValue(),
                        ((Number) m.get("longitude")).doubleValue(),
                        String.valueOf(m.get("googleMapsUrl")));
        return new Restaurant(
                String.valueOf(m.get("restaurantId")),
                String.valueOf(m.get("name")),
                String.valueOf(m.get("city")),
                CityZone.valueOf(String.valueOf(m.get("zone"))),
                String.valueOf(m.get("cuisine")),
                ((Number) m.get("googleRating")).doubleValue(),
                ((Number) m.get("googleReviewCount")).intValue(),
                String.valueOf(m.get("bestGoogleReviewEn")),
                String.valueOf(m.get("bestGoogleReviewPt")),
                String.valueOf(m.get("summaryEn")),
                String.valueOf(m.get("summaryPt")),
                location);
    }
}
