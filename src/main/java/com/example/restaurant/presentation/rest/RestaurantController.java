package com.example.restaurant.presentation.rest;

import com.example.restaurant.application.RestaurantDiscoveryUseCase;
import com.example.restaurant.domain.model.AppLanguage;
import com.example.restaurant.domain.model.CityZone;
import com.example.restaurant.domain.model.DomainValidationException;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/restaurants")
public class RestaurantController {

    private final RestaurantDiscoveryUseCase discoveryUseCase;

    public RestaurantController(RestaurantDiscoveryUseCase discoveryUseCase) {
        this.discoveryUseCase = discoveryUseCase;
    }

    @GetMapping
    public List<RestaurantResponse> searchByZone(
            @RequestParam String zone,
            @RequestParam(required = false) String city,
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "6") int limit,
            @RequestParam(required = false) String lang,
            @RequestHeader(value = HttpHeaders.ACCEPT_LANGUAGE, required = false)
                    String acceptLanguage) {
        CityZone parsedZone =
                CityZone.parseFlexible(zone)
                        .orElseThrow(
                                () ->
                                        new DomainValidationException(
                                                "Invalid city zone: "
                                                        + zone
                                                        + ". Expected NORTH, SOUTH, EAST, or"
                                                        + " WEST."));
        AppLanguage language =
                AppLanguage.fromCodeOrDetect(
                        lang != null && !lang.isBlank() ? lang : acceptLanguage, q);
        return discoveryUseCase.findBestRestaurantsByZone(city, parsedZone, q, limit).stream()
                .map(r -> RestaurantResponse.fromDomain(r, language))
                .toList();
    }

    @PostMapping("/sync")
    public List<RestaurantResponse> syncFromGoogleMaps(
            @Valid @RequestBody SyncGoogleMapsRequest request,
            @RequestHeader(value = HttpHeaders.ACCEPT_LANGUAGE, required = false)
                    String acceptLanguage) {
        CityZone parsedZone =
                CityZone.parseFlexible(request.zone())
                        .orElseThrow(
                                () ->
                                        new DomainValidationException(
                                                "Invalid city zone: " + request.zone()));
        String explicitLang =
                request.language() != null && !request.language().isBlank()
                        ? request.language()
                        : acceptLanguage;
        AppLanguage language = AppLanguage.fromCodeOrDetect(explicitLang, request.cuisineHint());
        return discoveryUseCase
                .syncZoneFromGoogleMaps(request.city(), parsedZone, request.cuisineHint())
                .stream()
                .map(r -> RestaurantResponse.fromDomain(r, language))
                .toList();
    }
}
