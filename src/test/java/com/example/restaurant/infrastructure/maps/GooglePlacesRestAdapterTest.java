package com.example.restaurant.infrastructure.maps;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.restaurant.domain.model.CityZone;
import com.example.restaurant.domain.model.Restaurant;
import com.example.restaurant.infrastructure.maps.GooglePlacesRestAdapter.BoundingBox;
import com.example.restaurant.infrastructure.maps.GooglePlacesRestAdapter.CityBounds;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.client.ClientHttpRequest;
import org.springframework.http.client.ClientHttpRequestFactory;
import org.springframework.http.client.ClientHttpResponse;
import org.springframework.web.client.RestClient;

class GooglePlacesRestAdapterTest {

    @Test
    void returnsEmptyWhenApiKeyNotConfiguredOrResponseEmpty() {
        GooglePlacesRestAdapter adapter =
                new GooglePlacesRestAdapter("https://places.googleapis.com", "  ", 1000, 1000);
        assertThat(adapter.isLiveApiConfigured()).isFalse();
        assertThat(adapter.fetchTopRestaurants("São Paulo", CityZone.EAST, "pizza")).isEmpty();

        GooglePlacesRestAdapter nullKeyAdapter =
                new GooglePlacesRestAdapter(RestClient.create(), null);
        assertThat(nullKeyAdapter.isLiveApiConfigured()).isFalse();

        GooglePlacesRestAdapter emptyJsonAdapter =
                new GooglePlacesRestAdapter(
                        RestClient.builder().requestFactory(stubSequenceFactory("{}")).build(),
                        "test-key");
        assertThat(emptyJsonAdapter.fetchTopRestaurants("London", CityZone.NORTH, "steak"))
                .isEmpty();
    }

    @Test
    void buildsDisjointCardinalZoneBoxesPreventingEastZoneFromLeakingIntoSouthNorthOrWest() {
        // Real Teresina coordinates & viewport from Google Places API
        CityBounds teresina =
                new CityBounds(
                        -5.0961242,
                        -42.8023065,
                        -5.210474,
                        -42.850741,
                        -4.977005,
                        -42.631415,
                        true);

        BoundingBox eastBox = GooglePlacesRestAdapter.buildZoneRectangle(teresina, CityZone.EAST);
        BoundingBox southBox = GooglePlacesRestAdapter.buildZoneRectangle(teresina, CityZone.SOUTH);
        BoundingBox northBox = GooglePlacesRestAdapter.buildZoneRectangle(teresina, CityZone.NORTH);
        BoundingBox westBox = GooglePlacesRestAdapter.buildZoneRectangle(teresina, CityZone.WEST);

        // Vasto Teresina (Jóquei, Zona Leste): lat = -5.0706, lng = -42.7845
        assertThat(eastBox.contains(-5.0706, -42.7845)).isTrue();
        assertThat(southBox.contains(-5.0706, -42.7845)).isFalse();
        assertThat(northBox.contains(-5.0706, -42.7845)).isFalse();
        assertThat(westBox.contains(-5.0706, -42.7845)).isFalse();

        // Promorar / Parque Piauí (Zona Sul): lat = -5.1479, lng = -42.7806
        assertThat(southBox.contains(-5.1479, -42.7806)).isTrue();
        assertThat(eastBox.contains(-5.1479, -42.7806)).isFalse();

        // Mocambinho / Aeroporto (Zona Norte): lat = -5.0294, lng = -42.8110
        assertThat(northBox.contains(-5.0294, -42.8110)).isTrue();
        assertThat(eastBox.contains(-5.0294, -42.8110)).isFalse();

        // Symmetric city viewport test
        CityBounds symmetric =
                new CityBounds(-23.55, -46.63, -23.75, -46.83, -23.35, -46.43, false);
        assertThat(GooglePlacesRestAdapter.buildZoneRectangle(symmetric, CityZone.EAST).toApiMap())
                .containsKey("rectangle");
    }

