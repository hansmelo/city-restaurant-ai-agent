package com.example.restaurant.infrastructure.ai;

import com.example.restaurant.application.FavoriteReviewUseCase;
import com.example.restaurant.application.FavoriteReviewUseCase.RecordVisitCommand;
import com.example.restaurant.application.RestaurantDiscoveryUseCase;
import com.example.restaurant.domain.model.AgentChatReply;
import com.example.restaurant.domain.model.AppLanguage;
import com.example.restaurant.domain.model.CityZone;
import com.example.restaurant.domain.model.FavoriteVisitReview;
import com.example.restaurant.domain.model.Restaurant;
import com.example.restaurant.domain.port.RestaurantAiAgentPort;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.MessageSource;
import org.springframework.stereotype.Component;

/**
 * Spring AI Agent implementation combining Gemini ChatClient + @Tool function calling over the
 * Vector Database and Favorites repository, with a deterministic bilingual EN/PT fallback when no
 * external LLM API key is configured.
 */
@Component
public final class SpringAiRestaurantAgentAdapter implements RestaurantAiAgentPort {

    private static final Pattern SAVE_VISIT_VERB =
            Pattern.compile(
                    "\\b(went to|visited|fui ao|fui no|fui na|visitei|save my"
                            + " review|salve|salvar)\\b",
                    Pattern.CASE_INSENSITIVE);
    private static final Pattern SAVE_VISIT_DETAIL =
            Pattern.compile(
                    "\\b(ate|ordered|had|comi|pedi|stars?|estrelas?|nota)\\b",
                    Pattern.CASE_INSENSITIVE);
    private static final Pattern LIST_FAVORITES_PATTERN =
            Pattern.compile(
                    "\\b(my favorites?|my favourites?|favorites list|meus favoritos|meus"
                            + " restaurantes favoritos|lista de favoritos)\\b",
                    Pattern.CASE_INSENSITIVE);
    private static final Pattern RATING_PATTERN =
            Pattern.compile(
                    "(?:\\b([1-5])\\s*(?:stars?|estrelas?|/5)\\b|\\bnota\\s*([1-5])\\b)",
                    Pattern.CASE_INSENSITIVE);
    private static final Pattern WENT_TO_BILINGUAL =
            Pattern.compile(
                    "(?:fui ao|fui no|fui na|visitei o|visitei a|visitei|went"
                            + " to|visited)\\s+([^,.]+)",
                    Pattern.CASE_INSENSITIVE);
    private static final Pattern MEAL_BILINGUAL =
            Pattern.compile(
                    "(?:comi|pedi|experimentei|ate|ordered|had)\\s+([^,.]+)",
                    Pattern.CASE_INSENSITIVE);

    private final Supplier<ChatModel> chatModelSupplier;
    private final RestaurantDiscoveryUseCase discoveryUseCase;
    private final Supplier<FavoriteReviewUseCase> favoriteUseCaseSupplier;
    private final Supplier<MicrometerLlmUsageTracker> usageTrackerSupplier;
    private final MessageSource messageSource;

    @Autowired
    public SpringAiRestaurantAgentAdapter(
            ObjectProvider<ChatModel> chatModelProvider,
            RestaurantDiscoveryUseCase discoveryUseCase,
            ObjectProvider<FavoriteReviewUseCase> favoriteUseCaseProvider,
            ObjectProvider<MicrometerLlmUsageTracker> usageTrackerProvider,
            MessageSource messageSource) {
        this(
                Objects.requireNonNull(chatModelProvider)::getIfAvailable,
                discoveryUseCase,
                Objects.requireNonNull(favoriteUseCaseProvider)::getObject,
                Objects.requireNonNull(usageTrackerProvider)::getIfAvailable,
                messageSource);
    }

    SpringAiRestaurantAgentAdapter(
            Supplier<ChatModel> chatModelSupplier,
            RestaurantDiscoveryUseCase discoveryUseCase,
            Supplier<FavoriteReviewUseCase> favoriteUseCaseSupplier,
            Supplier<MicrometerLlmUsageTracker> usageTrackerSupplier,
            MessageSource messageSource) {
        this.chatModelSupplier = Objects.requireNonNull(chatModelSupplier);
        this.discoveryUseCase = Objects.requireNonNull(discoveryUseCase);
        this.favoriteUseCaseSupplier = Objects.requireNonNull(favoriteUseCaseSupplier);
        this.usageTrackerSupplier = Objects.requireNonNull(usageTrackerSupplier);
        this.messageSource = Objects.requireNonNull(messageSource);
    }

