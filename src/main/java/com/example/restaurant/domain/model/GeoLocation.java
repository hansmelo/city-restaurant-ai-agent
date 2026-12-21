package com.example.restaurant.domain.model;

/** Pure Java geographic location & Google Maps link value object. */
public record GeoLocation(String address, double latitude, double longitude, String googleMapsUrl) {

    public GeoLocation {
        if (address == null || address.isBlank()) {
            throw new DomainValidationException("Location address must not be blank");
        }
        if (Double.isNaN(latitude) || latitude < -90.0 || latitude > 90.0) {
            throw new DomainValidationException("Latitude must be between -90 and 90");
        }
        if (Double.isNaN(longitude) || longitude < -180.0 || longitude > 180.0) {
            throw new DomainValidationException("Longitude must be between -180 and 180");
        }
        address = address.trim();
        if (googleMapsUrl == null || googleMapsUrl.isBlank()) {
            googleMapsUrl =
                    "https://www.google.com/maps/search/?api=1&query=" + latitude + "," + longitude;
        } else {
            googleMapsUrl = googleMapsUrl.trim();
        }
    }
}
