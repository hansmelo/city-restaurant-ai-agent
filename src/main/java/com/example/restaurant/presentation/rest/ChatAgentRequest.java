package com.example.restaurant.presentation.rest;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ChatAgentRequest(
        @NotBlank @Size(max = 1000) String message,
        @Size(max = 120) String city,
        @Size(max = 32) String zone,
        @Size(max = 10) String language) {}