    @Override
    public AgentChatReply chat(
            String userId, String message, String city, CityZone zoneFilter, AppLanguage language) {
        ChatModel chatModel = chatModelSupplier.get();
        if (chatModel != null) {
            try {
                return chatWithSpringAiModel(
                        chatModel, userId, message, city, zoneFilter, language);
            } catch (RuntimeException ex) {
                return runLocalBilingualOrchestrator(userId, message, city, zoneFilter, language);
            }
        }
        return runLocalBilingualOrchestrator(userId, message, city, zoneFilter, language);
    }

    private AgentChatReply chatWithSpringAiModel(
            ChatModel chatModel,
            String userId,
            String message,
            String city,
            CityZone zoneFilter,
            AppLanguage language) {
        RestaurantAgentTools tools =
                new RestaurantAgentTools(
                        userId, city, language, discoveryUseCase, favoriteUseCaseSupplier);
        String systemPrompt = buildSystemPrompt(city, zoneFilter, language);
        ChatModel instrumentedModel = instrumentChatModel(chatModel, usageTrackerSupplier.get());
        String answer =
                ChatClient.create(instrumentedModel)
                        .prompt()
                        .system(systemPrompt)
                        .user(message)
                        .tools(tools)
                        .call()
                        .content();

        CityZone effectiveZone = zoneFilter != null ? zoneFilter : tools.lastQueriedZone();
        String safeAnswer =
                (answer == null || answer.isBlank())
                        ? formatFallbackSummary(
                                city, effectiveZone, language, tools.collectedRestaurants())
                        : answer.trim();
        return new AgentChatReply(
                safeAnswer,
                language,
                city,
                effectiveZone,
                tools.collectedRestaurants(),
                tools.collectedFavorites());
    }

    static ChatModel instrumentChatModel(ChatModel delegate, MicrometerLlmUsageTracker tracker) {
        if (tracker == null) {
            return delegate;
        }
        return new ChatModel() {
            @Override
            public ChatResponse call(Prompt prompt) {
                return tracker.trackChatCall(() -> delegate.call(prompt));
            }

            @Override
            public ChatOptions getOptions() {
                return delegate.getOptions();
            }
        };
    }

    private AgentChatReply runLocalBilingualOrchestrator(
            String userId, String message, String city, CityZone zoneFilter, AppLanguage language) {
        MicrometerLlmUsageTracker tracker = usageTrackerSupplier.get();
        if (tracker != null) {
            tracker.recordFallbackChat();
        }
        Locale locale = language.toLocale();

        if (SAVE_VISIT_VERB.matcher(message).find() && SAVE_VISIT_DETAIL.matcher(message).find()) {
            return handleLocalSaveVisit(userId, message, city, zoneFilter, language, locale);
        }
        if (LIST_FAVORITES_PATTERN.matcher(message).find()) {
            return handleLocalListFavorites(userId, city, zoneFilter, language, locale);
        }
        if (zoneFilter == null && CityZone.detectInText(message).isEmpty()) {
            return promptForZoneSelection(city, language);
        }

        CityZone targetZone = zoneFilter != null ? zoneFilter : CityZone.EAST;
        List<Restaurant> restaurants =
                discoveryUseCase.findBestRestaurantsByZone(city, targetZone, message, 5);
        String summary = formatFallbackSummary(city, targetZone, language, restaurants);
        return new AgentChatReply(summary, language, city, targetZone, restaurants, List.of());
    }

    private AgentChatReply handleLocalSaveVisit(
            String userId,
            String message,
            String city,
            CityZone zoneFilter,
            AppLanguage language,
            Locale locale) {
        CityZone zone = zoneFilter != null ? zoneFilter : CityZone.EAST;
        String restaurantName =
                extractMatchOrDefault(WENT_TO_BILINGUAL, message, "Restaurante Favorito");
        String defaultMeal =
                language == AppLanguage.PT ? "Prato Especial da Casa" : "Chef Signature Dish";
        String meal = extractMatchOrDefault(MEAL_BILINGUAL, message, defaultMeal);
        int rating = extractRating(message);

        FavoriteVisitReview saved =
                favoriteUseCaseSupplier
                        .get()
                        .recordVisitReview(
                                userId,
                                new RecordVisitCommand(
                                        restaurantName,
                                        city,
                                        zone,
                                        zone.label(language) + ", " + city,
                                        null,
                                        meal,
                                        rating,
                                        message,
                                        true));
        String reply =
                messageSource.getMessage(
                        "agent.fallback.saved",
                        new Object[] {
                            saved.restaurantName(),
                            zone.label(language),
                            saved.mealEaten(),
                            saved.personalRating()
                        },
                        locale);
        return new AgentChatReply(reply, language, city, zone, List.of(), List.of(saved));
    }

