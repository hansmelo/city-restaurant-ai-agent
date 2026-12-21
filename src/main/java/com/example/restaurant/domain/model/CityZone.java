package com.example.restaurant.domain.model;

import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/** Cardinal city zones supported in English and Portuguese (including common typos like 'noth'). */
public enum CityZone {
    NORTH(
            "North Zone",
            "Zona Norte",
            Set.of("north", "noth", "northern", "norte", "zn", "zona norte", "north zone")),
    SOUTH(
            "South Zone",
            "Zona Sul",
            Set.of("south", "southern", "sul", "zs", "zona sul", "south zone")),
    EAST(
            "East Zone",
            "Zona Leste",
            Set.of("east", "eastern", "leste", "zl", "zona leste", "east zone")),
    WEST(
            "West Zone",
            "Zona Oeste",
            Set.of("west", "western", "oeste", "zo", "zona oeste", "west zone"));

    private final String labelEn;
    private final String labelPt;
    private final Set<String> aliases;

    CityZone(String labelEn, String labelPt, Set<String> aliases) {
        this.labelEn = labelEn;
        this.labelPt = labelPt;
        this.aliases = aliases;
    }

    public String label(AppLanguage language) {
        return language == AppLanguage.PT ? labelPt : labelEn;
    }

    public static Optional<CityZone> parseFlexible(String raw) {
        if (raw == null || raw.isBlank()) {
            return Optional.empty();
        }
        String normalized = raw.trim().toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
        for (CityZone zone : values()) {
            if (zone.name().equalsIgnoreCase(normalized) || zone.aliases.contains(normalized)) {
                return Optional.of(zone);
            }
        }
        return detectInText(normalized);
    }

    public static Optional<CityZone> detectInText(String text) {
        if (text == null || text.isBlank()) {
            return Optional.empty();
        }
        String[] tokens = text.toLowerCase(Locale.ROOT).split("[^\\p{L}]+");
        for (String token : tokens) {
            if (!token.isEmpty()) {
                for (CityZone zone : values()) {
                    if (zone.aliases.contains(token)) {
                        return Optional.of(zone);
                    }
                }
            }
        }
        return Optional.empty();
    }
}
