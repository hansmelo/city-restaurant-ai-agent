package com.example.restaurant.presentation.rest;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SyncGoogleMapsRequest(
        @NotBlank @Size(max = 32) String zone,
        @Size(max = 120) String city,
        @Size(max = 120) String cuisineHint,
        @Size(max = 10) String language) {}