    private AgentChatReply handleLocalListFavorites(
            String userId, String city, CityZone zoneFilter, AppLanguage language, Locale locale) {
        List<FavoriteVisitReview> favorites =
                favoriteUseCaseSupplier.get().listUserReviews(userId, true);
        if (favorites.isEmpty()) {
            String emptyMsg =
                    messageSource.getMessage("agent.fallback.favorites.empty", null, locale);
            return new AgentChatReply(emptyMsg, language, city, zoneFilter, List.of(), List.of());
        }
        String mealLabel = language == AppLanguage.PT ? "Prato: " : "Meal: ";
        StringBuilder sb =
                new StringBuilder(
                        messageSource.getMessage(
                                "agent.fallback.favorites.header",
                                new Object[] {favorites.size()},
                                locale));
        for (FavoriteVisitReview fav : favorites) {
            sb.append("\n- ")
                    .append(fav.restaurantName())
                    .append(" (")
                    .append(fav.zone().label(language))
                    .append(", ")
                    .append(fav.personalRating())
                    .append("★) — ")
                    .append(mealLabel)
                    .append(fav.mealEaten())
                    .append(" | ")
                    .append(fav.locationAddress());
        }
        return new AgentChatReply(sb.toString(), language, city, zoneFilter, List.of(), favorites);
    }

    private static AgentChatReply promptForZoneSelection(String city, AppLanguage language) {
        String msg =
                language == AppLanguage.PT
                        ? "Qual zona de "
                                + city
                                + " você deseja explorar? Escolha **Zona Norte**, **Zona Sul**,"
                                + " **Zona Leste** ou **Zona Oeste**."
                        : "Which zone in "
                                + city
                                + " would you like to explore? Ask for **North**, **South**,"
                                + " **East**, or **West** zone.";
        return new AgentChatReply(msg, language, city, null, List.of(), List.of());
    }

    private String formatFallbackSummary(
            String city, CityZone zone, AppLanguage language, List<Restaurant> restaurants) {
        Locale locale = language.toLocale();
        String zoneLabel = zone == null ? "" : zone.label(language);
        if (restaurants.isEmpty()) {
            return messageSource.getMessage(
                    "agent.fallback.empty", new Object[] {city, zoneLabel}, locale);
        }
        StringBuilder sb =
                new StringBuilder(
                        messageSource.getMessage(
                                "agent.fallback.header", new Object[] {city, zoneLabel}, locale));
        int rank = 1;
        for (Restaurant r : restaurants) {
            sb.append("\n")
                    .append(rank++)
                    .append(". ")
                    .append(r.name())
                    .append(" — ")
                    .append(r.googleRating())
                    .append("★ (")
                    .append(r.googleReviewCount())
                    .append(" Google Maps reviews) [")
                    .append(r.cuisine())
                    .append("]\n   \"")
                    .append(r.localizedBestReview(language))
                    .append("\"\n   📍 ")
                    .append(r.location().address())
                    .append(" (")
                    .append(r.location().googleMapsUrl())
                    .append(")");
        }
        return sb.toString();
    }

    private static String buildSystemPrompt(
            String city, CityZone zoneFilter, AppLanguage language) {
        String langInstruction =
                language == AppLanguage.PT
                        ? "Responda SEMPRE em Português do Brasil (PT-BR)."
                        : "ALWAYS respond in English (EN).";
        String zoneContext =
                zoneFilter == null
                        ? "Extract NORTH, SOUTH, EAST, or WEST from the user's message."
                        : "Selected zone: " + zoneFilter.name() + ".";
        return "You are a City Restaurant & Favorites AI Concierge.\n"
                + langInstruction
                + "\nCity: "
                + city
                + ". "
                + zoneContext
                + "\nUse searchRestaurantsByZone for zone queries, saveVisitReviewAndFavorite when"
                + " the user reports visiting a restaurant and eating a meal, and"
                + " listMyFavoriteRestaurants for saved favorites.";
    }

    private static String extractMatchOrDefault(Pattern pattern, String input, String fallback) {
        Matcher matcher = pattern.matcher(input);
        if (matcher.find()) {
            String value = matcher.group(1).trim();
            if (!value.isBlank()) {
                return value;
            }
        }
        return fallback;
    }

    private static int extractRating(String message) {
        Matcher matcher = RATING_PATTERN.matcher(message);
        if (matcher.find()) {
            String g1 = matcher.group(1);
            return Integer.parseInt(g1 != null ? g1 : matcher.group(2));
        }
        return 5;
    }
}