    @Test
    void parsesGooglePlacesApiResponseAndFiltersOutOfZoneOutliers() {
        String cityBoundsPayload =
                """
                {
                  "places": [
                    {
                      "formattedAddress": "Teresina, Piauí, Brazil",
                      "location": {"latitude": -5.0961242, "longitude": -42.8023065},
                      "viewport": {
                        "low": {"latitude": -5.210474, "longitude": -42.850741},
                        "high": {"latitude": -4.977005, "longitude": -42.631415}
                      }
                    }
                  ]
                }
                """;

        String southPlacesPayload =
                """
                {
                  "places": [
                    {
                      "id": "sul-1",
                      "displayName": {"text": "Panela Velha - Zona Sul"},
                      "formattedAddress": "Promorar, Teresina - PI",
                      "location": {"latitude": -5.1479, "longitude": -42.7806},
                      "rating": 4.8,
                      "userRatingCount": 620,
                      "googleMapsUri": "https://maps.google.com/?cid=111",
                      "primaryTypeDisplayName": {"text": "Pizzaria"},
                      "reviews": [
                        {"text": {"text": "   "}},
                        {"text": {"text": "Melhor pizza da Zona Sul!"}, "rating": 5.0}
                      ]
                    },
                    {
                      "id": "",
                      "displayName": {"text": "Água na Boca Sul"},
                      "formattedAddress": "Parque Piauí, Teresina - PI",
                      "location": {"latitude": -5.1436, "longitude": -42.7876},
                      "primaryTypeDisplayName": {"text": " "}
                    },
                    {
                      "id": "east-outlier-vasto",
                      "displayName": {"text": "Vasto Teresina"},
                      "formattedAddress": "Jóquei, Teresina - PI",
                      "location": {"latitude": -5.0706, "longitude": -42.7845},
                      "rating": 5.0
                    },
                    {
                      "id": "no-location",
                      "displayName": {"text": "Missing Coords"}
                    },
                    {
                      "id": "incomplete-ignored"
                    }
                  ]
                }
                """;

        RestClient stubClient =
                RestClient.builder()
                        .requestFactory(
                                stubSequenceFactory(
                                        cityBoundsPayload, southPlacesPayload, southPlacesPayload))
                        .build();
        GooglePlacesRestAdapter adapter = new GooglePlacesRestAdapter(stubClient, "test-maps-key");

        assertThat(adapter.isLiveApiConfigured()).isTrue();
        List<Restaurant> southResults =
                adapter.fetchTopRestaurants("Teresina", CityZone.SOUTH, null);

        // Vasto Teresina (Jóquei, East Zone) is strictly filtered out of South Zone!
        assertThat(southResults)
                .hasSize(2)
                .extracting(Restaurant::name)
                .containsExactly("Panela Velha - Zona Sul", "Água na Boca Sul")
                .doesNotContain("Vasto Teresina");

        // Second call uses cached CityBounds and tests WEST lusophone query branch
        assertThat(adapter.fetchTopRestaurants("Teresina", CityZone.WEST, "churrasco")).isEmpty();
    }

    private static ClientHttpRequestFactory stubSequenceFactory(String... jsonBodies) {
        AtomicInteger idx = new AtomicInteger(0);
        return new ClientHttpRequestFactory() {
            @Override
            public ClientHttpRequest createRequest(URI uri, HttpMethod httpMethod) {
                int current = Math.min(idx.getAndIncrement(), jsonBodies.length - 1);
                String body = jsonBodies[current];
                return new ClientHttpRequest() {
                    private final HttpHeaders reqHeaders = new HttpHeaders();
                    private final ByteArrayOutputStream out = new ByteArrayOutputStream();
                    private final Map<String, Object> attrs = new HashMap<>();

                    @Override
                    public HttpMethod getMethod() {
                        return httpMethod;
                    }

                    @Override
                    public URI getURI() {
                        return uri;
                    }

                    @Override
                    public Map<String, Object> getAttributes() {
                        return attrs;
                    }

                    @Override
                    public HttpHeaders getHeaders() {
                        return reqHeaders;
                    }

                    @Override
                    public OutputStream getBody() {
                        return out;
                    }

                    @Override
                    public ClientHttpResponse execute() {
                        return new ClientHttpResponse() {
                            @Override
                            public HttpStatusCode getStatusCode() {
                                return HttpStatus.OK;
                            }

                            @Override
                            public String getStatusText() {
                                return "OK";
                            }

                            @Override
                            public void close() {}

                            @Override
                            public InputStream getBody() {
                                return new ByteArrayInputStream(
                                        body.getBytes(StandardCharsets.UTF_8));
                            }

                            @Override
                            public HttpHeaders getHeaders() {
                                HttpHeaders h = new HttpHeaders();
                                h.setContentType(MediaType.APPLICATION_JSON);
                                return h;
                            }
                        };
                    }
                };
            }
        };
    }
}
