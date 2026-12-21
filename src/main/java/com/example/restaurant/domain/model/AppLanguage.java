package com.example.restaurant.domain.model;

import java.util.List;
import java.util.Locale;

/** Supported application languages (English and Brazilian Portuguese). */
public enum AppLanguage {
    EN("en"),
    PT("pt");

    private static final List<String> PORTUGUESE_MARKERS =
            List.of(
                    "restaurante",
                    "restaurantes",
                    "zona",
                    "norte",
                    "sul",
                    "leste",
                    "oeste",
                    "favorito",
                    "favoritos",
                    "comi",
                    "fui",
                    "melhor",
                    "melhores",
                    "onde",
                    "cidade",
                    "avaliação",
                    "avaliacao",
                    "prato",
                    "refeição",
                    "refeicao",
                    "indique",
                    "quais",
                    "salve",
                    "salvar",
                    "adicione",
                    "nota");

    private final String code;

    AppLanguage(String code) {
        this.code = code;
    }

    public String code() {
        return code;
    }

    public Locale toLocale() {
        return this == PT ? Locale.forLanguageTag("pt-BR") : Locale.ENGLISH;
    }

    public static AppLanguage fromCodeOrDetect(String explicitCode, String textHint) {
        if (explicitCode != null && !explicitCode.isBlank()) {
            String normalized = explicitCode.trim().toLowerCase(Locale.ROOT);
            if (normalized.startsWith("pt")) {
                return PT;
            }
            if (normalized.startsWith("en")) {
                return EN;
            }
        }
        return detectFromText(textHint);
    }

    public static AppLanguage detectFromText(String text) {
        if (text == null || text.isBlank()) {
            return EN;
        }
        String lower = text.toLowerCase(Locale.ROOT);
        if (hasPortugueseAccents(lower)) {
            return PT;
        }
        String[] tokens = lower.split("[^\\p{L}]+");
        for (String token : tokens) {
            if (PORTUGUESE_MARKERS.contains(token)) {
                return PT;
            }
        }
        return EN;
    }

    private static boolean hasPortugueseAccents(String lower) {
        return lower.indexOf('ã') >= 0
                || lower.indexOf('õ') >= 0
                || lower.indexOf('ç') >= 0
                || lower.indexOf('ê') >= 0
                || lower.indexOf('á') >= 0
                || lower.indexOf('é') >= 0
                || lower.indexOf('ó') >= 0
                || lower.indexOf('ú') >= 0;
    }
}
