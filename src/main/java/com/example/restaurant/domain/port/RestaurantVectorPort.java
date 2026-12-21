package com.example.restaurant.domain.port;

import com.example.restaurant.domain.model.CityZone;
import com.example.restaurant.domain.model.Restaurant;
import java.util.List;

/** Port for indexing and searching city restaurants in the Vector Database. */
public interface RestaurantVectorPort {

    void upsertRestaurants(List<Restaurant> restaurants);

    List<Restaurant> searchByCityAndZone(
            String city, CityZone zone, String semanticQuery, int limit);

    int countIndexed();
}
