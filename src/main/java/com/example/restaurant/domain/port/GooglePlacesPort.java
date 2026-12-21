package com.example.restaurant.domain.port;

import com.example.restaurant.domain.model.CityZone;
import com.example.restaurant.domain.model.Restaurant;
import java.util.List;

/** Outbound port for fetching top-rated restaurants and locations from Google Maps / Places API. */
public interface GooglePlacesPort {

    List<Restaurant> fetchTopRestaurants(String city, CityZone zone, String cuisineHint);

    boolean isLiveApiConfigured();
}
