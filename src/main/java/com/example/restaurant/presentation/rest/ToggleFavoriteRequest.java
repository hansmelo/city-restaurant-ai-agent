package com.example.restaurant.presentation.rest;

import jakarta.validation.constraints.Size;

public record ToggleFavoriteRequest(boolean favorite, @Size(max = 10) String language) {}
